package com.nafza.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Which apps are allowed to open in a floating window. Built from apps that post notifications, editable by the user. */
public final class NotifStore {

    private static final String FILE = "nafza_windows";
    private static final String KEY_ALLOWED = "allowed";
    private static final String KEY_BLOCKED = "blocked";
    private static final String KEY_SEEDED = "seeded";

    /** Messaging and mail apps that ship with notification channels; only added when installed. */
    private static final String[] SEED = {
            "com.whatsapp", "org.telegram.messenger", "com.facebook.orca", "com.google.android.gm",
            "com.microsoft.office.outlook", "com.viber.voip", "com.discord", "com.slack",
            "com.microsoft.teams", "com.google.android.apps.messaging", "com.android.mms",
            "com.instagram.android", "com.snapchat.android", "com.facebook.katana",
            "com.twitter.android", "com.linkedin.android", "com.google.android.calendar",
            "com.yahoo.mobile.client.android.mail", "com.samsung.android.messaging"
    };

    private final SharedPreferences sp;

    public NotifStore(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public Set<String> allowed() {
        Set<String> s = sp.getStringSet(KEY_ALLOWED, null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public Set<String> blocked() {
        Set<String> s = sp.getStringSet(KEY_BLOCKED, null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public boolean isAllowed(String pkg) {
        return pkg != null && allowed().contains(pkg);
    }

    public void allow(String pkg) {
        if (pkg == null) return;
        Set<String> a = allowed();
        Set<String> b = blocked();
        a.add(pkg);
        b.remove(pkg);
        save(a, b);
    }

    public void block(String pkg) {
        if (pkg == null) return;
        Set<String> a = allowed();
        Set<String> b = blocked();
        a.remove(pkg);
        b.add(pkg);
        save(a, b);
    }

    /** Called when a notification from this app is seen: it counts as a notifying app unless the user blocked it. */
    public void addDetected(String pkg) {
        if (pkg == null) return;
        if (blocked().contains(pkg)) return;
        Set<String> a = allowed();
        if (a.add(pkg)) save(a, blocked());
    }

    /** Adds installed messaging/mail apps once, so the list is usable before notification access is granted. */
    public void seedIfNeeded(List<AppInfo> installed) {
        if (sp.getBoolean(KEY_SEEDED, false)) return;
        Set<String> a = allowed();
        Set<String> b = blocked();
        for (int i = 0; i < SEED.length; i++) {
            for (int j = 0; j < installed.size(); j++) {
                if (installed.get(j).pkg.equals(SEED[i]) && !b.contains(SEED[i])) {
                    a.add(SEED[i]);
                    break;
                }
            }
        }
        sp.edit().putStringSet(KEY_ALLOWED, a).putBoolean(KEY_SEEDED, true).apply();
    }

    private void save(Set<String> allowed, Set<String> blocked) {
        sp.edit().putStringSet(KEY_ALLOWED, allowed).putStringSet(KEY_BLOCKED, blocked).apply();
    }

    /** True when the user has granted notification access to this app. */
    public static boolean hasAccess(Context c) {
        try {
            String flat = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            return flat != null && flat.contains(c.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }
}
