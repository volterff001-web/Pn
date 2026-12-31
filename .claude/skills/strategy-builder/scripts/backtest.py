"""Backtest every strategy. usage: backtest.py DATADIR [PAYOUT]

Months are split in time order: the first half picks candidates, the next quarter
confirms them, the last quarter is only used to report the final verdict.
Entry is the open of the candle after the signal. 'late' enters one minute later,
which exposes edges that only come from bid/ask bounce. A tie refunds the stake."""
import glob
import os
import sys

import numpy as np
import pandas as pd

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)),
                                "../../strategy-checker/scripts"))
from checker import breakeven, verdict, wilson_low  # noqa: E402
from strategies import ALL  # noqa: E402

SETUPS = [(1, 1), (1, 3), (1, 5), (5, 1), (5, 3)]  # (candle minutes, expiry in candles)


def load(path, tf):
    d = pd.read_csv(path, parse_dates=["t"]).set_index("t")
    if tf > 1:
        d = d.resample(f"{tf}min").agg({"o": "first", "h": "max", "l": "min", "c": "last"}).dropna()
    return d


def main(datadir, payout=0.85):
    rows = []
    files = sorted(glob.glob(f"{datadir}/*.csv"))
    for path in files:
        sym = os.path.basename(path)[:-4]
        one = load(path, 1)
        for tf, exp in SETUPS:
            d = one if tf == 1 else load(path, tf)
            span = pd.Timedelta(minutes=tf * exp)
            start = d.index + pd.Timedelta(minutes=tf)  # signal candle has just closed
            exit_px = one.c.reindex(start + span - pd.Timedelta(minutes=1)).to_numpy()
            entries = {"now": one.o.reindex(start).to_numpy(),
                       "late": one.o.reindex(start + pd.Timedelta(minutes=1)).to_numpy()}
            late_exit = one.c.reindex(start + span).to_numpy()
            month = d.index.to_period("M").astype(str).to_numpy()
            for f in ALL:
                call, put = f(d)
                side = call.to_numpy().astype(int) - put.to_numpy().astype(int)
                for kind, entry in entries.items():
                    move = ((exit_px if kind == "now" else late_exit) - entry) * side
                    keep = (side != 0) & np.isfinite(move) & (move != 0)
                    g = pd.Series(move[keep] > 0).groupby(month[keep]).agg(["sum", "count"])
                    for m, (w, n) in g.iterrows():
                        rows.append((f.__name__, sym, tf, exp, kind, m, int(w), int(n)))
    r = pd.DataFrame(rows, columns=["strategy", "symbol", "tf", "exp", "kind", "month", "wins", "n"])
    months = sorted(r.month.unique())
    a, b = len(months) // 2, len(months) * 3 // 4
    part = {m: "train" if i < a else "check" if i < b else "final" for i, m in enumerate(months)}
    r["part"] = r.month.map(part)

    # one row per strategy and timing, all symbols pooled, so nothing is cherry-picked per symbol
    key = ["strategy", "tf", "exp"]
    t = r.groupby(key + ["kind", "part"])[["wins", "n"]].sum().unstack(["kind", "part"]).fillna(0)

    def rate(kind, p):
        return t[("wins", kind, p)] / t[("n", kind, p)]

    tries = len(t)
    enough = (t[("n", "now", "train")] >= 600) & (t[("n", "now", "check")] >= 300)
    score = np.minimum(rate("now", "train"), rate("now", "check"))
    score = np.minimum(score, np.minimum(rate("late", "train"), rate("late", "check")))
    ranked = score[enough].sort_values(ascending=False)
    best, seen = [], set()
    for k, _ in ranked.items():
        if k[0] not in seen:
            seen.add(k[0])
            best.append(k)

    print(f"months {months[0]}..{months[-1]} | final = {[m for m in months if part[m] == 'final']}")
    print(f"variants tested {tries} | payout {payout:.0%} | breakeven {breakeven(payout):.2%}\n")
    print("strategy            tf exp   train  check | FINAL  trades  low95  late  months>BE  verdict")
    for k in best[:6]:
        w, n = int(t.loc[k, ("wins", "now", "final")]), int(t.loc[k, ("n", "now", "final")])
        lw, ln = t.loc[k, ("wins", "late", "final")], t.loc[k, ("n", "late", "final")]
        x = r[(r.strategy == k[0]) & (r.tf == k[1]) & (r.exp == k[2]) & (r.kind == "now")]
        mm = x.groupby("month")[["wins", "n"]].sum()
        good = int((mm.wins / mm.n > breakeven(payout)).sum())
        v = verdict(w, n, payout, tries=len(best[:6]))
        if v == "PASS" and (lw / ln <= breakeven(payout) or score[k] <= breakeven(payout)):
            v = "FAIL (not stable)"
        print(f"{k[0]:19} {k[1]:2} {k[2]:3}  {rate('now', 'train')[k]:.2%} {rate('now', 'check')[k]:.2%} | "
              f"{w / n:.2%} {n:6} {wilson_low(w, n):.2%} {lw / ln:.2%}  {good:2}/{len(mm)}     {v}")
        per = x[x.part == "final"].groupby("symbol")[["wins", "n"]].sum()
        print("      final by symbol: " + "  ".join(
            f"{s} {q.wins / q.n:.1%}({int(q.n)})" for s, q in per.iterrows()))


if __name__ == "__main__":
    main(sys.argv[1], float(sys.argv[2]) if len(sys.argv) > 2 else 0.85)
