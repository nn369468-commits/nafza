package com.nafza.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public final class Prefs {
    private static final String FILE = "nafza";
    private static final String KEY_BUBBLE = "bubble";
    private static final String KEY_SCALE = "scale";
    private static final String KEY_FAV = "fav";

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean bubble() { return sp.getBoolean(KEY_BUBBLE, false); }

    public void setBubble(boolean v) { sp.edit().putBoolean(KEY_BUBBLE, v).apply(); }

    public float scale() { return sp.getFloat(KEY_SCALE, 0.78f); }

    public void setScale(float v) { sp.edit().putFloat(KEY_SCALE, v).apply(); }

    public Set<String> favorites() {
        Set<String> s = sp.getStringSet(KEY_FAV, null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public boolean isFav(String pkg) { return favorites().contains(pkg); }

    public void setFav(String pkg, boolean fav) {
        Set<String> s = favorites();
        if (fav) s.add(pkg); else s.remove(pkg);
        sp.edit().putStringSet(KEY_FAV, s).apply();
    }
}
