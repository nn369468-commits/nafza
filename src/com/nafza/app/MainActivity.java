package com.nafza.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private Prefs prefs;
    private NotifStore store;
    private UsageStore usage;
    private AppAdapter adapter;
    private GridView grid;
    private EditText search;
    private TextView tabAll;
    private TextView tabAllowed;
    private TextView empty;
    private TextView statusText;
    private TextView btnStatus;
    private TextView btnNotif;
    private TextView chipSmall;
    private TextView chipMedium;
    private TextView chipLarge;
    private TextView diag;
    private Switch bubbleSwitch;
    private Switch switchResizable;

    private final List<AppInfo> all = new ArrayList<AppInfo>();
    private boolean allowedTab = false;
    private boolean rootOk = false;
    private boolean pendingBubble = false;
    private boolean binding = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            setup();
        } catch (Throwable t) {
            TextView tv = new TextView(this);
            tv.setText("مشكلة في التشغيل:\n" + t);
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(12f);
            tv.setPadding(40, 90, 40, 40);
            setContentView(tv);
        }
    }

    private void setup() {
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);
        store = new NotifStore(this);
        usage = new UsageStore(this);

        grid = (GridView) findViewById(R.id.grid);
        search = (EditText) findViewById(R.id.search);
        tabAll = (TextView) findViewById(R.id.tab_all);
        tabAllowed = (TextView) findViewById(R.id.tab_fav);
        empty = (TextView) findViewById(R.id.empty);
        statusText = (TextView) findViewById(R.id.status_text);
        btnStatus = (TextView) findViewById(R.id.btn_status);
        btnNotif = (TextView) findViewById(R.id.btn_notif);
        chipSmall = (TextView) findViewById(R.id.chip_small);
        chipMedium = (TextView) findViewById(R.id.chip_medium);
        chipLarge = (TextView) findViewById(R.id.chip_large);
        diag = (TextView) findViewById(R.id.diag);
        bubbleSwitch = (Switch) findViewById(R.id.switch_bubble);
        switchResizable = (Switch) findViewById(R.id.switch_resizable);

        adapter = new AppAdapter(this, new AppAdapter.Listener() {
            @Override
            public void onAppClick(AppInfo app) {
                openApp(app, allowedTab);
            }

            @Override
            public void onAppLongClick(AppInfo app) {
                showOptions(app);
            }

            @Override
            public void onOrderChanged(List<AppInfo> ordered) {
                usage.setManualOrder(UsageStore.packagesOf(ordered));
                toast(R.string.toast_order_saved);
            }
        });
        grid.setAdapter(adapter);
        new DragHelper(grid, adapter, new DragHelper.Callback() {
            @Override
            public void onHoldReleased(final AppInfo app) {
                grid.post(new Runnable() {
                    @Override
                    public void run() {
                        showOptions(app);
                    }
                });
            }
        });

        tabAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setTab(false); }
        });
        tabAllowed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setTab(true); }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) { refreshList(); }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        chipSmall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setScale(0.62f); }
        });
        chipMedium.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setScale(0.78f); }
        });
        chipLarge.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { setScale(0.92f); }
        });
        bubbleSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (binding) return;
                onBubbleToggled(checked);
            }
        });
        btnNotif.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { openNotifAccess(); }
        });
        switchResizable.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (binding) return;
                onResizableToggled(checked);
            }
        });

        setTab(false);
        refreshChips();
        loadApps();
        checkRoot();
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding = true;
        bubbleSwitch.setChecked(prefs.bubble());
        switchResizable.setChecked(FloatLauncher.forceResizableOn(this));
        binding = false;
        refreshStatus();
        refreshList();
        if (pendingBubble && Settings.canDrawOverlays(this)) {
            pendingBubble = false;
            prefs.setBubble(true);
            binding = true;
            bubbleSwitch.setChecked(true);
            binding = false;
        }
        if (prefs.bubble() && Settings.canDrawOverlays(this)) {
            startService(new Intent(this, OverlayService.class));
        }
    }

    private void loadApps() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppInfo> loaded = AppRepository.load(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        all.clear();
                        all.addAll(loaded);
                        store.seedIfNeeded(all);
                        refreshList();
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void checkRoot() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = FloatLauncher.rootAvailable();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        rootOk = ok;
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void setTab(boolean allowed) {
        allowedTab = allowed;
        tabAll.setBackgroundResource(allowed ? R.drawable.bg_pill : R.drawable.bg_pill_accent);
        tabAll.setTextColor(getResources().getColor(allowed ? R.color.text_secondary : R.color.bg));
        tabAllowed.setBackgroundResource(allowed ? R.drawable.bg_pill_accent : R.drawable.bg_pill);
        tabAllowed.setTextColor(getResources().getColor(allowed ? R.color.bg : R.color.text_secondary));
        refreshList();
    }

    private void refreshList() {
        if (adapter == null) return;
        Set<String> allowed = store.allowed();
        adapter.setFavorites(allowed);
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(new Locale("ar", "EG"));
        List<AppInfo> shown = new ArrayList<AppInfo>();
        for (int i = 0; i < all.size(); i++) {
            AppInfo a = all.get(i);
            if (allowedTab && !allowed.contains(a.pkg)) continue;
            if (q.length() > 0
                    && !a.label.toLowerCase(new Locale("ar", "EG")).contains(q)
                    && !a.pkg.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(a);
        }
        boolean canReorder = allowedTab && q.length() == 0;
        AppOrder.sort(shown, usage, canReorder);
        adapter.setDragEnabled(canReorder && shown.size() > 1);
        adapter.setItems(shown);
        if (shown.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            empty.setText(q.length() > 0 ? getString(R.string.empty_search)
                    : (allowedTab ? getString(R.string.empty_allowed) : getString(R.string.loading)));
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        boolean freeform = FloatLauncher.freeformSupported(this);
        boolean notif = NotifStore.hasAccess(this);
        int count = store.allowed().size();

        String status;
        if (!overlay) {
            status = getString(R.string.status_need_overlay);
        } else if (!freeform) {
            status = getString(R.string.status_need_freeform);
        } else {
            status = getString(R.string.status_allowed_count, count);
            if (!notif) status = status + "\n" + getString(R.string.status_need_notif);
        }
        statusText.setText(status);

        if (!overlay) {
            showStatusButton(R.string.grant_overlay, new View.OnClickListener() {
                @Override
                public void onClick(View v) { requestOverlay(); }
            });
        } else if (!freeform && rootOk) {
            showStatusButton(R.string.enable_freeform, new View.OnClickListener() {
                @Override
                public void onClick(View v) { confirmRoot(); }
            });
        } else if (freeform && count > 0) {
            showStatusButton(R.string.test_window, new View.OnClickListener() {
                @Override
                public void onClick(View v) { openApp(testTarget(), true); }
            });
        } else {
            btnStatus.setVisibility(View.GONE);
        }
        btnNotif.setVisibility(notif ? View.GONE : View.VISIBLE);
        refreshDiag();
    }

    private void refreshDiag() {
        if (diag == null) return;
        boolean freeform = FloatLauncher.freeformSupported(this);
        diag.setText("أندرويد " + android.os.Build.VERSION.RELEASE
                + " (API " + android.os.Build.VERSION.SDK_INT + ")"
                + " • نوافذ حرة: " + (freeform ? "مدعومة" : "مش مدعومة")
                + " • إشعارات: " + (NotifStore.hasAccess(this) ? "مفعّل" : "مقفول")
                + " • روت: " + (rootOk ? "متاح" : "غير متاح"));
    }

    private void showStatusButton(int textRes, View.OnClickListener l) {
        btnStatus.setVisibility(View.VISIBLE);
        btnStatus.setText(textRes);
        btnStatus.setOnClickListener(l);
    }

    private void requestOverlay() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Throwable t2) {
                toast(R.string.status_need_overlay);
            }
        }
    }

    private void openNotifAccess() {
        try {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Throwable t2) {
                toast(R.string.status_need_notif);
            }
        }
    }

    private void confirmRoot() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.root_confirm_title)
                .setMessage(R.string.root_confirm_body)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.root_confirm_ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) { runRootEnable(); }
                })
                .show();
    }

    private void runRootEnable() {
        toast(R.string.root_running);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = FloatLauncher.enableFreeformByRoot();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        toast(ok ? R.string.root_done : R.string.root_failed);
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void onResizableToggled(final boolean checked) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = FloatLauncher.setForceResizableByRoot(checked);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        if (!ok) {
                            binding = true;
                            switchResizable.setChecked(!checked);
                            binding = false;
                            toast(R.string.root_failed);
                        } else {
                            toast(checked ? R.string.resizable_on : R.string.resizable_off);
                        }
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void onBubbleToggled(boolean checked) {
        if (checked) {
            if (!Settings.canDrawOverlays(this)) {
                binding = true;
                bubbleSwitch.setChecked(false);
                binding = false;
                pendingBubble = true;
                requestOverlay();
                return;
            }
            prefs.setBubble(true);
            startService(new Intent(this, OverlayService.class));
            toast(R.string.toast_bubble_on);
        } else {
            prefs.setBubble(false);
            stopService(new Intent(this, OverlayService.class));
            toast(R.string.toast_bubble_off);
        }
    }

    private void setScale(float scale) {
        prefs.setScale(scale);
        refreshChips();
    }

    private void refreshChips() {
        float s = prefs.scale();
        styleChip(chipSmall, Math.abs(s - 0.62f) < 0.01f);
        styleChip(chipMedium, Math.abs(s - 0.78f) < 0.01f);
        styleChip(chipLarge, Math.abs(s - 0.92f) < 0.01f);
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_pill_accent : R.drawable.bg_pill);
        chip.setTextColor(getResources().getColor(active ? R.color.bg : R.color.text_secondary));
    }

    /** Floating only for apps on the allowed list, and only when asked for it; everything else opens normally. */
    private void openApp(AppInfo app, boolean wantFloating) {
        boolean floating = wantFloating && store.isAllowed(app.pkg) && FloatLauncher.freeformSupported(this);
        if (floating && !FloatLauncher.isResizable(this, app.pkg) && !FloatLauncher.forceResizableOn(this)) {
            toast(R.string.resizable_needed);
        }
        int result = FloatLauncher.open(this, app.pkg,
                floating ? FloatLauncher.MODE_FLOATING : FloatLauncher.MODE_FULL, prefs.scale());
        if (result != FloatLauncher.RESULT_OK) toast(R.string.toast_failed);
        else usage.recordOpen(app.pkg);
    }

    private void openFull(AppInfo app) {
        int result = FloatLauncher.open(this, app.pkg, FloatLauncher.MODE_FULL, prefs.scale());
        if (result != FloatLauncher.RESULT_OK) toast(R.string.toast_failed);
        else usage.recordOpen(app.pkg);
    }

    private void showOptions(final AppInfo app) {
        final boolean allowed = store.isAllowed(app.pkg);
        final boolean canReset = usage.hasManualOrder();
        final java.util.List<String> labels = new java.util.ArrayList<String>();
        final java.util.List<Integer> actions = new java.util.ArrayList<Integer>();
        if (allowed) {
            labels.add(getString(R.string.action_float));
            actions.add(Integer.valueOf(0));
            labels.add(getString(R.string.action_full));
            actions.add(Integer.valueOf(1));
            labels.add(getString(R.string.action_block));
            actions.add(Integer.valueOf(2));
        } else {
            labels.add(getString(R.string.action_full));
            actions.add(Integer.valueOf(1));
            labels.add(getString(R.string.action_allow));
            actions.add(Integer.valueOf(3));
        }
        if (canReset) {
            labels.add(getString(R.string.action_reset_order));
            actions.add(Integer.valueOf(4));
        }
        new AlertDialog.Builder(this)
                .setTitle(app.label)
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        int action = actions.get(which).intValue();
                        if (action == 0) {
                            openApp(app, true);
                        } else if (action == 1) {
                            openFull(app);
                        } else if (action == 2) {
                            store.block(app.pkg);
                            refreshList();
                            refreshStatus();
                        } else if (action == 3) {
                            store.allow(app.pkg);
                            refreshList();
                            refreshStatus();
                        } else if (action == 4) {
                            usage.clearManualOrder();
                            refreshList();
                            toast(R.string.toast_order_reset);
                        }
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private AppInfo testTarget() {
        Set<String> allowed = store.allowed();
        for (int i = 0; i < all.size(); i++) {
            if (allowed.contains(all.get(i).pkg)) return all.get(i);
        }
        if (all.size() > 0) return all.get(0);
        return new AppInfo("com.android.settings", "الإعدادات", null, true);
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }
}
