package com.nafza.app;

import android.graphics.drawable.Drawable;

public final class AppInfo {
    public final String pkg;
    public final String label;
    public final Drawable icon;
    public final boolean system;

    public AppInfo(String pkg, String label, Drawable icon, boolean system) {
        this.pkg = pkg;
        this.label = label;
        this.icon = icon;
        this.system = system;
    }
}
