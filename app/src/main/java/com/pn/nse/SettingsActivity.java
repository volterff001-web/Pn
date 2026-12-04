package com.pn.nse;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    EditText claude, token, chat, screener, clause, start, end, every, model;
    CheckBox tgOn, notifOn, statusOn;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    EditText field(LinearLayout root, String label, String value, boolean secret, boolean multi) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(MainActivity.GREY);
        l.setTextSize(13);
        l.setPadding(0, dp(14), 0, dp(2));
        root.addView(l);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextColor(MainActivity.FG);
        e.setTextSize(15);
        int type = InputType.TYPE_CLASS_TEXT;
        if (secret) type |= InputType.TYPE_TEXT_VARIATION_PASSWORD;
        if (multi) {
            type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            e.setMinLines(3);
        }
        e.setInputType(type);
        root.addView(e);
        return e;
    }

    CheckBox check(LinearLayout root, String label, boolean v) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextColor(MainActivity.FG);
        c.setChecked(v);
        c.setPadding(0, dp(8), 0, dp(8));
        root.addView(c);
        return c;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(MainActivity.BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(MainActivity.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(30));
        sv.addView(root);

        TextView t = new TextView(this);
        t.setText("Settings");
        t.setTextSize(26);
        t.setTextColor(MainActivity.GOLD);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(t);

        claude = field(root, "Claude API key", Prefs.claudeKey(this), true, false);
        token = field(root, "Telegram bot token", Prefs.tgToken(this), true, false);
        chat = field(root, "Telegram chat ID", Prefs.chatId(this), false, false);
        screener = field(root, "Chartink screener link", Prefs.screener(this), false, false);
        clause = field(root, "Scan clause (optional - auto-ah kidaikkalaana mattum)", Prefs.clause(this), false, true);
        start = field(root, "Start time (HH:MM)", Prefs.start(this), false, false);
        end = field(root, "End time (HH:MM)", Prefs.end(this), false, false);
        every = field(root, "Evlo nimishathukku orudhadavai", String.valueOf(Prefs.every(this)), false, false);
        model = field(root, "AI model", Prefs.model(this), false, false);
        tgOn = check(root, "Telegram alerts ON", Prefs.tgOn(this));
        notifOn = check(root, "Phone notification ON", Prefs.notifOn(this));
        statusOn = check(root, "Ovvoru check-kum Telegram status message", Prefs.statusOn(this));

        Button save = new Button(this);
        save.setText("SAVE");
        save.setTextColor(0xFF000000);
        save.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        save.setBackgroundColor(MainActivity.GOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54));
        lp.setMargins(0, dp(20), 0, 0);
        save.setLayoutParams(lp);
        save.setOnClickListener(v -> save());
        root.addView(save);

        setContentView(sv);
    }

    void save() {
        String st = start.getText().toString().trim();
        String en = end.getText().toString().trim();
        String ev = every.getText().toString().trim();
        try {
            Sched.hm(st);
            Sched.hm(en);
            if (Integer.parseInt(ev) < 5) throw new IllegalArgumentException();
        } catch (Exception e) {
            Toast.makeText(this, "Time HH:MM format-la podunga, nimisham 5 illa adhukku mela", Toast.LENGTH_LONG).show();
            return;
        }
        Prefs.put(this, "claude_key", claude.getText().toString().trim());
        Prefs.put(this, "tg_token", token.getText().toString().trim());
        Prefs.put(this, "chat_id", chat.getText().toString().trim());
        Prefs.put(this, "screener", screener.getText().toString().trim());
        Prefs.put(this, "clause", clause.getText().toString().trim());
        Prefs.put(this, "start", st);
        Prefs.put(this, "end", en);
        Prefs.put(this, "every", ev);
        Prefs.put(this, "model", model.getText().toString().trim());
        Prefs.putB(this, "tg_on", tgOn.isChecked());
        Prefs.putB(this, "notif_on", notifOn.isChecked());
        Prefs.putB(this, "status_on", statusOn.isChecked());
        if (Prefs.running(this)) Sched.scheduleNext(this);
        Prefs.log(this, "Settings save aachu");
        Toast.makeText(this, "Save aachu ✅", Toast.LENGTH_SHORT).show();
        finish();
    }
}
