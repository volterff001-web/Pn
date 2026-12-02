package com.pn.nse;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

public class Notify {

    static final String CH_RUN = "pn_run";
    static final String CH_SIG = "pn_sig";
    static final int ID_ONGOING = 1;

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_RUN, "Scanner running",
                NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_SIG, "Signals",
                NotificationManager.IMPORTANCE_HIGH));
    }

    static PendingIntent openApp(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static Notification ongoing(Context c, String text) {
        channels(c);
        return new Notification.Builder(c, CH_RUN)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("PN NSE")
                .setContentText(text)
                .setContentIntent(openApp(c))
                .setOngoing(true)
                .build();
    }

    static void signal(Context c, String title, String text) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_SIG)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(openApp(c))
                .setAutoCancel(true)
                .build();
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.notify((int) (System.currentTimeMillis() % 100000) + 10, n);
    }
}
