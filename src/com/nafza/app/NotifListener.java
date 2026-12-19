package com.nafza.app;

import android.app.Notification;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Learns which apps actually post notifications, and adds them to the floating-window list. */
public class NotifListener extends NotificationListenerService {

    @Override
    public void onListenerConnected() {
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (Throwable t) {
            return;
        }
        if (active == null) return;
        for (int i = 0; i < active.length; i++) handle(active[i]);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        handle(sbn);
    }

    private void handle(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.length() == 0) return;
        if (pkg.equals(getPackageName())) return;
        if (pkg.equals("android") || pkg.startsWith("com.android.") || pkg.startsWith("com.google.android.gms")
                || pkg.contains("systemui") || pkg.startsWith("com.transsion.")) return;
        Notification n = sbn.getNotification();
        if (n == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            String channel = n.getChannelId();
            if (channel == null || channel.length() == 0) return;
        }
        try {
            new NotifStore(this).addDetected(pkg);
        } catch (Throwable ignored) {}
    }
}
