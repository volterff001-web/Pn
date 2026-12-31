---
name: strategy-builder
description: Create and backtest short-expiry (Quotex / binary options) strategies on real 1-minute candles. Use when the user asks for a new strategy or a backtest.
---

# Strategy builder

1. Get data: `python scripts/fetch_data.py <outdir> <first YYYY-MM> <last YYYY-MM>`
   (Binance public candles: EURUSDT and four crypto pairs. It has no Quotex or OTC prices.)
2. Add the rule to `scripts/strategies.py`: a function returning (call, put) Series that uses
   closed candles only. Write the rule down before testing it.
3. `python scripts/backtest.py <outdir> [payout]` picks on older months and reports the newest quarter.
4. `PYTHONPATH=../strategy-checker/scripts python scripts/validate.py <other-outdir>` on a period
   never used in steps 2 and 3. Add the pick to `PICKS` there first.
5. Judge with the `strategy-checker` skill. Report failures as plainly as passes, including
   which pairs do not work. Do not tune a rule on the unseen data and then call it unseen.

Run scripts from this skill's folder with `PYTHONPATH=../strategy-checker/scripts`.
