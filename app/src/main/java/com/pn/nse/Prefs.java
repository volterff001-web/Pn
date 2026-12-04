package com.pn.nse;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public class Prefs {

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("pn", Context.MODE_PRIVATE);
    }

    static String get(Context c, String k, String d) { return sp(c).getString(k, d); }
    static void put(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }
    static boolean getB(Context c, String k, boolean d) { return sp(c).getBoolean(k, d); }
    static void putB(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }

    static String claudeKey(Context c) { return get(c, "claude_key", "").trim(); }
    static String tgToken(Context c) { return get(c, "tg_token", "").trim(); }
    static String chatId(Context c) { return get(c, "chat_id", "9054626370").trim(); }
    static String screener(Context c) {
        return get(c, "screener", "https://chartink.com/screener/marketscale-trading-intraday-cpr").trim();
    }
    static String clause(Context c) { return get(c, "clause", ""); }
    static String start(Context c) { return get(c, "start", "09:20"); }
    static String end(Context c) { return get(c, "end", "15:20"); }
    static int every(Context c) {
        try { return Integer.parseInt(get(c, "every", "30").trim()); } catch (Exception e) { return 30; }
    }
    static String model(Context c) { return get(c, "model", "claude-haiku-5-5").trim(); }
    static boolean running(Context c) { return getB(c, "running", false); }
    static boolean tgOn(Context c) { return getB(c, "tg_on", true); }
    static boolean notifOn(Context c) { return getB(c, "notif_on", true); }
    static boolean statusOn(Context c) { return getB(c, "status_on", true); }

    static synchronized JSONObject today(Context c) {
        String d = Sched.todayStr();
        try {
            JSONObject o = new JSONObject(get(c, "today", "{}"));
            if (d.equals(o.optString("date"))) return o;
        } catch (Exception ignored) { }
        JSONObject o = new JSONObject();
        try {
            o.put("date", d);
            o.put("symbols", new JSONArray());
            o.put("signals", new JSONArray());
        } catch (Exception ignored) { }
        return o;
    }

    static synchronized void saveToday(Context c, JSONObject o) {
        put(c, "today", o.toString());
    }

    static synchronized void log(Context c, String msg) {
        String line = Sched.nowStr("dd-MM HH:mm:ss") + "  " + msg;
        String all = line + "\n" + get(c, "log", "");
        if (all.length() > 40000) all = all.substring(0, 40000);
        put(c, "log", all);
        android.util.Log.i("PN", msg);
    }
}
