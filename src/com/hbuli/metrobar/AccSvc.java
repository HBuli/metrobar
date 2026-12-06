package com.hbuli.metrobar;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;

/** 判断前台应用是否真的全屏（内容铺到屏幕顶端） */
public class AccSvc extends AccessibilityService {

    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable poll = new Runnable() {
        public void run() {
            check();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        try { h.removeCallbacks(poll); h.post(poll); } catch (Throwable ignored) {}
    }

    @Override
    public void onDestroy() {
        try { h.removeCallbacks(poll); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        int t = e.getEventType();
        if (t == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || t == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            check();
        }
    }

    private void check() {
        boolean fs = false;
        String dbg = "-";
        try {
            int screenH = getResources().getDisplayMetrics().heightPixels;
            StringBuilder sb = new StringBuilder();
            int n = 0;
            boolean hasSystem = false;
            int appTop = -1, appH = -1;
            for (AccessibilityWindowInfo w : getWindows()) {
                n++;
                Rect r = new Rect();
                w.getBoundsInScreen(r);
                sb.append("t").append(w.getType()).append(w.isFocused() ? "F" : "-")
                  .append("(").append(r.top).append(",").append(r.height()).append(") ");
                if (w.getType() == AccessibilityWindowInfo.TYPE_SYSTEM) hasSystem = true;
                if (w.isFocused() && w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    appTop = r.top; appH = r.height();
                }
            }
            // 横屏 + 应用窗口铺满整屏 = 全屏播放/游戏
            boolean land = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            fs = land && appTop >= 0 && appTop <= 2 && appH >= screenH - 4;
            dbg = "n=" + n + " hasSys=" + hasSystem + " " + sb;
        } catch (Throwable ignored) {}
        android.util.Log.d("MetroBar", "AccSvc fs=" + fs + " bounds=" + dbg);
        try { if (StatusBarService.INSTANCE != null) StatusBarService.INSTANCE.applyFs(fs); } catch (Throwable ignored) {}
    }

    @Override public void onInterrupt() {}
}
