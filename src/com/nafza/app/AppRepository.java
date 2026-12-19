package com.nafza.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class AppRepository {
    private AppRepository() {}

    public static List<AppInfo> load(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris;
        try {
            ris = pm.queryIntentActivities(main, 0);
        } catch (Throwable t) {
            return new ArrayList<AppInfo>();
        }
        List<AppInfo> out = new ArrayList<AppInfo>();
        String self = ctx.getPackageName();
        for (int i = 0; i < ris.size(); i++) {
            ResolveInfo ri = ris.get(i);
            if (ri == null || ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || pkg.equals(self)) continue;
            boolean dup = false;
            for (int j = 0; j < out.size(); j++) {
                if (out.get(j).pkg.equals(pkg)) { dup = true; break; }
            }
            if (dup) continue;
            CharSequence lbl = null;
            Drawable icon = null;
            try { lbl = ri.loadLabel(pm); } catch (Throwable ignored) {}
            try { icon = ri.loadIcon(pm); } catch (Throwable ignored) {}
            String label = lbl == null ? pkg : lbl.toString().trim();
            if (label.length() == 0) label = pkg;
            boolean sys = ri.activityInfo.applicationInfo != null
                    && (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            out.add(new AppInfo(pkg, label, icon, sys));
        }
        final Collator col = Collator.getInstance(new Locale("ar", "EG"));
        Collections.sort(out, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                return col.compare(a.label, b.label);
            }
        });
        return out;
    }
}
