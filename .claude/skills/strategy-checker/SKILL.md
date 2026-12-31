---
name: strategy-checker
description: Honestly check whether a Quotex / binary-options strategy has a real edge or only looked lucky. Use whenever the user shares a strategy, a win rate, a trade log, or a YouTube/Telegram signal claim.
---

# Honest strategy checker

Reply in the user's language. Never promise profit; this is not financial advice.

## Rules
1. Breakeven win rate = 1 / (1 + payout). At 85% payout it is 54.05%, at 80% it is 55.56%.
2. Under 300 trades: say "not enough data". Screenshots and short streaks prove nothing.
3. Run `python scripts/checker.py WINS TRADES PAYOUT VARIANTS_TESTED`.
   Count every variant tried (every indicator setting, pair and timeframe).
4. PASS also requires all of:
   - held on data that was not used to choose it,
   - still above breakeven when entry is 1 minute late,
   - above breakeven with only one open trade at a time,
   - confidence bound computed by day, because signals arrive in correlated bursts
     (`strategy-builder/scripts/validate.py` does the last two).
5. Martingale does not create an edge. Never add it to make a result look better.
6. Quotex OTC prices are made by the broker. Real-market backtests say nothing about OTC.
7. Before real money: at least 300 forward trades on a demo account, logged and checked with rule 3.
