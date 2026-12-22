
package com.fuzail.nexus;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class NexusOverlayService extends Service {

    private WindowManager windowManager;
    private View floatingButton;
    private View panel;
    private WindowManager.LayoutParams buttonParams;
    private boolean panelOpen = false;

    @Override
    public void onCreate() {
        super.onCreate();

        windowManager = (WindowManager)
                getSystemService(WINDOW_SERVICE);

        createFloatingButton();
    }

    private WindowManager.LayoutParams createParams(
            int width, int height, int gravity) {

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        return new WindowManager.LayoutParams(
                width,
                height,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
    }

    private TextView makeText(String value, int size) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(Color.WHITE);
        text.setTextSize(size);
        text.setGravity(Gravity.CENTER);
        text.setPadding(18, 14, 18, 14);
        return text;
    }

    private void createFloatingButton() {
        floatingButton = makeText("N", 20);
        floatingButton.setBackgroundColor(Color.rgb(20, 110, 75));

        buttonParams = createParams(58, 58, Gravity.TOP | Gravity.END);
        buttonParams.x = 12;
        buttonParams.y = 220;

        floatingButton.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = buttonParams.x;
                    startY = buttonParams.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    return true;
                }

                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    buttonParams.x = startX - (int)
                            (event.getRawX() - touchX);
                    buttonParams.y = startY + (int)
                            (event.getRawY() - touchY);

                    windowManager.updateViewLayout(
                            floatingButton, buttonParams);
                    return true;
                }

                if (event.getAction() == MotionEvent.ACTION_UP) {
                    if (Math.abs(event.getRawX() - touchX) < 10 &&
                            Math.abs(event.getRawY() - touchY) < 10) {
                        togglePanel();
                    }
                    return true;
                }
                return true;
            }
        });

        windowManager.addView(floatingButton, buttonParams);
    }

    private void togglePanel() {
        if (panelOpen) {
            closePanel();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(16, 16, 16, 16);
        layout.setBackgroundColor(Color.rgb(18, 35, 30));

        layout.addView(makeText("NexusWard 2.0", 18));
        layout.addView(makeText("Gaming", 15));
        layout.addView(makeText("Tools", 15));
        layout.addView(makeText("Performance", 15));

        TextView close = makeText("CLOSE", 13);
        close.setOnClickListener(v -> closePanel());
        layout.addView(close);

        panel = layout;

        WindowManager.LayoutParams params =
                createParams(210, 260, Gravity.CENTER_VERTICAL | Gravity.END);

        params.x = 12;
        windowManager.addView(panel, params);
        panelOpen = true;
    }

    private void closePanel() {
        if (panel != null) {
            windowManager.removeView(panel);
            panel = null;
        }
        panelOpen = false;
    }

    @Override
    public void onDestroy() {
        closePanel();

        if (floatingButton != null) {
            windowManager.removeView(floatingButton);
            floatingButton = null;
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
