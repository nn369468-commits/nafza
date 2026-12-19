package com.nafza.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class OverlayService extends Service {

    private static final String CHANNEL = "nafza_bubble";
    private static final String ACTION_HIDE = "com.nafza.app.HIDE";
    private static final int NOTIF_ID = 71;

    private WindowManager wm;
    private Prefs prefs;
    private NotifStore store;
    private UsageStore usage;
    private View bubble;
    private WindowManager.LayoutParams bubbleParams;
    private View panel;
    private boolean panelShown = false;
    private final List<AppInfo> apps = new ArrayList<AppInfo>();
    private AppAdapter panelAdapter;
    private final Handler handler = new Handler();

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        store = new NotifStore(this);
        usage = new UsageStore(this);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        try {
            startForeground(NOTIF_ID, buildNotification());
        } catch (Throwable t) {
            stopSelf();
            return;
        }
        try {
            showBubble();
        } catch (Throwable t) {
            stopSelf();
            return;
        }
        loadApps();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_HIDE.equals(intent.getAction())) {
            prefs.setBubble(false);
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        hidePanel();
        if (bubble != null) {
            try { wm.removeView(bubble); } catch (Throwable ignored) {}
            bubble = null;
        }
        super.onDestroy();
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Intent hide = new Intent(this, OverlayService.class).setAction(ACTION_HIDE);
        PendingIntent hidePi = PendingIntent.getService(this, 1, hide, PendingIntent.FLAG_UPDATE_CURRENT);
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPi = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(openPi)
                .setOngoing(true)
                .addAction(R.drawable.ic_notif, getString(R.string.notif_hide), hidePi);
        return b.build();
    }

    private void loadApps() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppInfo> loaded = AppRepository.load(OverlayService.this);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        apps.clear();
                        apps.addAll(loaded);
                        if (panelAdapter != null) panelAdapter.setItems(allowedApps());
                    }
                });
            }
        }).start();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void showBubble() {
        int size = dp(52);
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundResource(R.drawable.bg_bubble);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        int inner = dp(30);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(inner, inner);
        ilp.gravity = Gravity.CENTER;
        box.addView(icon, ilp);
        bubble = box;

        bubbleParams = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.LEFT;
        bubbleParams.x = getResources().getDisplayMetrics().widthPixels - size - dp(6);
        bubbleParams.y = Math.max(dp(80), getResources().getDisplayMetrics().heightPixels / 2);

        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX;
            float downY;
            int startX;
            int startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = bubbleParams.x;
                        startY = bubbleParams.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                        bubbleParams.x = startX + dx;
                        bubbleParams.y = startY + dy;
                        clampBubble();
                        updateBubble();
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            togglePanel();
                        } else {
                            snapBubble();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        try {
            wm.addView(bubble, bubbleParams);
        } catch (Throwable t) {
            stopSelf();
        }
    }

    private void clampBubble() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int size = bubbleParams.width;
        if (bubbleParams.x < 0) bubbleParams.x = 0;
        if (bubbleParams.x > sw - size) bubbleParams.x = sw - size;
        if (bubbleParams.y < 0) bubbleParams.y = 0;
        if (bubbleParams.y > sh - size) bubbleParams.y = sh - size;
    }

    private void updateBubble() {
        if (bubble == null) return;
        try { wm.updateViewLayout(bubble, bubbleParams); } catch (Throwable ignored) {}
    }

    private void snapBubble() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        int size = bubbleParams.width;
        if (bubbleParams.x + size / 2 < sw / 2) {
            bubbleParams.x = dp(4);
        } else {
            bubbleParams.x = sw - size - dp(4);
        }
        updateBubble();
    }

    private void togglePanel() {
        if (panelShown) hidePanel(); else showPanel();
    }

    private void showPanel() {
        if (panelShown) return;
        panel = LayoutInflater.from(this).inflate(R.layout.overlay_panel, null);
        GridView grid = (GridView) panel.findViewById(R.id.panel_grid);
        final EditText search = (EditText) panel.findViewById(R.id.panel_search);
        final TextView empty = (TextView) panel.findViewById(R.id.panel_empty);

        panelAdapter = new AppAdapter(this, new AppAdapter.Listener() {
            @Override
            public void onAppClick(final AppInfo app) {
                closeThen(new Runnable() {
                    @Override
                    public void run() {
                        launch(app, true);
                    }
                });
            }

            @Override
            public void onAppLongClick(final AppInfo app) {
                closeThen(new Runnable() {
                    @Override
                    public void run() {
                        launch(app, false);
                    }
                });
            }

            @Override
            public void onOrderChanged(List<AppInfo> ordered) {
                usage.setManualOrder(UsageStore.packagesOf(ordered));
                Toast.makeText(OverlayService.this, R.string.toast_order_saved, Toast.LENGTH_SHORT).show();
            }
        });
        panelAdapter.setFavorites(store.allowed());
        panelAdapter.setDragEnabled(true);
        panelAdapter.setItems(allowedApps());
        grid.setAdapter(panelAdapter);
        new DragHelper(grid, panelAdapter, new DragHelper.Callback() {
            @Override
            public void onHoldReleased(final AppInfo app) {
                closeThen(new Runnable() {
                    @Override
                    public void run() {
                        launch(app, false);
                    }
                });
            }
        });
        if (apps.isEmpty()) {
            empty.setText(R.string.loading);
            empty.setVisibility(View.VISIBLE);
        } else if (allowedApps().isEmpty()) {
            empty.setText(R.string.panel_empty_allowed);
            empty.setVisibility(View.VISIBLE);
        }

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String q = s.toString().trim().toLowerCase(new Locale("ar", "EG"));
                List<AppInfo> shown = new ArrayList<AppInfo>();
                List<AppInfo> pool = allowedApps();
                for (int i = 0; i < pool.size(); i++) {
                    AppInfo item = pool.get(i);
                    if (q.length() == 0 || item.label.toLowerCase(new Locale("ar", "EG")).contains(q)
                            || item.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                        shown.add(item);
                    }
                }
                panelAdapter.setDragEnabled(q.length() == 0 && shown.size() > 1);
                panelAdapter.setItems(shown);
                empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        panel.findViewById(R.id.panel_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handler.post(new Runnable() {
                    @Override
                    public void run() { hidePanel(); }
                });
            }
        });

        panel.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                    hidePanel();
                    return true;
                }
                return false;
            }
        });
        panel.setFocusableInTouchMode(true);
        panel.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent event) {
                if (code == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                    hidePanel();
                    return true;
                }
                return false;
            }
        });

        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                Math.min(sw - dp(24), dp(430)),
                (int) (sh * 0.60f),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_DIM_BEHIND,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.CENTER;
        p.dimAmount = 0.45f;
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        try {
            wm.addView(panel, p);
            panelShown = true;
        } catch (Throwable t) {
            panel = null;
            panelShown = false;
        }
    }

    private void hidePanel() {
        if (panel == null) return;
        try { wm.removeView(panel); } catch (Throwable ignored) {}
        panel = null;
        panelShown = false;
        panelAdapter = null;
    }

    /** Removes the panel after the touch event finishes, then runs the follow-up. */
    private void closeThen(final Runnable after) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                hidePanel();
                handler.postDelayed(after, 200);
            }
        });
    }

    private List<AppInfo> allowedApps() {
        List<AppInfo> out = new ArrayList<AppInfo>();
        Set<String> allowed = store.allowed();
        for (int i = 0; i < apps.size(); i++) {
            if (allowed.contains(apps.get(i).pkg)) out.add(apps.get(i));
        }
        AppOrder.sort(out, usage, true);
        return out;
    }

    private void launch(AppInfo app, boolean floating) {
        if (floating && FloatLauncher.freeformSupported(this)
                && !FloatLauncher.isResizable(this, app.pkg) && !FloatLauncher.forceResizableOn(this)) {
            Toast.makeText(this, R.string.resizable_needed, Toast.LENGTH_LONG).show();
        }
        if (floating && !FloatLauncher.freeformSupported(this)) {
            Toast.makeText(this, R.string.toast_no_window, Toast.LENGTH_SHORT).show();
        }
        int result = FloatLauncher.open(this, app.pkg,
                floating ? FloatLauncher.MODE_FLOATING : FloatLauncher.MODE_FULL, prefs.scale());
        if (result != FloatLauncher.RESULT_OK) {
            Toast.makeText(this, R.string.toast_failed, Toast.LENGTH_SHORT).show();
        } else {
            usage.recordOpen(app.pkg);
        }
    }
}
