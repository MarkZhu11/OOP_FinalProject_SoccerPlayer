#!/usr/bin/env python3
"""Reconstructed xG ("xGr") on the StatsBomb shots, same specification as the original xg_model.py:
logistic regression on log distance (spline), goal-mouth angle (spline), header, header x log distance, situation.
Penalties get a fixed 0.76 and are kept out of the fit.

Also fits a LINEAR spec (no splines) whose coefficients the Java app can evaluate directly
(data/xg_linear_coefficients.json), and checks both against StatsBomb's own xG.

Outputs: data/shots_xg.csv, data/xg_validation.csv, data/xg_linear_coefficients.json
"""
import statsmodels.api as sm
from patsy import dmatrix, build_design_matrices
from common import *

SIT = ["assisted", "regular", "fast-break", "set-piece", "corner", "free-kick"]
FORM = "cr(logd, df=5) + cr(ang, df=4) + hd + hd:logd + C(sit, levels=SIT)"
FORM_LINEAR = "logd + ang + hd + hd:logd + C(sit, levels=SIT)"

# counted per-player stats that the Wyscout data supports (names match build_player_stats.py where comparable)
WY_COUNTS = ["goals", "np_goals", "pens_scored", "pens_taken", "shots", "np_shots", "shots_on_target", "shots_in_box",
             "headed_shots", "headed_goals", "assists", "key_passes", "passes", "passes_completed", "progressive_passes",
             "passes_into_box", "crosses", "crosses_completed", "through_balls", "dribbles", "dribbles_completed",
             "touches_in_box", "aerials_won", "aerials_lost", "tackles", "tackles_won", "interceptions",
             "fouls_committed", "offsides"]


def features(d):
    d = d.copy(); d["sit"] = d.situation.where(d.situation.isin(SIT), "regular")
    d["logd"] = np.log(d.distance_m.clip(lower=0.5) + 0.5); d["ang"] = d.angle_deg.clip(upper=180)
    d["hd"] = d.header.astype(float)
    return d


def fit(d, form=FORM):
    X = dmatrix(form, d, return_type="dataframe")
    return sm.GLM(d.goal.astype(float), X, family=sm.families.Binomial()).fit(), X.design_info


def predict(m, info, d):
    return m.predict(np.asarray(build_design_matrices([info], d)[0]))


def auc(y, p):
    from scipy.stats import rankdata
    y = np.asarray(y, bool); r = rankdata(p); n1 = y.sum(); n0 = len(y) - n1
    return (r[y].sum() - n1 * (n1 + 1) / 2) / (n1 * n0)


def metrics(y, p):
    y = np.asarray(y, float); p = np.clip(np.asarray(p, float), 1e-6, 1 - 1e-6); base = y.mean()
    ll = -np.mean(y * np.log(p) + (1 - y) * np.log(1 - p)); ll0 = -np.mean(y * np.log(base) + (1 - y) * np.log(1 - base))
    return dict(shots=len(y), goals=int(y.sum()), sum_xg=round(float(p.sum()), 1), goals_over_xg=round(y.sum() / p.sum(), 3),
                log_loss=round(ll, 4), log_loss_skill=round(1 - ll / ll0, 4), brier=round(float(np.mean((p - y) ** 2)), 4),
                auc=round(auc(y, p), 3))


if __name__ == "__main__":
    rng = np.random.default_rng(2026)
    U = features(pd.read_csv(DATA / "shots.csv"))
    npm = ~U.penalty & U.x.notna(); NP = U[npm]
    for c in ("xgr", "xgr_cv", "xgr_linear"):
        U[c] = np.where(U.penalty, PEN_XG, np.nan)
    M, I = fit(NP); U.loc[npm, "xgr"] = predict(M, I, NP)
    ML, IL = fit(NP, FORM_LINEAR); U.loc[npm, "xgr_linear"] = predict(ML, IL, NP)
    ev = NP.match_id.unique(); fold = dict(zip(ev, rng.permutation(len(ev)) % 10)); f = U.match_id.map(fold)
    for k in range(10):
        mk, ik = fit(NP[NP.match_id.map(fold) != k]); sel = npm & (f == k); U.loc[sel, "xgr_cv"] = predict(mk, ik, U[sel])
    write_csv(U.drop(columns=["sit", "logd", "ang", "hd"]), DATA / "shots_xg.csv")

    N = U[npm & U.sb_xg.notna()]
    V = [dict(model=c, sample=s, **metrics(N.goal, N[c])) for c, s in
         (("xgr", "in-sample spline fit"), ("xgr_cv", "held-out matches, 10-fold"), ("xgr_linear", "in-sample linear (Java) fit"),
          ("sb_xg", "StatsBomb's own xG (benchmark)"))]
    V.append(dict(model="corr(xgr_cv, sb_xg)", sample="", shots=len(N), auc=round(float(np.corrcoef(N.xgr_cv, N.sb_xg)[0, 1]), 3)))
    write_csv(pd.DataFrame(V), DATA / "xg_validation.csv")

    coef = {"formula": FORM_LINEAR, "features": {"logd": "ln(max(distance_m,0.5)+0.5)", "ang": "goal-mouth angle in degrees, max 180",
            "hd": "1 if header else 0"}, "situation_baseline": SIT[0], "penalty_xg": PEN_XG,
            "coefficients": {k: float(v) for k, v in ML.params.items()}}
    write_atomic(DATA / "xg_linear_coefficients.json", json.dumps(coef, indent=2))
    print(pd.DataFrame(V).to_string()); print(json.dumps(coef["coefficients"], indent=2))
