
package com.fuzail.nexus;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.graphics.drawable.GradientDrawable;

public class NexusOverlayService extends Service {

    private static final String CHANNEL_ID = "nexus_edge_panel";
    private static final int NOTIFICATION_ID = 1001;

    private WindowManager windowManager;
    private View floatingButton;
    private View panel;

    @Override
    public void onCreate() {
        super.onCreate();

        createNotificationChannel();
        startForeground(NOTIFICATION_ID, createNotification());

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        if (Build.VERSION.SDK_INT >= 23 &&
                !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }

        showFloatingButton();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "NexusWard Edge Panel",
                    NotificationManager.IMPORTANCE_LOW
            );

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            manager.createNotificationChannel(channel);
        }
    }

    private Notification createNotification() {
        Notification.Builder builder;

        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        return builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("NexusWard Edge Panel")
                .setContentText("Floating controls are active")
                .setOngoing(true)
                .build();
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(2, Color.parseColor("#39FF88"));
        return drawable;
    }

    private void showFloatingButton() {
        TextView button = new TextView(this);
        button.setText("N");
        button.setTextColor(Color.WHITE);
        button.setTextSize(20);
        button.setGravity(Gravity.CENTER);
        button.setBackground(background(Color.rgb(15, 25, 22), 100));

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                dp(55), dp(55),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        params.x = dp(12);

        button.setOnClickListener(v -> togglePanel());

        floatingButton = button;
        windowManager.addView(floatingButton, params);
    }

    private void togglePanel() {
        if (panel != null) {
            windowManager.removeView(panel);
            panel = null;
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(18), dp(18), dp(18), dp(18));
        layout.setBackground(background(Color.rgb(12, 20, 17), dp(20)));

        addItem(layout, "NEXUSWARD EDGE PANEL", 19);
        addItem(layout, "Gaming", 16);
        addItem(layout, "Tools", 16);
        addItem(layout, "Performance", 16);

        TextView close = new TextView(this);
        close.setText("CLOSE");
        close.setTextColor(Color.parseColor("#39FF88"));
        close.setPadding(0, dp(15), 0, dp(5));
        close.setOnClickListener(v -> togglePanel());
        layout.addView(close);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                dp(210), WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        params.x = dp(12);

        panel = layout;
        windowManager.addView(panel, params);
    }

    private void addItem(LinearLayout layout, String value, int size) {
        TextView item = new TextView(this);
        item.setText(value);
        item.setTextColor(Color.WHITE);
        item.setTextSize(size);
        item.setPadding(0, dp(10), 0, dp(10));
        layout.addView(item);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        if (windowManager != null) {
            if (panel != null) {
                windowManager.removeView(panel);
                panel = null;
            }

            if (floatingButton != null) {
                windowManager.removeView(floatingButton);
                floatingButton = null;
            }
        }

        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
