package com.hbuli.metrobar;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Metro/WP 风格状态栏，尺寸按 METROV 预览图 1280x170 对齐 */
public class StatusBarView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat fmt = new SimpleDateFormat("h:mm", Locale.getDefault());

    private int battery = 100;
    private boolean charging = false;
    private boolean airplane = false;
    private boolean wifiOn = false;
    private boolean btOn = false;
    private int cellLevel = 4;

    private boolean expanded = false;   // 点按后显示全部图标
    private Runnable onPullDown;
    private float downY = -1;

    public void setOnPullDown(Runnable r) { onPullDown = r; }
    public void collapseIcons() { expanded = false; invalidate(); }
    private long lastTap = 0;

    public StatusBarView(Context c) {
        super(c);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setWillNotDraw(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        tick();
    }

    @Override
    protected void onDetachedFromWindow() {
        h.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    private void tick() {
        readBattery();
        airplane = Settings.Global.getInt(getContext().getContentResolver(),
                Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
        wifiOn = false;
        btOn = false;
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            wifiOn = wm != null && wm.isWifiEnabled();
        } catch (Throwable ignored) {}
        try {
            android.bluetooth.BluetoothManager bm = (android.bluetooth.BluetoothManager)
                    getContext().getSystemService(Context.BLUETOOTH_SERVICE);
            btOn = bm != null && bm.getAdapter() != null && bm.getAdapter().isEnabled();
        } catch (Throwable ignored) {}
        invalidate();
        h.postDelayed(new Runnable() { public void run() { tick(); } }, 1000);
    }

    private void readBattery() {
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent i = getContext().registerReceiver(null, f);
            if (i != null) {
                int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (lvl >= 0 && sc > 0) battery = Math.round(lvl * 100f / sc);
                int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING
                        || st == BatteryManager.BATTERY_STATUS_FULL;
            }
        } catch (Throwable ignored) {}
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        final float W = 1280f;                       // 设计基准宽度
        float s = Math.min(getWidth() / 1280f, getHeight() / 170f);
        c.save();
        c.scale(s, s);
        final float CY = 62f;            // METROV 截图：文字/图标垂直中心 y=62

        // DEBUG 标尺（临时）
        // p.setColor(0xFFFF0000); c.drawRect(0, 0, W, 3, p);
        // p.setColor(0xFF00FF00); c.drawRect(0, getHeight() - 3, W, getHeight(), p);

        // ---------- 读取配置 ----------
        android.content.SharedPreferences cfg = getContext().getSharedPreferences("metrobar", 0);
        float gapPx = cfg.getInt("bar_gap", 30);
        boolean sWifi = cfg.getBoolean("show_wifi", true);
        boolean sSig = cfg.getBoolean("show_sig", true);
        boolean sBatt = cfg.getBoolean("show_batt", true);
        boolean sTime = cfg.getBoolean("show_time", true);

        // ---------- 左侧图标 ----------
        float lx = 79f;
        if (expanded) {
            drawCell(c, lx + 20f, CY);
            lx += 40f + gapPx;
        }
        if (airplane) {
            drawPlane(c, lx + 15f, CY);
            lx += 30f + gapPx;
        } else if (wifiOn && sWifi) {
            drawWifi(c, lx + 39f, 81f);
            lx += 78f + gapPx;
        } else if (sSig) {
            drawCell(c, lx + 20f, CY);
            lx += 40f + gapPx;
        }

        // ---------- 右侧：电量% + 电池 + 时间 ----------
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        tp.setTextSize(49f);
        tp.setColor(0xFFFFFFFF);
        tp.setTextAlign(Paint.Align.RIGHT);

        float rx = 1185f;
        if (sTime) {
            String t = fmt.format(new Date());
            c.drawText(t, rx, 79f, tp);
            rx -= tp.measureText(t) + gapPx;
        }
        if (sBatt) {
            String bs = battery + "%";
            c.drawText(bs, rx, 79f, tp);
            rx -= tp.measureText(bs) + gapPx;
            float bw = 50f, bh = 35f;
            int bcol = charging ? 0xFF34C759
                    : battery < 5 ? 0xFFFF3B30
                    : battery < 30 ? 0xFFFFA000 : 0xFFFFFFFF;
            p.setColor(0xFFFFFFFF);          // 外框与凸起始终白色
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            rect.set(rx - bw - 6f, 45f, rx - 6f, 80f);
            c.drawRect(rect, p);
            p.setStyle(Paint.Style.FILL);
            rect.set(rx - 6f, 53f, rx - 1f, 73f);
            c.drawRect(rect, p);
            p.setColor(bcol);                // 只给填充条上色
            float innerL = rx - bw + 1.5f, innerR = rx - 10.5f;
            float innerW = innerR - innerL;
            if (charging) {
                drawBolt(c, (innerL + innerR) / 2f, 62f, bcol);
            } else {
                rect.set(innerL, 51.5f, innerL + innerW * Math.max(0, Math.min(100, battery)) / 100f, 73.5f);
                c.drawRect(rect, p);
            }
        }
    }

    private void drawBolt(Canvas c, float cx, float cy, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        android.graphics.Path pt = new android.graphics.Path();
        pt.moveTo(cx + 5f, cy - 13f);
        pt.lineTo(cx - 7f, cy + 2f);
        pt.lineTo(cx - 1f, cy + 2f);
        pt.lineTo(cx - 4f, cy + 13f);
        pt.lineTo(cx + 8f, cy - 3f);
        pt.lineTo(cx + 2f, cy - 3f);
        pt.close();
        c.drawPath(pt, p);
        c.restore();
    }

    private void drawCell(Canvas c, float cx, float cy) {
        float bw = 9f, gap = 3.5f;
        float base = cy + 16f;
        float startX = cx - (4 * bw + 3 * gap) / 2f;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) {
            float hh = 10f + i * 9f;
            p.setColor(i <= cellLevel - 1 ? 0xFFFFFFFF : 0x66FFFFFF);
            rect.set(startX + i * (bw + gap), base - hh, startX + i * (bw + gap) + bw, base);
            c.drawRect(rect, p);
        }
    }

    private void drawWifi(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6.5f);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(0xFFFFFFFF);
        float[] radii = {39f, 29f, 18f};
        for (float r : radii) {
            rect.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(rect, 180f, 90f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - 4f, cy - 5.5f, 5f, p);
    }

    private void drawBt(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(0xFFFFFFFF);
        path.reset();
        float top = cy - 17f, bot = cy + 17f;
        path.moveTo(cx, top);
        path.lineTo(cx, bot);
        path.moveTo(cx, top);
        path.lineTo(cx + 10f, top + 11f);
        path.lineTo(cx - 10f, bot - 11f);
        path.moveTo(cx, bot);
        path.lineTo(cx + 10f, bot - 11f);
        path.lineTo(cx - 10f, top + 11f);
        c.drawPath(path, p);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawPlane(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        path.reset();
        float u = 2.2f;
        path.moveTo(cx, cy - 20f);
        path.lineTo(cx + u, cy - 20f);
        path.lineTo(cx + u, cy - 2f);
        path.lineTo(cx + 19f, cy + 8f);
        path.lineTo(cx + 19f, cy + 11f);
        path.lineTo(cx + u, cy + 4f);
        path.lineTo(cx + u, cy + 14f);
        path.lineTo(cx + 9f, cy + 19f);
        path.lineTo(cx + 9f, cy + 21f);
        path.lineTo(cx, cy + 18f);
        path.lineTo(cx - 9f, cy + 21f);
        path.lineTo(cx - 9f, cy + 19f);
        path.lineTo(cx - u, cy + 14f);
        path.lineTo(cx - u, cy + 4f);
        path.lineTo(cx - 19f, cy + 11f);
        path.lineTo(cx - 19f, cy + 8f);
        path.lineTo(cx - u, cy - 2f);
        path.lineTo(cx - u, cy - 20f);
        path.close();
        c.drawPath(path, p);
    }

    /** 兼容旧调用（数据自采，忽略） */
    public void setData(String time, int pct, boolean chg, boolean wifi, int wlvl, boolean bt, boolean air, int sig) {
        battery = pct; charging = chg;
    }

    /** 点击切换"点按后"的全部图标 */
    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
            downY = e.getY() / Math.min(getWidth() / 1280f, getHeight() / 170f);
            long now = System.currentTimeMillis();
            if (now - lastTap > 250) {
                lastTap = now;
                expanded = !expanded;
                invalidate();
            }
            return true;
        }
        if (e.getAction() == android.view.MotionEvent.ACTION_MOVE && downY >= 0) {
            if (e.getY() - downY > 25f) {
                downY = -1;
                if (onPullDown != null) onPullDown.run();
                return true;
            }
        }
        if (e.getAction() == android.view.MotionEvent.ACTION_UP) downY = -1;
        return true;
    }
}
