package com.nafza.app;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Orders app lists by usage, with the user's manual order taking precedence. */
public final class AppOrder {

    private AppOrder() {}

    public static void sort(List<AppInfo> list, final UsageStore usage, final boolean useManual) {
        if (list == null || list.size() < 2) return;
        final Map<String, Integer> manual = new HashMap<String, Integer>();
        if (useManual) {
            List<String> order = usage.manualOrder();
            for (int i = 0; i < order.size(); i++) manual.put(order.get(i), i);
        }
        Collections.sort(list, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                Integer ia = manual.get(a.pkg);
                Integer ib = manual.get(b.pkg);
                if (ia != null && ib != null) return ia - ib;
                if (ia != null) return -1;
                if (ib != null) return 1;
                double sa = usage.score(a.pkg);
                double sb = usage.score(b.pkg);
                if (sa != sb) return sa > sb ? -1 : 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }
}
