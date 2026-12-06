package com.hbuli.metrobar;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class StatusBarService extends Service {

    private WindowManager wm;
    private View panelView;
    private WindowManager.LayoutParams panelLp;
    private boolean panelShown = false;
    private boolean panelAttached = false;
    private int screenH = 2772;
    private StatusBarView view;
    static StatusBarService INSTANCE;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private int batteryPct = 0;
    private boolean charging = false;
    private final BroadcastReceiver batteryRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (lvl >= 0 && scale > 0) batteryPct = (int) (lvl * 100f / scale);
            int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING
                    || st == BatteryManager.BATTERY_STATUS_FULL;
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForeground(1, buildNotification());
        registerReceiver(batteryRx, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        try {
            IntentFilter cf = new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED);
            registerReceiver(cfgRx, cf);
        } catch (Throwable ignored) {}
        applyOrientation();
        try {
            IntentFilter ff = new IntentFilter("com.hbuli.metrobar.FULLSCREEN");
            registerReceiver(fsRx, ff);
        } catch (Throwable ignored) {}
        try { startForegroundService(new Intent(this, LockService.class)); } catch (Throwable ignored) {}

        INSTANCE = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        view = new StatusBarView(this);


        int height = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int hpx = height > 0 ? getResources().getDimensionPixelSize(height) : 170;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                hpx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        try { lp.setFitInsetsTypes(0); } catch (Throwable ignored) {}
        try { lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; } catch (Throwable ignored) {}
        lp.x = 0;
        lp.y = 0;
        try {
            wm.addView(view, lp);
        } catch (Throwable t) {
            stopSelf();
            return;
        }
        // 下拉通知中心面板
        panelView = new PanelView(this);
        screenH = getResources().getDisplayMetrics().heightPixels;
        panelLp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.START;
        try { panelLp.setFitInsetsTypes(0); } catch (Throwable ignored) {}
        try { panelLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; } catch (Throwable ignored) {}
        panelLp.y = -screenH - 200;
        try { wm.addView(panelView, panelLp); panelAttached = true; } catch (Throwable ignored) {}
        ((StatusBarView) view).setOnPullDown(new Runnable() {
            public void run() { showPanel(); }
        });
        ((PanelView) panelView).setOnClose(new Runnable() {
            public void run() { hidePanel(); }
        });

        handler.post(tick);
    }

    private android.animation.ValueAnimator panelAnim;

    private void animatePanel(final int from, final int to, final boolean shown) {
        if (panelAnim != null) panelAnim.cancel();
        panelAnim = android.animation.ValueAnimator.ofInt(from, to);
        panelAnim.setDuration(260);
        panelAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        panelAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                panelLp.y = (Integer) a.getAnimatedValue();
                try { wm.updateViewLayout(panelView, panelLp); } catch (Throwable ignored) {}
            }
        });
        panelAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            public void onAnimationEnd(android.animation.Animator a) {
                panelShown = shown;
            }
        });
        panelAnim.start();
    }

    private void showPanel() {
        if (panelShown) return;
        ((StatusBarView) view).collapseIcons();
        try { view.setVisibility(View.GONE); } catch (Throwable ignored) {}
        try { panelView.setVisibility(View.VISIBLE); } catch (Throwable ignored) {}
        ((PanelView) panelView).refresh();
        if (!panelAttached) {
            panelLp.y = -screenH - 200;
            try { wm.addView(panelView, panelLp); panelAttached = true; } catch (Throwable ignored) {}
            try { panelView.setTranslationY(0f); } catch (Throwable ignored) {}
        }
        animatePanel(-screenH - 200, 0, true);
    }

    private void hidePanel() {
        if (!panelShown) return;
        panelShown = false;
        if (panelAnim != null) { panelAnim.cancel(); panelAnim = null; }
        // 手势已经滑出去了，直接移除窗口；不再跑任何动画，避免"滑出后又被拉回原位再消失"的闪烁
        try { panelView.setAlpha(0f); } catch (Throwable ignored) {}
        try { wm.removeView(panelView); } catch (Throwable ignored) {}
        panelAttached = false;
        try { panelView.setTranslationY(0f); } catch (Throwable ignored) {}
        try { panelView.setAlpha(1f); } catch (Throwable ignored) {}
        try { view.setVisibility(View.VISIBLE); } catch (Throwable ignored) {}
    }

    private WindowManager.LayoutParams panelLpOffscreen() {
        panelLp.y = -screenH - 200;
        return panelLp;
    }

    public static void refresh() {
        if (INSTANCE != null && INSTANCE.view != null) {
            try { INSTANCE.view.invalidate(); } catch (Throwable ignored) {}
        }
    }

    private boolean appFullscreen = false;

    private final BroadcastReceiver fsRx = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            appFullscreen = i.getBooleanExtra("fs", false);
            android.util.Log.d("MetroBar", "fsRx fs=" + appFullscreen);
            applyOrientation();
        }
    };

    private final BroadcastReceiver cfgRx = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
            applyOrientation();
        try {
            IntentFilter ff = new IntentFilter("com.hbuli.metrobar.FULLSCREEN");
            registerReceiver(fsRx, ff);
        } catch (Throwable ignored) {}
        }
    };

    /** 横屏（多数是视频/游戏全屏）时隐藏状态栏，竖屏恢复 */
    void applyFs(boolean fs) {
        appFullscreen = fs;
        applyOrientation();
    }

    private void applyOrientation() {
        if (view == null) return;
        try {
            boolean hideFs = getSharedPreferences("metrobar", 0).getBoolean("hide_fullscreen", true);
            boolean hide = hideFs && appFullscreen;
            if (hide) {
                // 进全屏必须把通知中心一起收掉，否则横屏后窗口尺寸不匹配会残留半截
                if (panelAttached) {
                    try { panelView.setAlpha(0f); } catch (Throwable ignored) {}
                    try { wm.removeView(panelView); } catch (Throwable ignored) {}
                    panelAttached = false;
                    panelShown = false;
                    try { panelView.setTranslationY(0f); } catch (Throwable ignored) {}
                    try { panelView.setAlpha(1f); } catch (Throwable ignored) {}
                }
                view.setVisibility(View.GONE);
            } else {
                view.setVisibility(panelShown ? View.GONE : View.VISIBLE);
            }
        } catch (Throwable ignored) {}
    }

    private void update() {
        boolean air = false;
        try {
            air = Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
        } catch (Throwable ignored) {}

        boolean wifi = false;
        int wlvl = 0;
        try {
            WifiManager wmgr = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wmgr != null && wmgr.isWifiEnabled()) {
                int rssi = wmgr.getConnectionInfo() != null ? wmgr.getConnectionInfo().getRssi() : -127;
                wifi = rssi > -100 && rssi != 0;
                wlvl = rssi > -55 ? 3 : rssi > -70 ? 2 : rssi > -85 ? 1 : 0;
            }
        } catch (Throwable ignored) {}

        boolean bt = false;
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            bt = a != null && a.isEnabled();
        } catch (Throwable ignored) {}

        int sig = 0;
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            SignalStrength ss = tm != null ? tm.getSignalStrength() : null;
            if (ss != null) sig = Math.max(0, Math.min(4, ss.getLevel()));
        } catch (Throwable ignored) {}
        if (air) sig = 0;

        int pct = batteryPct;
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            if (bm != null) {
                int v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (v >= 0) pct = v;
                charging = bm.isCharging();
            }
        } catch (Throwable ignored) {}

        view.setData(fmt.format(new Date()), pct, charging, wifi, wlvl, bt, air, sig);
    }

    private Notification buildNotification() {
        String ch = "metrobar";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(ch, "MetroBar", NotificationManager.IMPORTANCE_MIN);
            c.setShowBadge(false);
            nm.createNotificationChannel(c);
        }
        return new Notification.Builder(this, ch)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("MetroBar")
                .setContentText("状态栏运行中")
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        try { unregisterReceiver(batteryRx); } catch (Throwable ignored) {}
        if (wm != null && view != null) {
            try { wm.removeView(view); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
