"""Download Binance public 1-minute candles. usage: fetch_data.py OUTDIR FIRST LAST (YYYY-MM)"""
import io
import os
import sys
import urllib.request
import zipfile

import pandas as pd

BASE = "https://s3-ap-northeast-1.amazonaws.com/data.binance.vision/data/spot/monthly/klines"
SYMBOLS = ["EURUSDT", "BTCUSDT", "ETHUSDT", "XRPUSDT", "SOLUSDT"]


def main(out, first, last):
    os.makedirs(out, exist_ok=True)
    months = pd.period_range(first, last, freq="M")
    for s in SYMBOLS:
        frames = []
        for m in months:
            with urllib.request.urlopen(f"{BASE}/{s}/1m/{s}-1m-{m}.zip", timeout=60) as r:
                z = zipfile.ZipFile(io.BytesIO(r.read()))
            d = pd.read_csv(z.open(z.namelist()[0]), header=None, usecols=range(5),
                            names=["t", "o", "h", "l", "c"])
            unit = "us" if d.t.iloc[0] > 10**14 else "ms"
            d["t"] = pd.to_datetime(d.t, unit=unit)
            frames.append(d)
        d = pd.concat(frames)
        d.to_csv(f"{out}/{s}.csv", index=False)
        print(s, len(d), d.t.iloc[0], d.t.iloc[-1])


if __name__ == "__main__":
    main(*sys.argv[1:4])
