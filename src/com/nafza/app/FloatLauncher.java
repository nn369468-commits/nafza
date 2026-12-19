package com.nafza.app;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/** Opens an installed app either in a freeform (floating) window or full screen. */
public final class FloatLauncher {

    public static final int MODE_FLOATING = 0;
    public static final int MODE_FULL = 1;

    public static final int RESULT_OK = 0;
    public static final int RESULT_NO_INTENT = 1;
    public static final int RESULT_FAILED = 2;

    private static final int WINDOWING_MODE_FREEFORM = 5;
    private static final String KEY_WINDOWING_MODE = "android.activity.windowingMode";
    private static final String SETTING_FREEFORM = "enable_freeform_support";
    private static final String SETTING_RESIZABLE = "force_resizable_activities";

    private FloatLauncher() {}

    /** True when the system can host freeform windows (feature flag or developer setting). */
    public static boolean freeformSupported(Context c) {
        try {
            if (c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) {
                return true;
            }
        } catch (Throwable ignored) {}
        return globalOn(c, SETTING_FREEFORM);
    }

    public static boolean forceResizableOn(Context c) {
        return globalOn(c, SETTING_RESIZABLE);
    }

    /** Reads the launch activity's resizeMode field (hidden from the SDK, read by reflection). */
    public static boolean isResizable(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            Intent i = pm.getLaunchIntentForPackage(pkg);
            if (i == null) return true;
            ResolveInfo ri = pm.resolveActivity(i, 0);
            if (ri == null || ri.activityInfo == null) return true;
            java.lang.reflect.Field f = ActivityInfo.class.getField("resizeMode");
            int mode = f.getInt(ri.activityInfo);
            return mode != 0;
        } catch (Throwable t) {
            return true;
        }
    }

    private static boolean globalOn(Context c, String key) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), key, 0) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Window bounds in screen pixels, sized from the saved scale (0.5 - 0.92). */
    public static Rect bounds(Context c, float scale) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int sw = dm.widthPixels;
        int sh = dm.heightPixels;
        int w = Math.round(sw * scale);
        int h = Math.round(sh * scale * 0.92f);
        int top = Math.round(sh * 0.10f);
        int bottomLimit = sh - dp(c, 28);
        if (top + h > bottomLimit) top = Math.max(dp(c, 40), bottomLimit - h);
        int left = (sw - w) / 2;
        return new Rect(left, top, left + w, top + h);
    }

    public static int open(Context c, String pkg, int mode, float scale) {
        PackageManager pm = c.getPackageManager();
        Intent intent;
        try {
            intent = pm.getLaunchIntentForPackage(pkg);
        } catch (Throwable t) {
            intent = null;
        }
        if (intent == null) return RESULT_NO_INTENT;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean floating = mode == MODE_FLOATING && freeformSupported(c);
        try {
            if (floating) {
                intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
                ActivityOptions opts = ActivityOptions.makeBasic();
                opts.setLaunchBounds(bounds(c, scale));
                Bundle b = opts.toBundle();
                b.putInt(KEY_WINDOWING_MODE, WINDOWING_MODE_FREEFORM);
                c.startActivity(intent, b);
            } else {
                c.startActivity(intent);
            }
            return RESULT_OK;
        } catch (Throwable t) {
            try {
                c.startActivity(intent);
                return RESULT_OK;
            } catch (Throwable t2) {
                return RESULT_FAILED;
            }
        }
    }

    /** True when a root shell answers with uid 0. */
    public static boolean rootAvailable() {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            String out = readAll(p, 6000);
            int code = p.waitFor();
            return code == 0 && out != null && out.contains("uid=0");
        } catch (Throwable t) {
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    /** Turns on freeform window support through a root shell. Needs a reboot after. */
    public static boolean enableFreeformByRoot() {
        Process p = null;
        String cmd = "settings put global " + SETTING_FREEFORM + " 1; "
                + "settings get global " + SETTING_FREEFORM;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            String out = readAll(p, 15000);
            int code = p.waitFor();
            return code == 0 && out != null && out.contains("1");
        } catch (Throwable t) {
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    /** Turns forced resizing on or off through a root shell. Independent of the freeform switch. */
    public static boolean setForceResizableByRoot(boolean on) {
        Process p = null;
        String value = on ? "1" : "0";
        String cmd = "settings put global " + SETTING_RESIZABLE + " " + value + "; "
                + "settings get global " + SETTING_RESIZABLE;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            String out = readAll(p, 15000);
            int code = p.waitFor();
            return code == 0 && out != null && out.contains(value);
        } catch (Throwable t) {
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static String readAll(Process p, long timeoutMs) {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                if (r.ready()) {
                    line = r.readLine();
                    if (line == null) break;
                    sb.append(line).append('\n');
                } else {
                    try {
                        if (!p.waitFor(60, TimeUnit.MILLISECONDS)) {
                            if (!r.ready()) continue;
                        }
                    } catch (Throwable ignored) {}
                    if (!p.isAlive()) break;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Throwable ignored) {}
        }
        return sb.toString();
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
