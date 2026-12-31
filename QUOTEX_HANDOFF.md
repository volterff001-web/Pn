# Quotex strategy வேலை: computer-ல Claude Code-க்கு

## Claude Code-க்கு: நான் கேட்பது
Quotex candle data-வை வச்சு strategies உருவாக்கி backtest பண்ணணும். குறைஞ்சது 5 strategies test பண்ணி, அதுல pass ஆகுறதை மட்டும் நல்லதுன்னு சொல்லணும். Pass ஆகலைன்னா அதையும் நேரடியா சொல்லணும். Tamil-ல பதில் சொல்லு. பிரிச்சு செய்யக்கூடிய வேலையை team-ஆ (subagents) செய்.

## விதிகள்
- Binance அல்லது வேற source data வேண்டாம். Quotex data மட்டும்.
- Browser-ல Quotex-ல நானே login பண்ணுவேன். Password கேட்கக்கூடாது.
- Data-வை படிக்க மட்டும். Trade போடவோ, account-ல எதையும் மாத்தவோ கூடாது.
- Chart data-வை automatic-ஆ படிக்கிறதை Quotex terms அனுமதிக்குதான்னு முதலில் பார். அனுமதி இல்லைன்னா சொல்லு.
- Martingale வேண்டாம்.

## ஏற்கனவே இருப்பது
GitHub `volterff001-web/pn`, branch `claude/dazzling-meitner-wriukj`:
- `.claude/skills/strategy-checker`: edge-ஆ, அதிர்ஷ்டமா என்று check பண்ணும்.
- `.claude/skills/strategy-builder`: backtest code. இதோட data download script Binance-க்கு, அதை பயன்படுத்தாதே. CSV columns: `t,o,h,l,c` (1-minute).
- Code audit முடியலை. முதலில் code-ஐ சரிபார்.

## Test பண்ண வேண்டிய rule (நிரூபிக்கப்படலை)
- 5-minute candle, Bollinger Bands (20, 2), RSI (14).
- UP: candle lower band-க்கு கீழ close, RSI < 30.
- DOWN: candle upper band-க்கு மேல close, RSI > 70.
- Entry: அடுத்த candle ஆரம்பத்தில். Expiry: 15 நிமிஷம். ஒரு நேரத்துல ஒரு trade.

## Binance data-ல கிடைச்ச result (Quotex result இல்ல)
85% payout-க்கு breakeven 54.05%.

| Period | எல்லா signals | ஒரு நேரத்துல ஒரு trade |
|---|---|---|
| 2025-12 முதல் 2026-11 (rule தேர்ந்தெடுத்த வருடம்) | 57.08% | 56.20% |
| 2023-12 முதல் 2025-11 (புது data) | 54.96% | 53.74% (நஷ்டம்) |

EURUSDT மட்டும்: புது data-ல 45.6%. அதனால இந்த rule-ஐ real money-க்கு நம்பக்கூடாது.

## Pass ஆக வேண்டியவை
300+ trades, rule தேர்ந்தெடுக்க பயன்படுத்தாத data-லயும் breakeven-க்கு மேல, 1 நிமிஷம் late entry-லயும் மேல, ஒரு trade-at-a-time-லயும் மேல. அதுக்கப்புறம் demo-ல 300 trades.
