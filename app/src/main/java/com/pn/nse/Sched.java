package com.pn.nse;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class Sched {

    static final TimeZone IST = TimeZone.getTimeZone("Asia/Kolkata");

    static String fmt(long t, String pattern) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US);
        f.setTimeZone(IST);
        return f.format(new Date(t));
    }

    static String nowStr(String pattern) { return fmt(System.currentTimeMillis(), pattern); }

    static String todayStr() { return nowStr("yyyy-MM-dd"); }

    static int[] hm(String s) {
        String[] p = s.trim().split(":");
        int h = Integer.parseInt(p[0].trim());
        int m = Integer.parseInt(p[1].trim());
        if (h < 0 || h > 23 || m < 0 || m > 59) throw new IllegalArgumentException("time");
        return new int[]{h, m};
    }

    static long nextSlot(Context c, long now) {
        int[] st = hm(Prefs.start(c));
        int[] en = hm(Prefs.end(c));
        int step = Math.max(5, Prefs.every(c));
        Calendar day = Calendar.getInstance(IST);
        day.setTimeInMillis(now);
        for (int i = 0; i < 10; i++) {
            int dow = day.get(Calendar.DAY_OF_WEEK);
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
                Calendar t = (Calendar) day.clone();
                t.set(Calendar.HOUR_OF_DAY, st[0]);
                t.set(Calendar.MINUTE, st[1]);
                t.set(Calendar.SECOND, 0);
                t.set(Calendar.MILLISECOND, 0);
                Calendar e = (Calendar) day.clone();
                e.set(Calendar.HOUR_OF_DAY, en[0]);
                e.set(Calendar.MINUTE, en[1]);
                e.set(Calendar.SECOND, 0);
                e.set(Calendar.MILLISECOND, 0);
                while (!t.after(e)) {
                    if (t.getTimeInMillis() > now) return t.getTimeInMillis();
                    t.add(Calendar.MINUTE, step);
                }
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return now + 86400000L;
    }

    static PendingIntent pi(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class);
        return PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean canExact(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }

    static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (!Prefs.running(c)) {
            am.cancel(pi(c));
            Prefs.put(c, "next", "-");
            return;
        }
        long t;
        try {
            t = nextSlot(c, System.currentTimeMillis());
        } catch (Exception e) {
            Prefs.log(c, "Timing settings thappu: " + e.getMessage());
            return;
        }
        if (canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c));
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c));
        }
        Prefs.put(c, "next", fmt(t, "EEE dd-MM HH:mm"));
    }
}
