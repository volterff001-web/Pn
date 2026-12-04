package com.pn.nse;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;

public class ScanService extends Service {

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, final int startId) {
        Notification n = Notify.ongoing(this, "Scanner check panren...");
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                startForeground(Notify.ID_ONGOING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(Notify.ID_ONGOING, n);
            }
        } catch (Exception e) {
            Prefs.log(this, "Foreground error: " + e);
        }
        final boolean manual = intent != null && intent.getBooleanExtra("manual", false);
        final boolean test = intent != null && intent.getBooleanExtra("test", false);
        final boolean dry = intent != null && intent.getBooleanExtra("dry", false);
        new Thread(() -> {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pn:scan");
            wl.acquire(5 * 60 * 1000L);
            try {
                if (dry) Scanner.dry(this);
                else if (test) Scanner.test(this);
                else Scanner.run(this, manual);
            } catch (Throwable t) {
                Prefs.log(this, "Error: " + t.getMessage());
                if (!test && !dry) Scanner.errorMsg(this, t.getMessage());
                if (manual) Notify.signal(this, "PN NSE error", String.valueOf(t.getMessage()));
            } finally {
                if (wl.isHeld()) wl.release();
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf(startId);
            }
        }).start();
        return START_NOT_STICKY;
    }
}
