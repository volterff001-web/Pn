package com.pn.nse;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Scanner {

    static final Object LOCK = new Object();

    static final String E_CHART = "\uD83D\uDCCA";
    static final String E_GREEN = "\uD83D\uDFE2";
    static final String E_RED = "\uD83D\uDD34";
    static final String E_YELLOW = "\uD83D\uDFE1";
    static final String E_WARN = "\u26A0\uFE0F";
    static final String E_OK = "\u2705";
    static final String E_ERR = "\u274C";
    static final String E_LIST = "\uD83D\uDCCB";

    static {
        try {
            if (CookieHandler.getDefault() == null) {
                CookieHandler.setDefault(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
            }
        } catch (Exception ignored) { }
    }

    // ---------------- Chartink ----------------
    static String unescapeHtml(String s) {
        return s.replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    static String extractClause(String page) {
        String t = unescapeHtml(page);
        Matcher m = Pattern.compile("\"scan_clause\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(t);
        if (m.find()) {
            String v = m.group(1);
            try {
                v = new JSONObject("{\"v\":\"" + v + "\"}").getString("v");
            } catch (Exception ignored) { }
            if (!v.trim().isEmpty()) return v.trim();
        }
        m = Pattern.compile("scan_clause\\s*[:=]\\s*'([^']*)'").matcher(t);
        if (m.find() && !m.group(1).trim().isEmpty()) return m.group(1).trim();
        m = Pattern.compile("scan-clause=\"([^\"]*)\"").matcher(t);
        if (m.find() && !m.group(1).trim().isEmpty()) return m.group(1).trim();
        return "";
    }

    static JSONArray tryPost(Context c, String url, String token, String body, boolean verbose) throws Exception {
        Map<String, String> h = new HashMap<>();
        h.put("x-csrf-token", token);
        h.put("x-requested-with", "XMLHttpRequest");
        h.put("Referer", url);
        h.put("Accept", "application/json, text/javascript, */*; q=0.01");
        String res = Http.post("https://chartink.com/screener/process", body,
                "application/x-www-form-urlencoded; charset=UTF-8", h);
        if (verbose) Prefs.log(c, "DRY: process -> " + res.substring(0, Math.min(300, res.length())));
        JSONObject o = new JSONObject(res);
        if (o.has("scan_error") && !o.isNull("scan_error")) {
            throw new Exception("Chartink: " + o.optString("scan_error"));
        }
        if (o.has("under_maintenance") && !o.isNull("under_maintenance")) {
            throw new Exception("Chartink maintenance: " + o.optString("under_maintenance"));
        }
        JSONArray data = o.optJSONArray("data");
        return data == null ? new JSONArray() : data;
    }

    static String findRunToken(String page) {
        Matcher m = Pattern.compile("scan_run_token(?:&quot;|\\\\?\")\\s*:\\s*(?:&quot;|\\\\?\")([0-9a-fA-F]{16,})").matcher(page);
        return m.find() ? m.group(1) : "";
    }

    static JSONArray fetchScan(Context c) throws Exception { return fetchScan(c, false); }

    static JSONArray fetchScan(Context c, boolean verbose) throws Exception {
        String url = Prefs.screener(c);
        String page = Http.get(url, null);
        Matcher m = Pattern.compile("csrf-token\"\\s+content=\"([^\"]+)\"").matcher(page);
        String token = m.find() ? m.group(1) : "";

        String clause = Prefs.clause(c).trim();
        String runToken = findRunToken(page);
        if (verbose) {
            Prefs.log(c, "DRY: page len=" + page.length() + " csrf=" + !token.isEmpty()
                    + " run_token=" + (runToken.isEmpty() ? "-" : runToken.substring(0, 8) + "..."));
        }
        String body;
        if (!clause.isEmpty()) {
            body = Http.form("scan_clause", clause);
        } else if (!runToken.isEmpty()) {
            body = Http.form("scan_run_token", runToken);
        } else {
            clause = extractClause(page);
            if (clause.isEmpty()) {
                throw new Exception("Scanner details kidaikkala. Settings-la Scan clause paste pannunga.");
            }
            body = Http.form("scan_clause", clause);
        }
        return tryPost(c, url, token, body, verbose);
    }

    // ---------------- Yahoo price data ----------------
    static JSONObject chart(String sym, String interval, String range) throws Exception {
        String url = "https://query1.finance.yahoo.com/v8/finance/chart/" + Http.enc(sym + ".NS")
                + "?interval=" + interval + "&range=" + range;
        return new JSONObject(Http.get(url, null)).getJSONObject("chart")
                .getJSONArray("result").getJSONObject(0);
    }

    static double[] arr(JSONObject q, String k) {
        JSONArray a = q.optJSONArray(k);
        int n = a == null ? 0 : a.length();
        double[] d = new double[n];
        for (int i = 0; i < n; i++) d[i] = a.isNull(i) ? Double.NaN : a.optDouble(i, Double.NaN);
        return d;
    }

    static double r2(double x) { return Math.round(x * 100.0) / 100.0; }

    static JSONObject stockData(String sym) throws Exception {
        JSONObject d = chart(sym, "1d", "10d");
        JSONArray dts = d.optJSONArray("timestamp");
        JSONObject dq = d.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0);
        double[] dh = arr(dq, "high"), dl = arr(dq, "low"), dc = arr(dq, "close");
        List<Integer> valid = new ArrayList<>();
        for (int i = 0; i < dc.length && dts != null && i < dts.length(); i++) {
            if (!Double.isNaN(dh[i]) && !Double.isNaN(dl[i]) && !Double.isNaN(dc[i])) valid.add(i);
        }
        if (valid.size() < 2) return null;
        int last = valid.get(valid.size() - 1);
        String lastDate = Sched.fmt(dts.getLong(last) * 1000L, "yyyy-MM-dd");
        int prev = lastDate.equals(Sched.todayStr()) ? valid.get(valid.size() - 2) : last;
        double H = dh[prev], L = dl[prev], C = dc[prev];
        double P = (H + L + C) / 3, BC = (H + L) / 2, TC = 2 * P - BC;
        if (BC > TC) { double t = BC; BC = TC; TC = t; }

        JSONObject in = chart(sym, "5m", "1d");
        JSONObject iq = in.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0);
        double[] o = arr(iq, "open"), h = arr(iq, "high"), l = arr(iq, "low"), cl = arr(iq, "close"), v = arr(iq, "volume");
        double sumPV = 0, sumV = 0, dayHigh = -1, dayLow = Double.MAX_VALUE, open = Double.NaN, ltp = Double.NaN;
        List<Double> closes = new ArrayList<>();
        for (int i = 0; i < cl.length; i++) {
            if (Double.isNaN(cl[i]) || Double.isNaN(h[i]) || Double.isNaN(l[i])) continue;
            if (Double.isNaN(open) && i < o.length && !Double.isNaN(o[i])) open = o[i];
            double vol = i < v.length && !Double.isNaN(v[i]) ? v[i] : 0;
            double tp = (h[i] + l[i] + cl[i]) / 3;
            sumPV += tp * vol;
            sumV += vol;
            dayHigh = Math.max(dayHigh, h[i]);
            dayLow = Math.min(dayLow, l[i]);
            ltp = cl[i];
            closes.add(cl[i]);
        }
        if (Double.isNaN(ltp)) return null;

        JSONObject r = new JSONObject();
        r.put("ltp", r2(ltp));
        r.put("change_pct", r2((ltp - C) / C * 100));
        if (!Double.isNaN(open)) r.put("day_open", r2(open));
        r.put("day_high", r2(dayHigh));
        r.put("day_low", r2(dayLow));
        r.put("vwap", sumV > 0 ? (Object) r2(sumPV / sumV) : JSONObject.NULL);
        r.put("prev_high", r2(H));
        r.put("prev_low", r2(L));
        r.put("prev_close", r2(C));
        r.put("cpr_pivot", r2(P));
        r.put("cpr_bc", r2(BC));
        r.put("cpr_tc", r2(TC));
        r.put("cpr_width_pct", r2((TC - BC) / P * 100));
        r.put("r1", r2(2 * P - L));
        r.put("s1", r2(2 * P - H));
        JSONArray last6 = new JSONArray();
        for (int i = Math.max(0, closes.size() - 6); i < closes.size(); i++) last6.put(r2(closes.get(i)));
        r.put("last_6_closes_5m", last6);

        // last closed 5-min candle (forming candle-ah vidu)
        JSONArray its = in.optJSONArray("timestamp");
        long nowSec = System.currentTimeMillis() / 1000L;
        for (int i = cl.length - 1; i >= 0 && its != null && i < its.length(); i--) {
            if (Double.isNaN(cl[i]) || Double.isNaN(h[i]) || Double.isNaN(l[i]) || i >= o.length || Double.isNaN(o[i])) continue;
            long ts = its.getLong(i);
            if (ts + 300 > nowSec) continue;
            JSONObject cd = new JSONObject();
            cd.put("time", Sched.fmt(ts * 1000L, "HH:mm"));
            cd.put("open", r2(o[i]));
            cd.put("high", r2(h[i]));
            cd.put("low", r2(l[i]));
            cd.put("close", r2(cl[i]));
            cd.put("volume", i < v.length && !Double.isNaN(v[i]) ? (long) v[i] : 0);
            r.put("last_candle_5m", cd);
            break;
        }
        return r;
    }

    // ---------------- Haiku ----------------
    static final String PROMPT =
            "Nee oru NSE intraday CPR + VWAP technical analyst. Keela irukkura data-vai mattum vechchu, "
            + "report tool-la ovvoru stock-kkum oru item kudu:\n"
            + "- action: BUY / SELL / WAIT. Guide: price CPR tc-kkum VWAP-kkum mela = BUY; "
            + "CPR bc-kkum VWAP-kkum keela = SELL; matha ellaam (naduvula, mixed, data illa) = WAIT.\n"
            + "- price: ltp. sl: BUY-ku price-kku keela irukkura nearest level (tc / VWAP / S1), "
            + "SELL-ku price-kku mela irukkura nearest level (bc / VWAP / R1). "
            + "target: BUY-ku R1 illa day high, SELL-ku S1 illa day low. WAIT-ku sl, target 0.\n"
            + "- reason: oru short line Tanglish (Tamil in English letters).\n"
            + "Data-la irukkura numbers mattum use pannu. \"Urudhi\", \"sure profit\" maadhiri words use pannaadha.\n\n"
            + "DATA:\n";

    static JSONObject reportTool() throws Exception {
        JSONObject item = new JSONObject();
        item.put("type", "object");
        JSONObject props = new JSONObject();
        props.put("symbol", new JSONObject().put("type", "string"));
        props.put("action", new JSONObject().put("type", "string")
                .put("enum", new JSONArray().put("BUY").put("SELL").put("WAIT")));
        props.put("price", new JSONObject().put("type", "number"));
        props.put("sl", new JSONObject().put("type", "number"));
        props.put("target", new JSONObject().put("type", "number"));
        props.put("reason", new JSONObject().put("type", "string")
                .put("description", "oru short line Tanglish"));
        item.put("properties", props);
        item.put("required", new JSONArray().put("symbol").put("action").put("price").put("sl").put("target").put("reason"));

        JSONObject schema = new JSONObject();
        schema.put("type", "object");
        schema.put("properties", new JSONObject().put("items",
                new JSONObject().put("type", "array").put("items", item)));
        schema.put("required", new JSONArray().put("items"));

        JSONObject tool = new JSONObject();
        tool.put("name", "report");
        tool.put("description", "Ovvoru stock-kkum analysis result");
        tool.put("input_schema", schema);
        return tool;
    }

    static JSONArray salvage(String txt) {
        JSONArray out = new JSONArray();
        Matcher m = Pattern.compile("\\{[^{}]*\"symbol\"[^{}]*\\}").matcher(txt);
        while (m.find()) {
            try { out.put(new JSONObject(m.group())); } catch (Exception ignored) { }
        }
        return out;
    }

    static JSONArray analyse(Context c, JSONArray payload) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", Prefs.model(c));
        body.put("max_tokens", Math.min(8000, 400 * payload.length() + 600));
        JSONArray msgs = new JSONArray();
        JSONObject m = new JSONObject();
        m.put("role", "user");
        m.put("content", PROMPT + payload.toString());
        msgs.put(m);
        body.put("messages", msgs);
        body.put("tools", new JSONArray().put(reportTool()));
        body.put("tool_choice", new JSONObject().put("type", "tool").put("name", "report"));

        Map<String, String> h = new HashMap<>();
        h.put("x-api-key", Prefs.claudeKey(c));
        h.put("anthropic-version", "2023-06-01");
        String res = Http.post("https://api.anthropic.com/v1/messages", body.toString(), "application/json", h);

        JSONObject r = new JSONObject(res);
        String stop = r.optString("stop_reason");
        JSONArray content = r.getJSONArray("content");
        JSONArray items = null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < content.length(); i++) {
            JSONObject b = content.getJSONObject(i);
            if ("tool_use".equals(b.optString("type"))) {
                JSONObject in = b.optJSONObject("input");
                if (in != null) items = in.optJSONArray("items");
            } else if ("text".equals(b.optString("type"))) {
                sb.append(b.optString("text"));
            }
        }
        if (items == null || items.length() == 0) {
            String txt = sb.toString().trim();
            Prefs.log(c, "Haiku format maari vandhuchu (stop=" + stop + "): "
                    + txt.substring(0, Math.min(150, txt.length())));
            items = salvage(txt);
        }
        if (items.length() == 0) {
            throw new Exception("Haiku reply puriyala (stop=" + stop + "). Log paarunga.");
        }
        if ("max_tokens".equals(stop)) Prefs.log(c, "Haiku reply konjam cut aachu, kidaichadha mattum kaatturen");
        return items;
    }

    // ---------------- Telegram ----------------
    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String emoji(String bias) {
        String b = bias.toLowerCase();
        if (b.startsWith("bull") || b.startsWith("buy")) return E_GREEN;
        if (b.startsWith("bear") || b.startsWith("sell")) return E_RED;
        return E_YELLOW;
    }

    static List<String> split(String text, int limit) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String para : text.split("\n\n")) {
            if (cur.length() > 0 && cur.length() + para.length() + 2 > limit) {
                parts.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append("\n\n");
            cur.append(para);
        }
        if (cur.length() > 0) parts.add(cur.toString());
        return parts;
    }

    static boolean tg(Context c, String html) {
        String token = Prefs.tgToken(c), chat = Prefs.chatId(c);
        if (!Prefs.tgOn(c)) return false;
        if (token.isEmpty() || chat.isEmpty()) {
            Prefs.log(c, "Telegram token / chat id illa");
            return false;
        }
        boolean ok = true;
        for (String chunk : split(html, 3500)) {
            try {
                Http.post("https://api.telegram.org/bot" + token + "/sendMessage",
                        Http.form("chat_id", chat, "text", chunk, "parse_mode", "HTML",
                                "disable_web_page_preview", "true"),
                        "application/x-www-form-urlencoded", null);
            } catch (Exception e) {
                ok = false;
                Prefs.log(c, "Telegram error: " + e.getMessage());
            }
        }
        return ok;
    }

    // ---------------- main run ----------------
    static void run(Context c, boolean manual) throws Exception {
        synchronized (LOCK) {
            if (Prefs.claudeKey(c).isEmpty()) throw new Exception("Settings-la Claude API key podunga");
            Prefs.log(c, "Chartink check panren...");
            JSONArray rows = fetchScan(c);
            String now = Sched.nowStr("HH:mm");
            Prefs.put(c, "last", now + "  (" + rows.length() + " stocks)");
            Prefs.log(c, "Scanner la " + rows.length() + " stocks");

            JSONObject today = Prefs.today(c);
            // pazhaya version-la analysis fail aana combined row-ah remove panni, andha stocks-ah thirumba analyse pannu
            JSONArray oldSigs = today.getJSONArray("signals");
            JSONArray goodSigs = new JSONArray();
            Set<String> redo = new HashSet<>();
            for (int i = 0; i < oldSigs.length(); i++) {
                JSONObject sg = oldSigs.getJSONObject(i);
                String sy = sg.optString("symbol");
                if (sy.contains(",")) { for (String x : sy.split(",")) redo.add(x.trim()); }
                else goodSigs.put(sg);
            }
            if (!redo.isEmpty()) {
                today.put("signals", goodSigs);
                JSONArray keep = new JSONArray();
                JSONArray old = today.getJSONArray("symbols");
                for (int i = 0; i < old.length(); i++) if (!redo.contains(old.getString(i))) keep.put(old.getString(i));
                today.put("symbols", keep);
                Prefs.saveToday(c, today);
            }
            JSONArray syms = today.getJSONArray("symbols");
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < syms.length(); i++) seen.add(syms.getString(i));

            JSONArray payload = new JSONArray();
            List<String> newSyms = new ArrayList<>();
            List<String> done = new ArrayList<>();
            StringBuilder candleLog = new StringBuilder();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.getJSONObject(i);
                String sym = r.optString("nsecode", "").trim();
                if (sym.isEmpty() || done.contains(sym)) continue;
                done.add(sym);
                JSONObject d = null;
                try {
                    d = stockData(sym);
                } catch (Exception e) {
                    Prefs.log(c, sym + " data error: " + e.getMessage());
                }
                JSONObject cd = d == null ? null : d.optJSONObject("last_candle_5m");
                candleLog.append("\n  ").append(seen.contains(sym) ? "  " : "* ").append(sym);
                if (cd != null) {
                    candleLog.append("  ").append(cd.optString("time"))
                            .append("  O ").append(cd.opt("open"))
                            .append("  H ").append(cd.opt("high"))
                            .append("  L ").append(cd.opt("low"))
                            .append("  C ").append(cd.opt("close"))
                            .append("  V ").append(cd.opt("volume"));
                    if (d.has("vwap") && !d.isNull("vwap")) candleLog.append("  VWAP ").append(d.opt("vwap"));
                } else {
                    candleLog.append("  candle data illa");
                }
                if (seen.contains(sym)) continue;
                JSONObject p = new JSONObject();
                p.put("symbol", sym);
                p.put("scanner_close", r.opt("close"));
                p.put("scanner_change_pct", r.opt("per_chg"));
                p.put("scanner_volume", r.opt("volume"));
                p.put("data", d == null ? JSONObject.NULL : d);
                payload.put(p);
                newSyms.add(sym);
            }
            if (candleLog.length() > 0) {
                Prefs.log(c, "5-min candle (* = puthu stock):" + candleLog);
            }

            if (payload.length() == 0) {
                Prefs.log(c, "Puthu signal illa");
                if (manual) {
                    Notify.signal(c, "PN NSE", "Puthu signal illa (" + rows.length() + " stocks scanner la)");
                }
                if (Prefs.statusOn(c) || manual) {
                    tg(c, E_OK + " <b>PN NSE check " + now + "</b>\n"
                            + "Scanner-la " + rows.length() + " stocks"
                            + (rows.length() > 0 ? ", ellaam already anuppiyaachu." : ".")
                            + " Puthusaa edhuvum illa.\n"
                            + "Inniki mottham: " + today.getJSONArray("signals").length() + " signals\n"
                            + "Adutha check: " + nextStr(c));
                }
                summaryIfLast(c, manual);
                return;
            }

            Prefs.log(c, "Haiku: " + String.join(", ", newSyms));
            JSONArray items = analyse(c, payload);

            Map<String, String> ltp = new HashMap<>();
            for (int i = 0; i < payload.length(); i++) {
                JSONObject p = payload.getJSONObject(i);
                JSONObject d = p.optJSONObject("data");
                Object val = (d != null && d.has("ltp")) ? d.opt("ltp") : p.opt("scanner_close");
                ltp.put(p.getString("symbol"), String.valueOf(val));
            }

            JSONArray sigs = today.getJSONArray("signals");
            StringBuilder msg = new StringBuilder("<b>" + E_CHART + " PN NSE " + Sched.nowStr("HH:mm") + "</b>");
            StringBuilder plain = new StringBuilder();
            List<String> waits = new ArrayList<>();
            int calls = 0;
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                String sym = it.optString("symbol", "?");
                String act = it.optString("action", it.optString("bias", "WAIT")).toUpperCase();
                String price = num(it.opt("price"), ltp.containsKey(sym) ? ltp.get(sym) : "-");
                String sl = num(it.opt("sl"), "-");
                String tgt = num(it.opt("target"), "-");
                String reason = it.optString("reason", it.optString("summary", ""));
                boolean trade = act.startsWith("BUY") || act.startsWith("SELL");
                String levels = trade ? ("Price " + price + "  |  SL " + sl + "  |  Target " + tgt) : ("Price " + price);
                JSONObject s = new JSONObject();
                s.put("time", now);
                s.put("symbol", sym);
                s.put("ltp", price);
                s.put("bias", act);
                s.put("summary", levels + "\n" + reason);
                sigs.put(s);
                if (trade) {
                    calls++;
                    msg.append("\n\n").append(emoji(act)).append(" <b>").append(esc(sym)).append(" - ")
                            .append(act).append("</b>\n").append(esc(levels));
                    if (!reason.isEmpty()) msg.append("\n<i>").append(esc(reason)).append("</i>");
                    plain.append(emoji(act)).append(" ").append(sym).append(" ").append(act)
                            .append(" @ ").append(price).append("  SL ").append(sl).append("\n");
                } else {
                    waits.add(sym);
                }
            }
            if (!waits.isEmpty()) {
                msg.append("\n\n").append(E_YELLOW).append(" WAIT: ").append(esc(String.join(", ", waits)));
            }
            msg.append("\n\n").append(E_WARN).append(" AI signal mattum, urudhi illa. SL kandippa podunga.");
            msg.append("\nAdutha check: ").append(nextStr(c));
            for (String s : newSyms) syms.put(s);
            Prefs.saveToday(c, today);

            if (Prefs.notifOn(c)) {
                Notify.signal(c, "PN NSE - " + calls + " BUY/SELL, " + waits.size() + " WAIT",
                        plain.length() > 0 ? plain.toString().trim() : "WAIT: " + String.join(", ", waits));
            }
            tg(c, msg.toString());
            Prefs.log(c, "Mudinjadhu");
            summaryIfLast(c, manual);
        }
    }

    static String num(Object o, String dflt) {
        if (o instanceof Number) {
            double d = ((Number) o).doubleValue();
            if (d == 0) return dflt;
            return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(Math.round(d * 100.0) / 100.0);
        }
        if (o instanceof String && !((String) o).isEmpty()) return (String) o;
        return dflt;
    }

    static String nextStr(Context c) {
        try {
            long now = System.currentTimeMillis();
            long t = Sched.nextSlot(c, now + 60000L);
            String d = Sched.fmt(t, "yyyy-MM-dd");
            return d.equals(Sched.todayStr()) ? Sched.fmt(t, "HH:mm") : Sched.fmt(t, "EEE HH:mm");
        } catch (Exception e) {
            return "-";
        }
    }

    // After the last check of the day, send a day summary once
    static void summaryIfLast(Context c, boolean manual) {
        try {
            if (manual) return;
            long t = Sched.nextSlot(c, System.currentTimeMillis() + 60000L);
            if (Sched.fmt(t, "yyyy-MM-dd").equals(Sched.todayStr())) return;
            if (Sched.todayStr().equals(Prefs.get(c, "summary_sent", ""))) return;
            Prefs.put(c, "summary_sent", Sched.todayStr());
            JSONArray sigs = Prefs.today(c).getJSONArray("signals");
            int bull = 0, bear = 0, side = 0;
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < sigs.length(); i++) {
                JSONObject s = sigs.getJSONObject(i);
                String b = s.optString("bias", "").toLowerCase();
                if (b.startsWith("bull") || b.startsWith("buy")) bull++;
                else if (b.startsWith("bear") || b.startsWith("sell")) bear++;
                else side++;
                if (i > 0) names.append(", ");
                names.append(emoji(s.optString("bias", ""))).append(" ").append(esc(s.optString("symbol")));
            }
            tg(c, E_LIST + " <b>PN NSE - Inniki summary</b>\n"
                    + "Mottham " + sigs.length() + " signals: " + E_GREEN + " " + bull + " BUY, "
                    + E_RED + " " + bear + " SELL, " + E_YELLOW + " " + side + " WAIT\n"
                    + (names.length() > 0 ? names + "\n" : "")
                    + "Adutha check: " + Sched.fmt(t, "EEE dd-MM HH:mm"));
        } catch (Exception e) {
            Prefs.log(c, "Summary error: " + e.getMessage());
        }
    }

    static void errorMsg(Context c, String err) {
        if (!Prefs.statusOn(c)) return;
        tg(c, E_ERR + " <b>PN NSE check " + Sched.nowStr("HH:mm") + "</b>\n"
                + esc(String.valueOf(err)) + "\n"
                + "Adutha check: " + nextStr(c));
    }

    // Self-test without Claude / Telegram (used by CI emulator test)
    static void dry(Context c) {
        try {
            Prefs.log(c, "DRY: next slot = "
                    + Sched.fmt(Sched.nextSlot(c, System.currentTimeMillis()), "EEE dd-MM HH:mm"));
        } catch (Exception e) {
            Prefs.log(c, "DRY: schedule error " + e);
        }
        List<String> syms = new ArrayList<>();
        try {
            JSONArray rows = fetchScan(c, true);
            Prefs.log(c, "DRY: chartink OK, rows=" + rows.length());
            Prefs.put(c, "last", "DRY " + rows.length() + " stocks");
            for (int i = 0; i < Math.min(3, rows.length()); i++) {
                JSONObject r = rows.getJSONObject(i);
                Prefs.log(c, "DRY: row " + r.toString());
                syms.add(r.optString("nsecode"));
            }
        } catch (Exception e) {
            Prefs.log(c, "DRY: chartink error " + e);
        }
        if (syms.isEmpty()) syms.add("SBIN");
        for (String s : syms) {
            try {
                JSONObject d = stockData(s);
                Prefs.log(c, "DRY: yahoo " + s + " = " + d);
            } catch (Exception e) {
                Prefs.log(c, "DRY: yahoo " + s + " error " + e);
            }
        }
        Prefs.log(c, "DRY: done");
    }

    static void test(Context c) {
        Notify.signal(c, "PN NSE", E_OK + " Test notification work aagudhu!");
        boolean ok = tg(c, E_OK + " PN NSE test message. Telegram alerts work aagudhu!");
        Prefs.log(c, ok ? "Test alert anuppiyaachu" : "Test: Telegram anuppala (Log paarunga / Settings check pannunga)");
    }
}
