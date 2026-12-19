package com.nafza.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Remembers how often and how recently each app was opened, plus the manual order the user set by dragging. */
public final class UsageStore {

    private static final String FILE = "nafza_usage";
    private static final String KEY_ORDER = "manual_order";
    private static final String P_COUNT = "c:";
    private static final String P_LAST = "t:";

    private final SharedPreferences sp;

    public UsageStore(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public void recordOpen(String pkg) {
        if (pkg == null) return;
        sp.edit()
                .putInt(P_COUNT + pkg, count(pkg) + 1)
                .putLong(P_LAST + pkg, System.currentTimeMillis())
                .apply();
    }

    public int count(String pkg) {
        return pkg == null ? 0 : sp.getInt(P_COUNT + pkg, 0);
    }

    public long lastUsed(String pkg) {
        return pkg == null ? 0L : sp.getLong(P_LAST + pkg, 0L);
    }

    /** Higher means more used: open count plus a bonus for how recently it was opened. */
    public double score(String pkg) {
        int count = count(pkg);
        long last = lastUsed(pkg);
        if (count == 0 || last <= 0L) return 0d;
        long age = System.currentTimeMillis() - last;
        double bonus;
        if (age < 10 * 60 * 1000L) bonus = 30d;
        else if (age < 60 * 60 * 1000L) bonus = 20d;
        else if (age < 6 * 60 * 60 * 1000L) bonus = 12d;
        else if (age < 24 * 60 * 60 * 1000L) bonus = 8d;
        else if (age < 3 * 24 * 60 * 60 * 1000L) bonus = 4d;
        else if (age < 7 * 24 * 60 * 60 * 1000L) bonus = 2d;
        else bonus = 0d;
        return count + bonus;
    }

    /** Packages the user placed by hand, in the order they dropped them. Empty when never reordered. */
    public List<String> manualOrder() {
        String raw = sp.getString(KEY_ORDER, "");
        List<String> out = new ArrayList<String>();
        if (raw == null || raw.length() == 0) return out;
        String[] parts = raw.split("\n");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.length() > 0) out.add(p);
        }
        return out;
    }

    public int manualIndex(String pkg) {
        if (pkg == null) return -1;
        return manualOrder().indexOf(pkg);
    }

    public boolean hasManualOrder() {
        return !manualOrder().isEmpty();
    }

    public void setManualOrder(List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pkgs.size(); i++) {
            String p = pkgs.get(i);
            if (p == null || p.length() == 0) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(p);
        }
        sp.edit().putString(KEY_ORDER, sb.toString()).apply();
    }

    public void clearManualOrder() {
        sp.edit().remove(KEY_ORDER).apply();
    }

    static List<String> packagesOf(List<AppInfo> apps) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < apps.size(); i++) out.add(apps.get(i).pkg);
        return out;
    }
}
