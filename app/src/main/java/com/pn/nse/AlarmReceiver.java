package com.pn.nse;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!Prefs.running(c)) return;
        try {
            c.startForegroundService(new Intent(c, ScanService.class));
        } catch (Exception e) {
            Prefs.log(c, "Service start error: " + e);
        }
        Sched.scheduleNext(c);
    }
}
