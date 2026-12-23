// NexusWard side panel. Designed and developed by Fuzail.
package com.fuzail.nexus;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PanelService extends Service {
    static volatile boolean running;

    private static final long IDLE_MS = 2 * 60 * 1000;
    private static final int TEXT = 0xFFEEF1F6;

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private SharedPreferences sp;
    private Context ui;
    private FrameLayout handle;
    private FrameLayout overlay;
    private LinearLayout sheet;
    private LinearLayout body;
    private TextView stats;
    private WindowManager.LayoutParams hp;
    private boolean moving;
    private boolean panelLeft;
    private int sheetWidth;
    private int startX;
    private int startY;
    private float downX;
    private float downY;

    private final Runnable startMove = () -> {
        if (handle == null) return;
        moving = true;
        handle.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        handle.setScaleY(1.15f);
    };

    private final Runnable idle = () -> dock();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateStats();
            main.postDelayed(this, 1000);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("panel", "Side panel", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, PanelService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "panel")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("NexusWard side panel is on")
                .setContentText("Tap to open NexusWard")
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, "Turn off", stop).build())
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }
        running = true;
        wm = getSystemService(WindowManager.class);
        sp = getSharedPreferences("nx", MODE_PRIVATE);
        ui = new ContextThemeWrapper(this, android.R.style.Theme_Material);
        addHandle();
        touched();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        main.removeCallbacksAndMessages(null);
        closePanel(false);
        if (handle != null) {
            try {
                if (wm != null) wm.removeView(handle);
            } catch (IllegalArgumentException ignored) {
                // Handle was already removed.
            }
            handle = null;
        }
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        closePanel(false);
        if (handle != null) {
            place();
            wm.updateViewLayout(handle, hp);
        }
    }

    /* ---------- helpers ---------- */
    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int screenW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return getResources().getDisplayMetrics().heightPixels;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private WindowManager.LayoutParams params(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /* ---------- the thin line ---------- */
    private void addHandle() {
        handle = new FrameLayout(this);
        View line = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF8DBCFF, 0xFF2D7DFF, 0xFFC8CFD9});
        g.setCornerRadius(dp(4));
        line.setBackground(g);
        handle.addView(line, new FrameLayout.LayoutParams(dp(5), dp(80), Gravity.CENTER));
        hp = params(dp(24), dp(96));
        place();
        handle.setOnTouchListener(this::onHandleTouch);
        if (Build.VERSION.SDK_INT >= 29) {
            // stops Android's back gesture from stealing the swipe
            handle.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                    v.setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, r - l, b - t))));
        }
        wm.addView(handle, hp);
    }

    private void place() {
        hp.x = Math.round(sp.getFloat("x", 1f) * (screenW() - hp.width));
        hp.y = Math.round(sp.getFloat("y", 0.35f) * (screenH() - hp.height));
    }

    private void savePosition() {
        sp.edit()
                .putFloat("x", hp.x / (float) Math.max(1, screenW() - hp.width))
                .putFloat("y", hp.y / (float) Math.max(1, screenH() - hp.height))
                .apply();
    }

    private boolean onLeft() {
        return hp.x + hp.width / 2 < screenW() / 2;
    }

    private void alignLine(int horizontal) {
        View line = handle.getChildAt(0);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) line.getLayoutParams();
        p.gravity = horizontal | Gravity.CENTER_VERTICAL;
        line.setLayoutParams(p);
    }

    /** Any use: full opacity, restart the 2 minute timer. */
    private void touched() {
        main.removeCallbacks(idle);
        main.postDelayed(idle, IDLE_MS);
        if (handle != null) {
            handle.setAlpha(1f);
            alignLine(Gravity.CENTER_HORIZONTAL);
        }
    }

    /** After 2 minutes unused: stick to the nearest side at 50% opacity. */
    private void dock() {
        closePanel(true);
        if (handle == null) return;
        boolean left = onLeft();
        hp.x = left ? 0 : screenW() - hp.width;
        alignLine(left ? Gravity.LEFT : Gravity.RIGHT);
        handle.setAlpha(0.5f);
        wm.updateViewLayout(handle, hp);
        savePosition();
    }

    private boolean onHandleTouch(View v, MotionEvent e) {
        float dx = e.getRawX() - downX;
        float dy = e.getRawY() - downY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touched();
                downX = e.getRawX();
                downY = e.getRawY();
                startX = hp.x;
                startY = hp.y;
                moving = false;
                main.postDelayed(startMove, 350);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (moving) {
                    hp.x = clamp(startX + (int) dx, 0, screenW() - hp.width);
                    hp.y = clamp(startY + (int) dy, 0, screenH() - hp.height);
                    wm.updateViewLayout(handle, hp);
                } else if (Math.hypot(dx, dy) > dp(12)) {
                    main.removeCallbacks(startMove);
                    boolean inward = onLeft() ? dx > dp(18) : dx < -dp(18);
                    if (inward && Math.abs(dx) > Math.abs(dy)) openPanel();
                }
                return true;
            case MotionEvent.ACTION_UP:
                main.removeCallbacks(startMove);
                v.setScaleY(1f);
                if (moving) savePosition();
                else if (Math.hypot(dx, dy) <= dp(12)) openPanel();
                moving = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                main.removeCallbacks(startMove);
                v.setScaleY(1f);
                moving = false;
                return true;
            default:
                return false;
        }
    }

    /* ---------- the sliding panel ---------- */
    private void openPanel() {
        if (overlay != null || handle == null) return;
        touched();
        panelLeft = onLeft();
        overlay = new FrameLayout(this) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent e) {
                touched();
                return super.dispatchTouchEvent(e);
            }
        };
        overlay.setBackgroundColor(0x55000000);
        overlay.setOnClickListener(v -> closePanel(true));

        sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xE6222833, 0xD90B0D11});
        glass.setCornerRadius(dp(30));
        glass.setStroke(dp(1), 0x40FFFFFF);
        sheet.setBackground(glass);
        sheet.setClickable(true);
        sheet.setPadding(dp(14), dp(14), dp(14), dp(14));

        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        sheet.addView(scroll);

        sheetWidth = Math.min(dp(290), Math.round(screenW() * 0.8f));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(sheetWidth,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                (panelLeft ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
        sl.setMargins(dp(10), dp(24), dp(10), dp(24));
        overlay.addView(sheet, sl);
        showHome();

        WindowManager.LayoutParams p = params(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
        if (Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled()) {
            p.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            p.setBlurBehindRadius(dp(24));
        }
        wm.addView(overlay, p);
        handle.setVisibility(View.INVISIBLE);
        sheet.setTranslationX((panelLeft ? -1 : 1) * (sheetWidth + dp(20)));
        sheet.animate().translationX(0).setDuration(340).setInterpolator(new OvershootInterpolator(0.7f)).start();
        main.post(tick);
    }

    private void closePanel(boolean animate) {
        main.removeCallbacks(tick);
        final FrameLayout old = overlay;
        if (old == null) return;
        overlay = null;
        stats = null;
        Runnable remove = () -> {
            try {
                wm.removeView(old);
            } catch (IllegalArgumentException ignored) {
                // already removed
            }
            if (handle != null) handle.setVisibility(View.VISIBLE);
        };
        if (animate) {
            sheet.animate().translationX((panelLeft ? -1 : 1) * (sheetWidth + dp(20)))
                    .setDuration(220).withEndAction(remove).start();
        } else {
            remove.run();
        }
    }

    private TextView label(String text, int size) {
        TextView t = new TextView(ui);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(TEXT);
        return t;
    }

    private Button button(String text, View.OnClickListener click) {
        Button b = new Button(ui);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setBackground(shape(0x382D7DFF, 16));
        b.setOnClickListener(click);
        return b;
    }

    private void add(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(10);
        body.addView(v, p);
    }

    private TextView tile(String name, Drawable icon) {
        TextView t = label(name, 11);
        t.setGravity(Gravity.CENTER);
        if (icon == null) {
            t.setText("+\n" + name);
        } else {
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            icon.setBounds(0, 0, dp(40), dp(40));
            t.setCompoundDrawables(null, icon, null, null);
            t.setCompoundDrawablePadding(dp(5));
        }
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        t.setBackground(shape(0x1AFFFFFF, 18));
        return t;
    }

    private GridLayout.LayoutParams cell() {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = (sheetWidth - dp(28)) / 3 - dp(6);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    private void showHome() {
        body.removeAllViews();
        TextView title = label("NexusWard", 19);
        title.setLetterSpacing(0.05f);
        add(title);

        stats = label("", 13);
        stats.setLineSpacing(dp(4), 1f);
        stats.setBackground(shape(0x1AFFFFFF, 18));
        stats.setPadding(dp(14), dp(12), dp(14), dp(12));
        add(stats);
        updateStats();

        add(label("Brightness", 13));
        if (Settings.System.canWrite(this)) {
            add(brightnessBar());
        } else {
            add(button("Allow brightness control",
                    v -> openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, true)));
        }

        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.isNotificationPolicyAccessGranted()) {
            boolean on = nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
            Button focus = button(on ? "Game focus: On" : "Game focus: Off", null);
            focus.setOnClickListener(v -> {
                boolean active = nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
                nm.setInterruptionFilter(active ? NotificationManager.INTERRUPTION_FILTER_ALL
                        : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                focus.setText(active ? "Game focus: Off" : "Game focus: On");
            });
            add(focus);
        } else {
            add(button("Allow Game focus (Do Not Disturb)",
                    v -> openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, false)));
        }

        add(label("My apps (hold to remove)", 13));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        PackageManager pm = getPackageManager();
        for (String pkg : apps()) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                TextView t = tile(pm.getApplicationLabel(info).toString(), pm.getApplicationIcon(info));
                t.setOnClickListener(v -> launch(pkg));
                t.setOnLongClickListener(v -> {
                    List<String> list = apps();
                    list.remove(pkg);
                    storeApps(list);
                    showHome();
                    return true;
                });
                grid.addView(t, cell());
            } catch (PackageManager.NameNotFoundException ignored) {
                // app was uninstalled
            }
        }
        TextView plus = tile("Add app", null);
        plus.setOnClickListener(v -> showPicker());
        grid.addView(plus, cell());
        add(grid);

        add(button("Open NexusWard", v -> launch(getPackageName())));
        add(button("Turn off side panel", v -> stopSelf()));
        add(label("Designed and developed by Fuzail", 11));
    }

    private void showPicker() {
        stats = null;
        body.removeAllViews();
        add(button("Back", v -> showHome()));
        PackageManager pm = getPackageManager();
        List<ResolveInfo> all = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(all, new ResolveInfo.DisplayNameComparator(pm));
        List<String> mine = apps();
        for (ResolveInfo r : all) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || mine.contains(pkg)) continue;
            TextView row = label(r.loadLabel(pm).toString(), 14);
            Drawable icon = r.loadIcon(pm);
            icon.setBounds(0, 0, dp(34), dp(34));
            row.setCompoundDrawables(icon, null, null, null);
            row.setCompoundDrawablePadding(dp(12));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(9), dp(6), dp(9));
            row.setOnClickListener(v -> {
                List<String> list = apps();
                if (!list.contains(pkg)) list.add(pkg);
                storeApps(list);
                showHome();
            });
            add(row);
        }
    }

    private SeekBar brightnessBar() {
        Resources system = Resources.getSystem();
        int id = system.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android");
        int max = id != 0 ? system.getInteger(id) : 255;
        SeekBar bar = new SeekBar(ui);
        bar.setMax(max);
        bar.setProgress(Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, max / 2));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seek, int value, boolean fromUser) {
                if (!fromUser) return;
                ContentResolver cr = getContentResolver();
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, Math.max(max / 100 + 1, value));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seek) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seek) {
            }
        });
        return bar;
    }

    private void updateStats() {
        if (stats == null) return;
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        String level = "n/a";
        String temp = "n/a";
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int scale = Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            level = (b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale) + "%";
            temp = String.format(Locale.US, "%.1f \u00B0C",
                    b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f);
        }
        float hz = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRefreshRate();
        stats.setText(String.format(Locale.US,
                "RAM  %.1f / %.1f GB\nBattery  %s\nBattery temp  %s\nScreen  %d Hz",
                (m.totalMem - m.availMem) / 1073741824.0, m.totalMem / 1073741824.0,
                level, temp, Math.round(hz)));
    }

    /* ---------- apps ---------- */
    private List<String> apps() {
        List<String> list = new ArrayList<>();
        for (String s : sp.getString("apps", "").split(",")) {
            if (!s.isEmpty()) list.add(s);
        }
        return list;
    }

    private void storeApps(List<String> list) {
        sp.edit().putString("apps", TextUtils.join(",", list)).apply();
    }

    private void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        closePanel(true);
        if (i == null) return;
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Could not open that app", Toast.LENGTH_SHORT).show();
        }
    }

    private void openSettings(String action, boolean withPackage) {
        Intent i = new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (withPackage) i.setData(Uri.parse("package:" + getPackageName()));
        closePanel(true);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Open this from Android Settings", Toast.LENGTH_SHORT).show();
        }
    }
}
