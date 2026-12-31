"""Stress-test frozen rules on data they were NOT chosen on. usage: validate.py DATADIR [PAYOUT]

'all' counts every signal. 'one' allows only one open trade at a time across all
symbols. 'day95' is a 95% lower bound that treats each day (not each trade) as the
independent unit, because signals arrive in correlated bursts."""
import glob
import os
import sys

import numpy as np
import pandas as pd

from backtest import load
from checker import breakeven
from strategies import ALL

PICKS = [("bb_rsi_reversal", 5, 3), ("big_candle_fade", 5, 3), ("rsi2_extreme", 5, 3),
         ("bb_wide_reentry", 1, 5), ("bb_range_stoch", 5, 3), ("four_in_a_row_fade", 5, 1)]


def trades(datadir, name, tf, exp):
    f = {x.__name__: x for x in ALL}[name]
    out = []
    for path in sorted(glob.glob(f"{datadir}/*.csv")):
        one, d = load(path, 1), load(path, tf)
        call, put = f(d)
        side = call.to_numpy().astype(int) - put.to_numpy().astype(int)
        start = d.index + pd.Timedelta(minutes=tf)
        end = start + pd.Timedelta(minutes=tf * exp)
        move = (one.c.reindex(end - pd.Timedelta(minutes=1)).to_numpy()
                - one.o.reindex(start).to_numpy()) * side
        keep = (side != 0) & np.isfinite(move) & (move != 0)
        out.append(pd.DataFrame({"start": start[keep], "end": end[keep], "win": move[keep] > 0,
                                 "symbol": os.path.basename(path)[:-4]}))
    return pd.concat(out).sort_values(["start", "symbol"])


def one_at_a_time(t):
    free, keep = pd.Timestamp.min, []
    for s, e in zip(t.start, t.end):
        ok = s >= free
        keep.append(ok)
        if ok:
            free = e
    return t[keep]


def day_low(t, rounds=4000):
    g = t.groupby(t.start.dt.date).win.agg(["sum", "count"]).to_numpy()
    pick = np.random.default_rng(0).integers(0, len(g), (rounds, len(g)))
    s = g[pick].sum(axis=1)
    return np.quantile(s[:, 0] / s[:, 1], 0.025)


def main(datadir, payout=0.85):
    print(f"breakeven {breakeven(payout):.2%} at {payout:.0%} payout")
    print("strategy            tf exp   all    n     day95 |  one    n    | profit per 100 stakes (one)")
    for name, tf, exp in PICKS:
        t = trades(datadir, name, tf, exp)
        o = one_at_a_time(t)
        p = o.win.mean()
        print(f"{name:19} {tf:2} {exp:3}  {t.win.mean():.2%} {len(t):6} {day_low(t):.2%} | "
              f"{p:.2%} {len(o):6} | {100 * (p * payout - (1 - p)):+.1f}")
        if name == "bb_rsi_reversal":
            print("      by symbol: " + "  ".join(
                f"{s} {q.mean():.1%}({len(q)})" for s, q in t.groupby("symbol").win))


if __name__ == "__main__":
    main(sys.argv[1], float(sys.argv[2]) if len(sys.argv) > 2 else 0.85)
