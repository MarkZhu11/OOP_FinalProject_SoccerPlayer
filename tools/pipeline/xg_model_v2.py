#!/usr/bin/env python3
"""xG v2: stronger shot models, compared fairly with the v1 logistic model (xg_model.py).

Usage:   python3 xg_model_v2.py      (after xg_model.py and build_wyscout.py; reads only files in data/)

What is new compared with v1
  1. More shot features, all of which exist in BOTH sources (StatsBomb 2015-16 and Wyscout 2017-18), so one
     specification is fitted on each source:
        distance, goal-mouth angle, |lateral offset from the centre line|, header, situation,
        x position, and a "big chance zone" flag (central, inside the 6-yard box width, < 12 m)
  2. A gradient-boosted tree model (scikit-learn HistGradientBoostingClassifier) next to the logistic one.
     Trees find interactions (e.g. headers lose value with distance faster than shots with the foot) without
     me writing them by hand.
  3. StatsBomb-only "context" model: adds what StatsBomb records but Wyscout does not (defenders between the ball
     and the goal, under pressure, first time, technique). Shows how much xG improves with richer data; used
     only for the 2015-16 shots.
  4. The final "xg_v2" column averages the logistic v2 model and the best tree model of the source
     (StatsBomb: the context model; Wyscout: the common boosted model). Averaging two different kinds of model
     beat each one alone on both sources.
  5. Honest validation: every number is OUT-OF-FOLD, folds are whole matches (GroupKFold), so no match is
     both in training and in testing. Calibration is checked with a 10-bin reliability table and the expected
     calibration error (ECE), not only AUC.

Penalties keep the fixed value (0.76 in v1) but v2 also reports the observed conversion of each source.

Outputs (data/):
  shots_xg_v2.csv          StatsBomb shots + xg_logit_v2, xg_boost, xg_context, xg_v2 (all out-of-fold)
  wy_shots_xg_v2.csv       Wyscout shots + xg_logit_v2, xg_boost, xg_v2 (out-of-fold)
  xg_v2_validation.csv     one row per (source, model): AUC, log loss, Brier, ECE, goals / xG
  xg_v2_reliability.csv    10 bins per (source, model): mean predicted vs observed scoring rate
  xg_v2_report.txt         the tables above in readable form
  app/xg_logistic_coefficients.csv   v1 linear logistic refitted on each source (for the Java LogisticXgModel):
                           xG = 1 / (1 + exp(-(intercept + situation_s + b1 ln(max(d,0.5)+0.5) + b2 angle
                                                + b3 header + b4 header * ln(max(d,0.5)+0.5))))
"""
import warnings

import statsmodels.api as sm
from patsy import dmatrix, build_design_matrices
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.model_selection import GroupKFold

from common import *

warnings.filterwarnings("ignore")
SIT = ["assisted", "regular", "fast-break", "set-piece", "corner", "free-kick"]
FOLDS = 10
V1_LINEAR = "logd + ang + hd + hd:logd + C(sit, levels=SIT)"
V2_LOGIT = ("cr(logd, df=5) + cr(ang, df=4) + cr(lat, df=3) + hd + hd:logd + zone + C(sit, levels=SIT)")
COMMON = ["distance_m", "angle_deg", "lat", "x_m", "hd", "zone", "sit_code"]
CONTEXT = COMMON + ["defenders_in_frame", "under_pressure", "first_time", "tech_code"]
TECH = ["Normal", "Half Volley", "Volley", "Lob", "Overhead Kick", "Backheel", "Diving Header"]


def prepare(d, source):
    """Unify the two sources: metres on a 105 x 68 pitch, attacking towards x = 105."""
    d = d.copy()
    if source == "statsbomb":
        d["x_m"], d["y_m"] = d.x * PITCH_L / 120.0, d.y * PITCH_W / 80.0
    else:
        d["x_m"], d["y_m"] = d.x * PITCH_L / 100.0, d.y * PITCH_W / 100.0
    d["sit"] = d.situation.where(d.situation.isin(SIT), "regular")
    d["sit_code"] = d.sit.map({s: i for i, s in enumerate(SIT)})
    d["logd"] = np.log(d.distance_m.clip(lower=0.5) + 0.5)
    d["ang"] = d.angle_deg.clip(upper=180)
    d["lat"] = (d.y_m - PITCH_W / 2).abs()
    d["hd"] = d.header.astype(float)
    d["zone"] = ((d.distance_m < 12) & (d.lat < 9.16)).astype(float)       # 6-yard-box width, close range
    if source == "statsbomb":
        d["under_pressure"] = d.under_pressure.astype(float)
        d["first_time"] = d.first_time.astype(float)
        d["tech_code"] = d.technique.map({t: i for i, t in enumerate(TECH)}).fillna(0)
    return d


def glm_fit(d, form):
    X = dmatrix(form, d, return_type="dataframe")
    return sm.GLM(d.goal.astype(float), X, family=sm.families.Binomial()).fit(), X.design_info


def glm_predict(model, d):
    m, info = model
    return m.predict(np.asarray(build_design_matrices([info], d)[0]))


def boost(cols, categorical):
    return HistGradientBoostingClassifier(max_iter=300, learning_rate=0.05, max_leaf_nodes=15, min_samples_leaf=80,
                                          l2_regularization=1.0, categorical_features=[cols.index(c) for c in categorical],
                                          early_stopping=False, random_state=2026)


def out_of_fold(d, kind, cols=None, cat=()):
    """Out-of-fold predictions; folds are whole matches."""
    p = np.full(len(d), np.nan)
    for tr, te in GroupKFold(n_splits=FOLDS).split(d, groups=d.match_id):
        a, b = d.iloc[tr], d.iloc[te]
        if kind == "boost":
            m = boost(cols, cat).fit(a[cols].values, a.goal.astype(int).values)
            p[te] = m.predict_proba(b[cols].values)[:, 1]
        else:
            p[te] = glm_predict(glm_fit(a, kind), b)
    return p


def auc(y, p):
    from scipy.stats import rankdata
    y = np.asarray(y, bool); r = rankdata(p); n1 = y.sum(); n0 = len(y) - n1
    return (r[y].sum() - n1 * (n1 + 1) / 2) / (n1 * n0)


def reliability(y, p, bins=10):
    """equal-count bins of the prediction: mean predicted vs observed rate"""
    q = pd.qcut(pd.Series(p).rank(method="first"), bins, labels=False)
    t = pd.DataFrame({"y": np.asarray(y, float), "p": p, "bin": q.values})
    return t.groupby("bin").agg(shots=("y", "size"), mean_xg=("p", "mean"), goal_rate=("y", "mean")).reset_index()


def metrics(y, p):
    y = np.asarray(y, float); p = np.clip(np.asarray(p, float), 1e-6, 1 - 1e-6); base = y.mean()
    ll = -np.mean(y * np.log(p) + (1 - y) * np.log(1 - p)); ll0 = -np.mean(y * np.log(base) + (1 - y) * np.log(1 - base))
    r = reliability(y, p); ece = float((r.shots * (r.mean_xg - r.goal_rate).abs()).sum() / r.shots.sum())
    return dict(shots=len(y), goals=int(y.sum()), sum_xg=round(float(p.sum()), 1), goals_over_xg=round(y.sum() / p.sum(), 3),
                auc=round(auc(y, p), 4), log_loss=round(ll, 4), log_loss_skill=round(1 - ll / ll0, 4),
                brier=round(float(np.mean((p - y) ** 2)), 4), ece=round(ece, 4))


def run(d, source, models):
    """fit every model out-of-fold on the non-penalty shots of one source"""
    npm = (~d.penalty) & d.x.notna() & d.distance_m.notna()
    N = d[npm].reset_index(drop=True)
    preds = {}
    for name, (kind, cols, cat) in models.items():
        preds[name] = out_of_fold(N, kind, cols, cat)
        print(f"  {source:9s} {name:12s} AUC {auc(N.goal, preds[name]):.4f}")
    for name, p in preds.items():
        d[name] = np.where(d.penalty, PEN_XG, np.nan)
        d.loc[npm, name] = p
    return N, preds


if __name__ == "__main__":
    SB = prepare(pd.read_csv(DATA / "shots_xg.csv"), "statsbomb")
    WY = prepare(pd.read_csv(DATA / "wy_shots.csv"), "wyscout")
    common_models = {"xg_v1_linear": (V1_LINEAR, None, ()),
                     "xg_logit_v2": (V2_LOGIT, None, ()),
                     "xg_boost": ("boost", COMMON, ["sit_code"])}
    sb_models = dict(common_models, xg_context=("boost", CONTEXT, ["sit_code", "tech_code"]))

    rows, rel = [], []
    for source, d, models, extra in (("statsbomb", SB, sb_models, {"sb_xg": "StatsBomb's own xG (benchmark)"}),
                                     ("wyscout", WY, common_models, {})):
        N, preds = run(d, source, models)
        # final v2 = average of the smooth logistic model and the best tree model of this source (a 2-model ensemble)
        tree = "xg_context" if source == "statsbomb" else "xg_boost"
        preds["xg_v2"] = (preds["xg_logit_v2"] + preds[tree]) / 2
        d["xg_v2"] = (d["xg_logit_v2"] + d[tree]) / 2
        if "sb_xg" in extra:
            ok = N.sb_xg.notna().values
            preds = {k: v for k, v in preds.items()}; preds["sb_xg"] = N.sb_xg.values
        else:
            ok = np.ones(len(N), bool)
        for name, p in preds.items():
            rows.append(dict(source=source, model=name, **metrics(N.goal.values[ok], p[ok])))
            r = reliability(N.goal.values[ok], p[ok]); r.insert(0, "model", name); r.insert(0, "source", source); rel.append(r)
        pen = d[d.penalty]
        rows.append(dict(source=source, model="penalties (observed)", shots=len(pen), goals=int(pen.goal.sum()),
                         sum_xg=round(len(pen) * PEN_XG, 1), goals_over_xg=round(pen.goal.mean() / PEN_XG, 3)))

    # the v1 linear specification refitted on ALL non-penalty shots of each source: the Java LogisticXgModel
    # evaluates these coefficients itself (a model the app can switch to, F12)
    coef = []
    for source, d in (("statsbomb", SB), ("wyscout", WY)):
        N = d[(~d.penalty) & d.x.notna() & d.distance_m.notna()]
        m, _ = glm_fit(N, V1_LINEAR)
        names = {"Intercept": "intercept", "logd": "log_distance", "ang": "angle", "hd": "header", "hd:logd": "header_x_log_distance"}
        for k, v in m.params.items():
            term = names.get(k) or "situation_" + k.split("[T.")[1].rstrip("]")
            coef.append(dict(source=source, term=term, coefficient=round(float(v), 8)))
    write_atomic(DATA / "app" / "xg_logistic_coefficients.csv", pd.DataFrame(coef).to_csv(index=False))

    keep_sb = [c for c in pd.read_csv(DATA / "shots_xg.csv", nrows=1).columns]
    keep_wy = [c for c in pd.read_csv(DATA / "wy_shots.csv", nrows=1).columns]
    write_csv(SB[keep_sb + ["xg_logit_v2", "xg_boost", "xg_context", "xg_v2"]], DATA / "shots_xg_v2.csv")
    write_csv(WY[keep_wy + ["xg_logit_v2", "xg_boost", "xg_v2"]], DATA / "wy_shots_xg_v2.csv")
    V = pd.DataFrame(rows); R = pd.concat(rel)
    write_csv(V, DATA / "xg_v2_validation.csv"); write_csv(R.round(4), DATA / "xg_v2_reliability.csv")
    report = ["xG v2 validation: out-of-fold by match (10 folds), non-penalty shots", "",
              V.to_string(index=False), "", "reliability (10 equal-count bins), mean xG vs goal rate:", "",
              R.round(3).to_string(index=False)]
    write_atomic(DATA / "xg_v2_report.txt", "\n".join(report) + "\n")
    print(V.to_string(index=False))
