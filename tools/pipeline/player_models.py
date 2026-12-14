#!/usr/bin/env python3
"""Two player-level models built on top of xG (run after build_app_dataset.py; reads data/app/ only).

1. Finishing skill (empirical Bayes shrinkage): "lucky or good?"
   Raw goals / npxG is mostly noise for one season: a striker with 10 xG scores anywhere from 6 to 14 by chance
   alone. Model (normal-normal): observed ratio r = goals / xG = true skill + chance, with
        chance variance v = (xG - xG^2 / shots) / xG^2      (goals = sum of independent shots)
        true skill ~ Normal(mu, tau^2), mu and tau^2 fitted by the method of moments on the qualified attacker-seasons
   Posterior mean: finishing_skill = mu + k (r - mu), k = tau^2 / (tau^2 + v), plus an 80% credible interval.
   Few shots -> pulled towards mu; many shots -> closer to the raw ratio. 1.10 = scores 10% more than his chances.
   Check: players qualified in BOTH event seasons (2015-16 and 2017-18). Does the 2015-16 estimate predict
   2017-18 goals better when shrunk than when raw? (Reported in data/player_models_report.txt.)

2. npxG and xA for seasons WITHOUT event data (2016-17, 2018-19 .. 2025-26 only have Transfermarkt basics).
   A gradient-boosted regression learns npxG per 90 and xA per 90 from what every season has (goals, assists,
   minutes, starts, apps, role, competition, age, height, market value), trained on the qualified attacker-seasons
   that have event data. Cross-validation groups by player, so a player is never in training and testing at
   once. The estimate is labelled as an estimate in the app and its typical error (MAE) is reported.

Output: data/app/player_model_estimates.csv   (no quoting, empty = not available, like the other app files)
  tm_player_id, competition, season_start,
  finishing_skill, finishing_lo80, finishing_hi80        (qualified attacker-seasons with event data)
  est_np_xg, est_xa                                     (attacking seasons, >= 450 min, no event data; season totals)
Report: data/player_models_report.txt
"""
import warnings

from sklearn.ensemble import HistGradientBoostingRegressor
from sklearn.model_selection import GroupKFold

from common import *

warnings.filterwarnings("ignore")
APP = DATA / "app"
ATTACK = ["Striker", "Attacking Mid", "Winger"]
COMP = ["Premier League", "La Liga", "Serie A", "Bundesliga", "Ligue 1"]
FEATURES = ["goals_p90", "assists_p90", "minutes", "start_share", "apps", "role_code", "comp_code", "age", "height_cm",
            "log_value"]


# ---------------------------------------------------------------- 1. finishing skill
def sampling_var(xg, shots):
    """variance of goals / xG from chance alone: goals is a sum of independent shots with chances p_i, so
    Var(goals) = sum p_i (1 - p_i) ~= xG - xG^2 / shots (all shots at the average chance), then / xG^2"""
    return np.maximum(xg - xg ** 2 / shots, 1e-3) / xg ** 2


def fit_prior(r, v, w):
    """method of moments: spread of the ratios = true skill spread (tau^2) + chance (v)"""
    mu = float(np.average(r, weights=w))
    tau2 = max(float(np.average((r - mu) ** 2 - v, weights=w)), 0.0)
    return mu, tau2


def posterior(r, v, mu, tau2, z=1.2816):          # z: 80% interval
    k = tau2 / (tau2 + v)                          # how much of his own record to believe (0 .. 1)
    mean = mu + k * (r - mu); sd = np.sqrt(tau2 * v / (tau2 + v))
    return mean, mean - z * sd, mean + z * sd, k


def finishing(S, report):
    E = S[S.qualified & S.np_xg.notna() & (S.np_xg > 0) & (S.np_shots > 0)].copy()
    E["raw_ratio"] = E.np_goals / E.np_xg
    v = sampling_var(E.np_xg.values, E.np_shots.values)
    mu, tau2 = fit_prior(E.raw_ratio.values, v, E.np_xg.values)
    E["finishing_skill"], E["finishing_lo80"], E["finishing_hi80"], E["weight_own"] = posterior(E.raw_ratio.values, v, mu, tau2)

    # check: 2015-16 estimate -> 2017-18 goals of the same player (both seasons qualified with event data)
    a, b = E[E.season_start == 2015], E[E.season_start == 2017]
    P = a.merge(b, on="tm_player_id", suffixes=("_15", "_17"))
    err = {}
    for name, mult in (("average finisher (x 1)", 1.0), ("attacker prior (x mu)", mu),
                       ("raw 2015-16 ratio", P.raw_ratio_15), ("shrunk 2015-16 skill", P.finishing_skill_15)):
        pred = P.np_xg_17 * mult
        err[name] = dict(players=len(P), mae_goals=round(float((pred - P.np_goals_17).abs().mean()), 3),
                         rmse_goals=round(float(np.sqrt(((pred - P.np_goals_17) ** 2).mean())), 3))
    corr_raw = float(np.corrcoef(P.raw_ratio_15, P.raw_ratio_17)[0, 1])
    corr_shr = float(np.corrcoef(P.finishing_skill_15, P.raw_ratio_17)[0, 1])
    report += [f"1. Finishing skill, fitted on {len(E)} qualified attacker-seasons with event data",
               f"   prior: mean ratio mu = {mu:.3f} (qualified attackers score {100 * (mu - 1):.1f}% above xG on average),",
               f"          true-skill spread tau = {np.sqrt(tau2):.3f}; the rest of the spread of goals/xG is chance",
               f"   weight on a player's own record: median {E.weight_own.median():.2f}, "
               f"for 20+ npxG {E[E.np_xg >= 20].weight_own.median():.2f}",
               f"   year-to-year (2015-16 vs 2017-18, n = {len(P)}): corr(raw 15, raw 17) = {corr_raw:.2f}, "
               f"corr(shrunk 15, raw 17) = {corr_shr:.2f}",
               "   predicting 2017-18 non-penalty goals = 2017-18 npxG x the 2015-16 estimate:",
               pd.DataFrame(err).T.to_string(), "",
               "   top 10 finishers (posterior mean and 80% interval):",
               E.sort_values("finishing_skill", ascending=False).head(10)[
                   ["player", "season_label", "competition", "np_goals", "np_xg", "raw_ratio", "finishing_skill",
                    "finishing_lo80", "finishing_hi80"]].round(2).to_string(index=False), ""]
    return E[["tm_player_id", "competition", "season_start", "finishing_skill", "finishing_lo80", "finishing_hi80"]]


# ---------------------------------------------------------------- 2. npxG / xA for basic seasons
def features(S):
    S = S.copy()
    S["goals_p90"] = S.goals * 90 / S.minutes
    S["assists_p90"] = S.assists * 90 / S.minutes
    S["start_share"] = S.starts / S.apps
    S["role_code"] = S.role.map({r: i for i, r in enumerate(ATTACK)})
    S["comp_code"] = S.competition.map({c: i for i, c in enumerate(COMP)})
    S["log_value"] = np.log10(S.market_value_eur)
    return S


def regressor():
    return HistGradientBoostingRegressor(loss="squared_error", max_iter=300, learning_rate=0.04, max_leaf_nodes=12,
                                         min_samples_leaf=25, l2_regularization=1.0,
                                         categorical_features=[FEATURES.index("role_code"), FEATURES.index("comp_code")],
                                         random_state=2026)


def estimate(S, report):
    S = features(S[S.role.isin(ATTACK) & S.competition.isin(COMP) & (S.minutes >= 450)])
    T = S[S.np_xg.notna() & S.xa.notna()].reset_index(drop=True)          # event seasons = training data
    T["np_xg_p90"], T["xa_p90"] = T.np_xg * 90 / T.minutes, T.xa * 90 / T.minutes
    w = T.minutes / 90                                                     # long seasons count more
    out, lines = {}, []
    for target, naive_from in (("np_xg_p90", "goals_p90"), ("xa_p90", "assists_p90")):
        oof = np.zeros(len(T))
        for tr, te in GroupKFold(n_splits=10).split(T, groups=T.tm_player_id):
            m = regressor().fit(T.loc[tr, FEATURES], T.loc[tr, target], sample_weight=w[tr])
            oof[te] = m.predict(T.loc[te, FEATURES])
        # naive baseline: scale goals (or assists) per 90 by the average ratio in training data
        k = (T[target] * w).sum() / (T[naive_from] * w).sum(); naive = T[naive_from] * k
        q = T.minutes >= 900
        lines.append(dict(target=target, seasons=len(T), mae_model=round(float(np.average((oof - T[target]).abs(), weights=w)), 4),
                          mae_naive=round(float(np.average((naive - T[target]).abs(), weights=w)), 4),
                          r2_model=round(1 - float(np.average((oof - T[target]) ** 2, weights=w) / np.average((T[target] - np.average(T[target], weights=w)) ** 2, weights=w)), 3),
                          mae_model_900min=round(float(np.average((oof[q] - T[target][q]).abs(), weights=w[q])), 4)))
        out[target] = regressor().fit(T[FEATURES], T[target], sample_weight=w)
    report += ["2. npxG and xA for seasons without event data (out-of-fold by player, weighted by minutes):",
               pd.DataFrame(lines).to_string(index=False),
               "   mae_* are per-90 errors; mae_naive = goals (or assists) per 90 x the average ratio", ""]
    B = S[S.np_xg.isna()].copy()
    B["est_np_xg"] = np.clip(out["np_xg_p90"].predict(B[FEATURES]), 0, None) * B.minutes / 90
    B["est_xa"] = np.clip(out["xa_p90"].predict(B[FEATURES]), 0, None) * B.minutes / 90
    report += [f"   estimated {len(B)} player-seasons; e.g.:",
               B[B.player.isin(["Mohamed Salah", "Erling Haaland", "Harry Kane", "Kylian Mbappé"])]
               .sort_values(["player", "season_start"])[["player", "season_label", "competition", "minutes", "goals",
                                                          "assists", "est_np_xg", "est_xa"]].round(1).to_string(index=False), ""]
    return B[["tm_player_id", "competition", "season_start", "est_np_xg", "est_xa"]]


if __name__ == "__main__":
    S = pd.read_csv(APP / "player_seasons_all.csv")
    report = ["Player models (player_models.py)", ""]
    F = finishing(S, report)
    X = estimate(S, report)
    out = pd.concat([F, X], ignore_index=True)
    cols = ["tm_player_id", "competition", "season_start", "finishing_skill", "finishing_lo80", "finishing_hi80",
            "est_np_xg", "est_xa"]
    out = out[cols].sort_values(["season_start", "competition", "tm_player_id"])
    for c in cols[3:]:
        out[c] = out[c].round(3)
    assert not out.duplicated(["tm_player_id", "competition", "season_start"]).any()
    write_atomic(APP / "player_model_estimates.csv", out.to_csv(index=False))
    write_atomic(DATA / "player_models_report.txt", "\n".join(report) + "\n")
    print("\n".join(report)); print(len(out), "rows")
