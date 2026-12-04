package com.pn.nse;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    static final String VERSION = "v1.5";
    static final int GOLD = 0xFFD4AF37, BG = 0xFF111111, PANEL = 0xFF1C1C1C, FG = 0xFFEEEEEE;
    static final int GREEN = 0xFF27AE60, RED = 0xFFC0392B, GREY = 0xFF8A8A8A;

    TextView status, next, last;
    LinearLayout list;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 5000); }
    };

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    Button btn(String s, int bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackgroundColor(bg);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : views) r.addView(v);
        return r;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        sv.addView(root);

        root.addView(text("PN NSE", 32, GOLD, true));
        root.addView(text(VERSION + "  •  Chartink CPR scanner • Haiku analysis • Telegram", 13, GREY, false));

        status = text("●  OFF", 30, RED, true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(20), 0, dp(12));
        root.addView(status);

        root.addView(row(btn("▶  START", GREEN, 0xFFFFFFFF, v -> start()),
                btn("■  STOP", RED, 0xFFFFFFFF, v -> stop())));
        root.addView(row(btn("Ippo check", 0xFF2C3E50, 0xFFFFFFFF, v -> runNow()),
                btn("Test alert", 0xFF16A085, 0xFFFFFFFF, v -> test())));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setBackgroundColor(PANEL);
        info.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.setMargins(dp(4), dp(10), dp(4), dp(10));
        info.setLayoutParams(ilp);
        next = text("Adutha check: -", 15, FG, false);
        last = text("Last check: -", 15, FG, false);
        info.addView(next);
        info.addView(last);
        root.addView(info);

        root.addView(row(btn("Settings", GOLD, 0xFF000000, v -> startActivity(new Intent(this, SettingsActivity.class))),
                btn("Log", 0xFF333333, 0xFFFFFFFF, v -> showLog()),
                btn("Battery", 0xFF333333, 0xFFFFFFFF, v -> battery())));

        TextView hdr = text("Inniki signals", 18, GOLD, true);
        hdr.setPadding(dp(4), dp(18), 0, dp(6));
        root.addView(hdr);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        setContentView(sv);
        Notify.channels(this);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        if (Prefs.running(this)) Sched.scheduleNext(this);
    }

    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(tick); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void start() {
        if (Prefs.claudeKey(this).isEmpty() || Prefs.tgToken(this).isEmpty()) {
            toast("Mudhalla Settings-la Claude key & Telegram token podunga");
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        if (!Sched.canExact(this) && Build.VERSION.SDK_INT >= 31) {
            toast("Alarms & reminders permission ON pannunga");
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) { }
        }
        Prefs.putB(this, "running", true);
        Sched.scheduleNext(this);
        Prefs.log(this, "START - scanner ON");
        toast("Scanner ON. Adutha check: " + Prefs.get(this, "next", "-"));
        refresh();
    }

    void stop() {
        Prefs.putB(this, "running", false);
        Sched.scheduleNext(this);
        Prefs.log(this, "STOP - scanner OFF");
        toast("Scanner OFF");
        refresh();
    }

    void runNow() {
        if (Prefs.claudeKey(this).isEmpty()) {
            toast("Settings-la Claude key podunga");
            return;
        }
        startForegroundService(new Intent(this, ScanService.class).putExtra("manual", true));
        toast("Check panren... konja nerathula result varum");
    }

    void test() {
        startForegroundService(new Intent(this, ScanService.class).putExtra("test", true));
        toast("Test alert anuppuren...");
    }

    void battery() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm.isIgnoringBatteryOptimizations(getPackageName())) {
            toast("Battery already Unrestricted ✅");
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    void showLog() {
        TextView t = text(Prefs.get(this, "log", "Log kaali"), 12, FG, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        t.setTextIsSelectable(true);
        ScrollView s = new ScrollView(this);
        s.addView(t);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Log").setView(s)
                .setPositiveButton("Close", null)
                .setNeutralButton("Clear", (d, w) -> Prefs.put(this, "log", ""))
                .show();
    }

    void refresh() {
        boolean on = Prefs.running(this);
        status.setText(on ? "●  ON" : "●  OFF");
        status.setTextColor(on ? GREEN : RED);
        next.setText("Adutha check: " + (on ? Prefs.get(this, "next", "-") : "-"));
        last.setText("Last check: " + Prefs.get(this, "last", "-"));

        list.removeAllViews();
        try {
            JSONArray sigs = Prefs.today(this).getJSONArray("signals");
            if (sigs.length() == 0) {
                list.addView(text("Inniki innum signal varala.", 14, GREY, false));
            }
            for (int i = sigs.length() - 1; i >= 0; i--) {
                final JSONObject s = sigs.getJSONObject(i);
                String bias = s.optString("bias", "-");
                String b = bias.toLowerCase();
                int col = (b.startsWith("bull") || b.startsWith("buy")) ? 0xFF2ECC71
                        : (b.startsWith("bear") || b.startsWith("sell")) ? 0xFFE74C3C : 0xFFF1C40F;
                TextView r = text(s.optString("time") + "   " + Scanner.emoji(bias) + "  "
                        + s.optString("symbol") + "   " + s.optString("ltp") + "   " + bias, 16, col, true);
                r.setBackgroundColor(PANEL);
                r.setPadding(dp(12), dp(12), dp(12), dp(12));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(dp(4), dp(3), dp(4), dp(3));
                r.setLayoutParams(lp);
                r.setOnClickListener(v -> new AlertDialog.Builder(this,
                        android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle(s.optString("symbol") + "  (" + s.optString("time") + ")")
                        .setMessage(s.optString("bias") + "\n\n" + s.optString("summary"))
                        .setPositiveButton("OK", null).show());
                list.addView(r);
            }
        } catch (Exception e) {
            list.addView(text("Error: " + e.getMessage(), 14, RED, false));
        }
    }
}
