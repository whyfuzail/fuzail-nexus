
package com.fuzail.nexus;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;
import android.app.ActivityManager;
import android.content.pm.ServiceInfo;

public class NexusOverlayService extends Service {

    private WindowManager wm;
    private View handle;
    private View panel;
    private WindowManager.LayoutParams handleParams;
    private WindowManager.LayoutParams panelParams;
    private boolean panelOpen = false;
    private int screenWidth;
    private int screenHeight;
    private String selectedMode = "Balanced";

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    @Override
    public void onCreate() {
        super.onCreate();

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        screenWidth = getResources().getDisplayMetrics().widthPixels;
        screenHeight = getResources().getDisplayMetrics().heightPixels;

        createNotification();
        createHandle();
    }

    private void createNotification() {
        String channel = "nexusward_overlay";

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel nc = new NotificationChannel(
                    channel,
                    "NexusWard Edge Panel",
                    NotificationManager.IMPORTANCE_LOW
            );

            getSystemService(NotificationManager.class)
                    .createNotificationChannel(nc);
        }

        Notification notification = new Notification.Builder(this, channel)
                .setContentTitle("NexusWard is active")
                .setContentText("Edge Panel is running")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build();

        startForeground(101, notification);
    }

    private GradientDrawable glassBackground(int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.argb(65, 255, 255, 255));
        return bg;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private void createHandle() {
        TextView button = text("N", 17, Color.WHITE);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setBackground(glassBackground(
                Color.argb(225, 20, 210, 135)
        ));

        handle = button;

        handleParams = new WindowManager.LayoutParams(
                dp(43),
                dp(76),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        handleParams.gravity = Gravity.TOP | Gravity.LEFT;
        handleParams.x = screenWidth - dp(43);
        handleParams.y = screenHeight / 2;

        handle.setOnTouchListener(new View.OnTouchListener() {
            float startX, startY;
            int initialX, initialY;
            boolean moved;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        initialX = handleParams.x;
                        initialY = handleParams.y;
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - startX);
                        int dy = (int) (event.getRawY() - startY);

                        if (Math.abs(dx) > dp(5) || Math.abs(dy) > dp(5)) {
                            moved = true;
                        }

                        handleParams.x = Math.max(0, Math.min(
                                screenWidth - dp(43), initialX + dx
                        ));

                        handleParams.y = Math.max(0, Math.min(
                                screenHeight - dp(76), initialY + dy
                        ));

                        wm.updateViewLayout(handle, handleParams);

                        if (panelOpen) {
                            updatePanelPosition();
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            togglePanel();
                        }
                        return true;
                }
                return true;
            }
        });

        wm.addView(handle, handleParams);
    }

    private void updatePanelPosition() {
        if (panel == null || panelParams == null) return;

        panelParams.x = Math.max(
                0,
                Math.min(screenWidth - dp(280),
                        handleParams.x - dp(237))
        );

        panelParams.y = Math.max(
                0,
                Math.min(screenHeight - dp(300),
                        handleParams.y - dp(100))
        );

        wm.updateViewLayout(panel, panelParams);
    }

    private void togglePanel() {
        if (panelOpen) {
            closePanel();
        } else {
            openPanel();
        }
    }

    private void openPanel() {
        if (panelOpen) return;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(17), dp(17), dp(17), dp(17));
        root.setBackground(glassBackground(
                Color.argb(238, 20, 25, 32)
        ));

        TextView title = text("NEXUSWARD", 19, Color.WHITE);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = text(
                "GAMING CONTROL CENTER", 10,
                Color.rgb(30, 220, 145)
        );
        root.addView(subtitle);

        addSpace(root, 12);

        TextView ram = text("RAM: " + getRamInfo(), 13, Color.WHITE);
        root.addView(ram);

        TextView battery = text("Battery: " + getBatteryInfo(), 13, Color.WHITE);
        root.addView(battery);

        addSpace(root, 15);

        TextView modeTitle = text("PERFORMANCE MODE", 11,
                Color.LTGRAY);
        root.addView(modeTitle);

        addModeButton(root, "Performance");
        addModeButton(root, "Balanced");
        addModeButton(root, "Battery Saver");

        addSpace(root, 12);

        TextView note = text(
                "Modes change NexusWard's app profile only.",
                10, Color.LTGRAY
        );
        root.addView(note);

        addSpace(root, 10);

        TextView close = text("CLOSE PANEL", 12, Color.WHITE);
        close.setGravity(Gravity.CENTER);
        close.setBackground(glassBackground(
                Color.argb(90, 255, 255, 255)
        ));
        root.addView(close, new LinearLayout.LayoutParams(
                -1, dp(42)
        ));

        close.setOnClickListener(v -> closePanel());

        panel = root;

        panelParams = new WindowManager.LayoutParams(
                dp(280),
                -2,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        panelParams.gravity = Gravity.TOP | Gravity.LEFT;
        panelParams.x = Math.max(0, handleParams.x - dp(237));
        panelParams.y = Math.max(0, handleParams.y - dp(100));

        wm.addView(panel, panelParams);
        panelOpen = true;

        panel.setTranslationX(dp(30));
        panel.setAlpha(0f);
        panel.animate()
                .translationX(0)
                .alpha(1f)
                .setDuration(220)
                .start();
    }

    private void addModeButton(LinearLayout root, String mode) {
        TextView b = text(mode, 13, Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setBackground(glassBackground(
                mode.equals(selectedMode)
                        ? Color.argb(180, 20, 190, 120)
                        : Color.argb(75, 255, 255, 255)
        ));

        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(-1, dp(39));
        lp.topMargin = dp(7);
        root.addView(b, lp);

        b.setOnClickListener(v -> {
            selectedMode = mode;
            closePanel();
            openPanel();
        });
    }

    private void addSpace(LinearLayout root, int height) {
        View space = new View(this);
        root.addView(space, new LinearLayout.LayoutParams(
                1, dp(height)
        ));
    }

    private String getRamInfo() {
        ActivityManager.MemoryInfo info =
                new ActivityManager.MemoryInfo();

        ActivityManager am =
                (ActivityManager) getSystemService(ACTIVITY_SERVICE);

        am.getMemoryInfo(info);

        long used = info.totalMem - info.availMem;
        return String.format("%.1f / %.1f GB",
                used / 1073741824.0,
                info.totalMem / 1073741824.0);
    }

    private String getBatteryInfo() {
        Intent battery = registerReceiver(
                null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        );

        if (battery == null) return "Unavailable";

        int level = battery.getIntExtra("level", -1);
        return level >= 0 ? level + "%" : "Unavailable";
    }

    private void closePanel() {
        if (panel != null) {
            try {
                wm.removeView(panel);
            } catch (Exception ignored) {
            }
            panel = null;
        }

        panelOpen = false;
    }

    @Override
    public void onDestroy() {
        closePanel();

        if (handle != null) {
            try {
                wm.removeView(handle);
            } catch (Exception ignored) {
            }
            handle = null;
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
