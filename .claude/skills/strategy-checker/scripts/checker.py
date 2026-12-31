"""Judge a binary-options result honestly: is it an edge or luck?"""
import math
import sys

MIN_TRADES = 300


def breakeven(payout):
    return 1 / (1 + payout)


def wilson_low(wins, n, z=1.96):
    if n == 0:
        return 0.0
    p = wins / n
    d = 1 + z * z / n
    return (p + z * z / (2 * n) - z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n))) / d


def p_value(wins, n, p0):
    """One-sided chance of this many wins if the true win rate were only p0."""
    if n == 0:
        return 1.0
    z = (wins - 0.5 - n * p0) / math.sqrt(n * p0 * (1 - p0))
    return 0.5 * math.erfc(z / math.sqrt(2))


def verdict(wins, n, payout=0.85, tries=1):
    """tries = how many strategy variants were tested before picking this one."""
    be = breakeven(payout)
    if n < MIN_TRADES:
        return "NOT ENOUGH DATA"
    if wins / n <= be:
        return "FAIL"
    if wilson_low(wins, n) <= be or p_value(wins, n, be) * tries > 0.05:
        return "COULD BE LUCK"
    return "PASS"


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit("usage: checker.py WINS TRADES [PAYOUT=0.85] [VARIANTS_TESTED=1]")
    w, n = int(sys.argv[1]), int(sys.argv[2])
    pay = float(sys.argv[3]) if len(sys.argv) > 3 else 0.85
    k = int(sys.argv[4]) if len(sys.argv) > 4 else 1
    if not 0 <= w <= n or n == 0:
        sys.exit("need 0 <= WINS <= TRADES and TRADES > 0")
    print(f"win rate {w / n:.2%} | breakeven {breakeven(pay):.2%} | "
          f"95% low bound {wilson_low(w, n):.2%} | {verdict(w, n, pay, k)}")
