package com.hbuli.metrobar;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public class LockService extends Service {

    private WindowManager wm;
    private LockView view;
    private PowerManager.WakeLock wl;
    private boolean shown = false;
    private final Handler h = new Handler(Looper.getMainLooper());
    private static LockService INST;

    private final Runnable showLock = new Runnable() {
        public void run() {
            android.util.Log.d("MetroBar", "LockSvc showLock fired shown=" + shown);
            if (shown) return;
            if (!getSharedPreferences("metrobar", 0).getBoolean("lock_enabled", true)) return;
            show();
            try { if (wl != null && wl.isHeld()) wl.release(); } catch (Throwable ignored) {}
        }
    };

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            android.util.Log.d("MetroBar", "LockSvc rx " + a);
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                h.removeCallbacks(showLock);
                // 灭屏后 CPU 会进 doze，Handler 延迟不可靠；先用 PARTIAL 锁撑住这 2 秒（不亮屏）
                try {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    if (wl == null) wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "metrobar:lockcpu");
                    wl.setReferenceCounted(false);
                    wl.acquire(6000);
                } catch (Throwable ignored) {}
                int d = getSharedPreferences("metrobar", 0).getInt("lock_delay", 2);
                h.postDelayed(showLock, Math.max(1, d) * 1000L);
                android.util.Log.d("MetroBar", "LockSvc armed delay=" + d + "s");
            } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                h.removeCallbacks(showLock);
            }
        }
    };

    public static boolean isShowing() { return INST != null && INST.shown; }
    public static void hideNow() { if (INST != null) INST.hide(); }

    private android.app.Notification buildNotification() {
        String ch = "metrobar_lock";
        android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            android.app.NotificationChannel c = new android.app.NotificationChannel(ch, "MetroBar Lock", android.app.NotificationManager.IMPORTANCE_MIN);
            nm.createNotificationChannel(c);
        }
        return new android.app.Notification.Builder(this, ch)
                .setContentTitle("MetroBar 锁屏服务")
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try { startForeground(3, buildNotification()); } catch (Throwable ignored) {}
        INST = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(rx, f);
    }

    private void show() {
        android.util.Log.d("MetroBar", "LockSvc show() shown=" + shown);
        if (shown) return;
        // 静默显示：不点亮屏幕，用户自己按电源键亮屏时锁屏已经在上面
        view = new LockView(this);
        view.setCallback(new LockView.Callback() {
            public void onUnlock() { hide(); }
            public void onMedia(int kind) { com.hbuli.metrobar.NotifListener.mediaKey(kind); }
        });
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        try { wm.getDefaultDisplay().getRealMetrics(dm); } catch (Throwable ignored) {}
        if (dm.widthPixels <= 0) { dm.widthPixels = 1280; dm.heightPixels = 2772; }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dm.widthPixels,
                dm.heightPixels,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        try { lp.setFitInsetsTypes(0); } catch (Throwable ignored) {}
        try { lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; } catch (Throwable ignored) {}
        try {
            wm.addView(view, lp);
            shown = true;
            view.invalidate();
            android.util.Log.d("MetroBar", "LockSvc added, view=" + view + " visible=" + view.isShown());
        } catch (Throwable t) {
            android.util.Log.e("MetroBar", "LockSvc addView fail", t);
            shown = false;
        }
    }

    private void hide() {
        android.util.Log.d("MetroBar", "LockSvc hide() shown=" + shown);
        if (!shown) return;
        try { wm.removeView(view); } catch (Throwable ignored) {}
        shown = false;
        view = null;
        try { if (wl != null) wl.release(); } catch (Throwable ignored) {}
        wl = null;
    }

    @Override
    public int onStartCommand(Intent i, int flags, int start) { return START_STICKY; }

    @Override
    public void onDestroy() {
        try { unregisterReceiver(rx); } catch (Throwable ignored) {}
        hide();
        if (INST == this) INST = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }
}
