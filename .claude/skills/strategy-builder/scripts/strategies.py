"""Each strategy takes OHLC candles and returns (call, put) boolean Series.
A signal uses only candles that have already closed."""
import numpy as np
import pandas as pd


def ema(s, n):
    return s.ewm(span=n, adjust=False).mean()


def rsi(c, n=14):
    d = c.diff()
    up = d.clip(lower=0).ewm(alpha=1 / n, adjust=False).mean()
    dn = (-d.clip(upper=0)).ewm(alpha=1 / n, adjust=False).mean()
    return 100 - 100 / (1 + up / dn)


def stoch(d, n=14, k=3):
    lo, hi = d.l.rolling(n).min(), d.h.rolling(n).max()
    return (100 * (d.c - lo) / (hi - lo)).rolling(k).mean()


def bands(c, n=20, k=2.0):
    m, s = c.rolling(n).mean(), c.rolling(n).std()
    return m - k * s, m + k * s


def atr(d, n=14):
    pc = d.c.shift()
    tr = np.maximum(d.h - d.l, np.maximum((d.h - pc).abs(), (d.l - pc).abs()))
    return tr.rolling(n).mean()


def bb_rsi_reversal(d):
    lo, hi = bands(d.c)
    r = rsi(d.c)
    return (d.c < lo) & (r < 30), (d.c > hi) & (r > 70)


def bb_wide_reentry(d):
    lo, hi = bands(d.c, 20, 2.5)
    return ((d.c.shift() < lo.shift()) & (d.c > lo), (d.c.shift() > hi.shift()) & (d.c < hi))


def rsi2_extreme(d):
    r = rsi(d.c, 2)
    return r < 5, r > 95


def stoch_trend(d):
    k, m = stoch(d), d.c.rolling(50).mean()
    return ((d.c > m) & (k.shift() < 20) & (k >= 20), (d.c < m) & (k.shift() > 80) & (k <= 80))


def ema_pullback(d):
    e5, e10, e50 = ema(d.c, 5), ema(d.c, 10), ema(d.c, 50)
    up, dn = (e5 > e10) & (e10 > e50), (e5 < e10) & (e10 < e50)
    return (up & (d.l <= e10) & (d.c > e5), dn & (d.h >= e10) & (d.c < e5))


def big_candle_fade(d):
    body = d.c - d.o
    big = body.abs() > 2 * atr(d).shift()
    return big & (body < 0), big & (body > 0)


def four_in_a_row_fade(d):
    up = (d.c > d.o).rolling(4).sum() == 4
    dn = (d.c < d.o).rolling(4).sum() == 4
    return dn, up


def pin_bar(d):
    rng = d.h - d.l
    low_wick = np.minimum(d.o, d.c) - d.l
    top_wick = d.h - np.maximum(d.o, d.c)
    big = rng > atr(d).shift()
    lo, hi = d.l <= d.l.rolling(20).min(), d.h >= d.h.rolling(20).max()
    return big & lo & (low_wick > 0.6 * rng), big & hi & (top_wick > 0.6 * rng)


def macd_cross_trend(d):
    m = ema(d.c, 12) - ema(d.c, 26)
    h, t = m - ema(m, 9), ema(d.c, 200)
    return ((h > 0) & (h.shift() <= 0) & (d.c > t), (h < 0) & (h.shift() >= 0) & (d.c < t))


def breakout_momentum(d):
    hi, lo = d.h.rolling(20).max().shift(), d.l.rolling(20).min().shift()
    big = (d.c - d.o).abs() > atr(d).shift()
    return big & (d.c > hi), big & (d.c < lo)


def cci_reversal(d):
    tp = (d.h + d.l + d.c) / 3
    mad = (tp - tp.rolling(20).mean()).abs().rolling(20).mean()
    x = (tp - tp.rolling(20).mean()) / (0.015 * mad)
    return (x.shift() < -150) & (x >= -150), (x.shift() > 150) & (x <= 150)


def bb_range_stoch(d):
    lo, hi = bands(d.c)
    k = stoch(d)
    width = hi - lo
    quiet = width < width.rolling(100).median()
    return quiet & (d.l <= lo) & (k < 20), quiet & (d.h >= hi) & (k > 80)


ALL = [bb_rsi_reversal, bb_wide_reentry, rsi2_extreme, stoch_trend, ema_pullback,
       big_candle_fade, four_in_a_row_fade, pin_bar, macd_cross_trend,
       breakout_momentum, cci_reversal, bb_range_stoch]
