package com.hbuli.metrobar;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** METROV 风格下拉通知中心，坐标取自 1280x2772 截图 */
public class PanelView extends View {

    static final int BLUE = 0xFF203BA8;
    static final int DARK = 0xFF1A1A1A;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final java.util.HashMap<String, android.graphics.Bitmap> bmCache = new java.util.HashMap<>();

    private android.graphics.Bitmap icon(String n) {
        if (bmCache.containsKey(n)) return bmCache.get(n);
        android.graphics.Bitmap b = null;
        try (java.io.InputStream is = getContext().getAssets().open("icons/" + n + ".png")) {
            b = android.graphics.BitmapFactory.decodeStream(is);
        } catch (Throwable ignored) {}
        bmCache.put(n, b);
        return b;
    }

    private void drawIcon(Canvas c, String name, float cx, float cy, float size) {
        android.graphics.Bitmap b = icon(name);
        if (b == null) return;
        float h = size / 2f;
        r.set(cx - h, cy - h, cx + h, cy + h);
        c.drawBitmap(b, null, r, pp);
    }
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final SimpleDateFormat df = new SimpleDateFormat("M/d", Locale.getDefault());

    // 磁贴
    static final float TILE_X0 = 71, TILE_W = 271, TILE_GAP = 19, TILE_Y = 255, TILE_H = 170;
    // 滑块
    static final float TRACK_X0 = 200, TRACK_X1 = 1200;
    static final float BRIGHT_Y = 525, VOL_Y = 645;

    private int brightness = 60;
    private int volume = 40;
    private boolean wifi = false, bt = false, dark = true, vibrate = false;
    private boolean draggingBright = false;
    private boolean draggingVol = false;
    private float downY = -1;
    private final java.util.List<float[]> btnRects = new java.util.ArrayList<>();
    private final java.util.List<float[]> cardRects = new java.util.ArrayList<>();
    private float downX = -1f;
    private float startT = 0f;
    static final java.util.HashSet<String> HIDDEN = new java.util.HashSet<>();
    private final java.util.List<float[]> mediaBtns = new java.util.ArrayList<>();
    private float notifStartY = 880f;
    private android.media.session.MediaController mcCache;

    private android.media.session.MediaController getMediaController() {
        try {
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
            java.util.List<android.media.session.MediaController> l =
                    msm.getActiveSessions(new android.content.ComponentName(getContext(), com.hbuli.metrobar.NotifListener.class));
            for (android.media.session.MediaController m : l) {
                android.media.session.PlaybackState ps = m.getPlaybackState();
                if (ps != null && (ps.getState() == android.media.session.PlaybackState.STATE_PLAYING
                        || ps.getState() == android.media.session.PlaybackState.STATE_PAUSED)) return m;
            }
        } catch (Throwable t) {
            android.util.Log.e("MetroBar", "getActiveSessions fail", t);
        }
        return null;
    }

    private Runnable onClose;

    public PanelView(Context c) {
        super(c);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    public void setOnClose(Runnable r0) { onClose = r0; }

    public void refresh() {
        try {
            int raw = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            if (raw < 20) raw = 153;
            brightness = Math.min(100, raw * 100 / 255);
        } catch (Throwable ignored) {}
        try {
            android.media.AudioManager am = (android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            volume = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / Math.max(1, max);
        } catch (Throwable ignored) {}
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            wifi = wm != null && wm.isWifiEnabled();
        } catch (Throwable ignored) {}
        try {
            android.bluetooth.BluetoothManager bm = (android.bluetooth.BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
            bt = bm != null && bm.getAdapter() != null && bm.getAdapter().isEnabled();
        } catch (Throwable ignored) {}
        dark = (getContext().getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        final float W = 1280f;
        float s = Math.min(getWidth() / 1280f, getHeight() / 2772f);
        c.save();
        c.scale(s, s);
        // 背景
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        c.drawRect(0, 0, W, getHeight(), p);

        // ---------- 第一行：运营商 / 电量+日期 ----------
        String carrier = "中国电信";
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager) getContext().getSystemService(Context.TELEPHONY_SERVICE);
            String n = tm != null ? tm.getNetworkOperatorName() : null;
            if (n != null && !n.isEmpty()) carrier = n;
        } catch (Throwable ignored) {}
        tp.setTextSize(48f);
        tp.setColor(0xFFFFFFFF);
        tp.setTextAlign(Paint.Align.LEFT);
        c.drawText(carrier, 74f, 176f, tp);

        int bat = 36;
        try {
            android.os.BatteryManager bm = (android.os.BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
            int v = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (v >= 0) bat = v;
        } catch (Throwable ignored) {}
        tp.setTextAlign(Paint.Align.RIGHT);
        c.drawText(bat + "%", 1034f, 172f, tp);
        c.drawText(df.format(new Date()), 1185f, 172f, tp);

        // ---------- 快捷磁贴 ----------
        drawTile(c, 0, "WI-FI", wifi, TILE_WIFI);
        drawTile(c, 1, "蓝牙", bt, TILE_BT);
        drawTile(c, 2, "深色模式", dark, TILE_DARK);
        drawTile(c, 3, "振动", vibrate, TILE_VIB);

        // ---------- 亮度 ----------
        drawSlider(c, 100f, BRIGHT_Y, brightness, IMG_SUN);
        // ---------- 音量 ----------
        drawSlider(c, 100f, VOL_Y, volume, IMG_VOL);

        // ---------- 所有设置 ----------
        tp.setTextSize(44f);
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setColor(0xFFFFFFFF);
        c.drawText("所有设置", 1207f, 783f, tp);
        drawIcon(c, "settings", 975f, 762f, 44f);
        // 全部清除
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFFFFFFFF);
        float cxx = 112f, cyy = 762f, r8 = 16f;
        c.drawLine(cxx - r8, cyy - r8, cxx + r8, cyy + r8, p);
        c.drawLine(cxx + r8, cyy - r8, cxx - r8, cyy + r8, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(34f);
        tp.setFakeBoldText(true);
        tp.setColor(0xFFFFFFFF);
        c.drawText("全部清除", 150f, 774f, tp);

        // ---------- 媒体卡片 ----------
        mediaBtns.clear();
        android.media.session.MediaController mc = getMediaController();
        if (mc != null) {
            android.media.MediaMetadata mm = mc.getMetadata();
            android.media.session.PlaybackState ps = mc.getPlaybackState();
            boolean playing = ps != null && ps.getState() == android.media.session.PlaybackState.STATE_PLAYING;
            float my = 880f;
            float mh = 300f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF1A1A1A);
            r.set(50f, my, W - 50f, my + mh);
            c.drawRect(r, p);
            android.graphics.Bitmap art = mm == null ? null : mm.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (art == null && mm != null) art = mm.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);
            if (art != null) {
                int sw = art.getWidth(), sh = art.getHeight();
                int side = Math.min(sw, sh);
                int sx0 = (sw - side) / 2, sy0 = (sh - side) / 2;
                r.set(120f, my + 50f, 320f, my + 250f);
                c.drawBitmap(art, new android.graphics.Rect(sx0, sy0, sx0 + side, sy0 + side), r, pp);
            } else {
                p.setColor(0xFF203BA8);
                r.set(120f, my + 50f, 320f, my + 250f);
                c.drawRect(r, p);
            }
            String t1 = mm == null ? "" : String.valueOf(mm.getDescription().getTitle());
            String t2 = mm == null ? "" : String.valueOf(mm.getDescription().getSubtitle());
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setFakeBoldText(true);
            tp.setTextSize(44f);
            tp.setColor(0xFFFFFFFF);
            c.drawText(ellipsize(t1, tp, W - 800f), 360f, my + 150f, tp);
            tp.setFakeBoldText(false);
            tp.setTextSize(32f);
            tp.setColor(0xFF9A9A9A);
            c.drawText(ellipsize(t2, tp, W - 800f), 360f, my + 205f, tp);

            // 控制按钮：上一首 / 播放暂停 / 下一首
            float bx = W - 380f;
            for (int k = 0; k < 3; k++) {
                int kind = k == 0 ? 0 : (k == 2 ? 3 : (playing ? 2 : 1));
                drawMediaIcon(c, kind, bx + 50f, my + 150f, 56f);
                mediaBtns.add(new float[]{bx, my + 95f, bx + 100f, my + 205f, k});
                bx += 110f;
            }
            tp.setTextAlign(Paint.Align.LEFT);
            notifStartY = my + mh + 16f;
        } else {
            notifStartY = 880f;
        }

        // ---------- 通知区 ----------
        java.util.List<com.hbuli.metrobar.NotifListener.Item> list;
        synchronized (com.hbuli.metrobar.NotifListener.ITEMS) {
            list = new java.util.ArrayList<>(com.hbuli.metrobar.NotifListener.ITEMS);
        }
        for (java.util.Iterator<com.hbuli.metrobar.NotifListener.Item> itr = list.iterator(); itr.hasNext(); ) {
            if (HIDDEN.contains(itr.next().key)) itr.remove();
        }
        if (list.isEmpty()) {
            tp.setTextSize(84f);
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setColor(0xFFFFFFFF);
            c.drawText("没有通知", 72f, notifStartY + 73f, tp);
        } else {
            btnRects.clear();
            cardRects.clear();
            float y = notifStartY;
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                com.hbuli.metrobar.NotifListener.Item it = list.get(i);
                int nAct = Math.min(3, it.actionTitles.size());
                float cardH = nAct > 0 ? 340f : 300f;
                cardRects.add(new float[]{y, y + cardH, i});

                // 应用图标：主色矩形 + 居中图标
                p.setColor(it.color);
                r.set(120f, y + 40f, 204f, y + 124f);
                c.drawRect(r, p);
                if (it.icon != null) {
                    r.set(120f, y + 40f, 204f, y + 124f);
                    c.drawBitmap(it.icon, null, r, pp);
                } else {
                    String ch = (it.appName == null || it.appName.isEmpty()) ? "?" : it.appName.substring(0, 1).toUpperCase();
                    tp.setTextSize(52f);
                    tp.setFakeBoldText(true);
                    tp.setTextAlign(Paint.Align.CENTER);
                    tp.setColor(0xFFFFFFFF);
                    c.drawText(ch, 162f, y + 106f, tp);
                    tp.setTextAlign(Paint.Align.LEFT);
                }

                tp.setTextSize(56f);
                tp.setFakeBoldText(true);
                tp.setTextAlign(Paint.Align.LEFT);
                tp.setColor(0xFFFFFFFF);
                c.drawText(ellipsize(it.appName, tp, W - 460f), 224f, y + 108f, tp);

                tp.setTextSize(44f);
                c.drawText(ellipsize(it.title, tp, W - 420f), 120f, y + 190f, tp);
                tp.setTextAlign(Paint.Align.RIGHT);
                tp.setTextSize(38f);
                c.drawText(it.time == null ? "" : it.time, W - 120f, y + 188f, tp);
                tp.setTextAlign(Paint.Align.LEFT);

                tp.setTextSize(38f);
                tp.setFakeBoldText(false);
                tp.setColor(0xFF8A8A8A);
                String body = it.text == null ? "" : it.text;
                float maxW = W - 240f;
                if (tp.measureText(body) <= maxW) {
                    c.drawText(body, 120f, y + 244f, tp);
                } else {
                    int n1 = tp.breakText(body, true, maxW, null);
                    c.drawText(body.substring(0, n1), 120f, y + 244f, tp);
                    String rest = body.substring(n1);
                    if (tp.measureText(rest) > maxW) {
                        int n2 = tp.breakText(rest, true, maxW - tp.measureText("\u2026"), null);
                        rest = rest.substring(0, Math.max(0, n2)) + "\u2026";
                    }
                    c.drawText(rest, 120f, y + 292f, tp);
                }

                if (nAct > 0) {
                    float bx = 120f;
                    tp.setTextSize(32f);
                    for (int a = 0; a < nAct; a++) {
                        String label = it.actionTitles.get(a);
                        float tw = tp.measureText(label);
                        tp.setColor(0xFF4F7CFF);
                        c.drawText(label, bx, y + cardH - 18f, tp);
                        btnRects.add(new float[]{bx - 8f, y + cardH - 58f, bx + tw + 8f, y + cardH - 2f, i, a});
                        bx += tw + 48f;
                    }
                }


                y += cardH + 16f;
            }
        }
        c.restore();
    }

    // 磁贴图标类型
    static final int TILE_WIFI = 0, TILE_BT = 1, TILE_DARK = 2, TILE_VIB = 3;

    private void drawMediaIcon(Canvas c, int kind, float cx, float cy, float s) {
        float h = s / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        android.graphics.Path path = new android.graphics.Path();
        if (kind == 1) {            // play
            path.moveTo(cx - h * 0.55f, cy - h);
            path.lineTo(cx + h * 0.85f, cy);
            path.lineTo(cx - h * 0.55f, cy + h);
            path.close();
            c.drawPath(path, p);
        } else if (kind == 2) {     // pause
            c.drawRect(cx - h * 0.62f, cy - h, cx - h * 0.18f, cy + h, p);
            c.drawRect(cx + h * 0.18f, cy - h, cx + h * 0.62f, cy + h, p);
        } else if (kind == 0) {     // prev
            c.drawRect(cx - h * 0.85f, cy - h, cx - h * 0.60f, cy + h, p);
            path.moveTo(cx + h * 0.75f, cy - h);
            path.lineTo(cx - h * 0.40f, cy);
            path.lineTo(cx + h * 0.75f, cy + h);
            path.close();
            c.drawPath(path, p);
        } else {                    // next
            path.moveTo(cx - h * 0.75f, cy - h);
            path.lineTo(cx + h * 0.40f, cy);
            path.lineTo(cx - h * 0.75f, cy + h);
            path.close();
            c.drawPath(path, p);
            c.drawRect(cx + h * 0.60f, cy - h, cx + h * 0.85f, cy + h, p);
        }
    }

    private void drawWifiBar(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6.5f);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(0xFFFFFFFF);
        float[] radii = {39f, 29f, 18f};
        for (float rr : radii) {
            r.set(cx - rr, cy - rr, cx + rr, cy + rr);
            c.drawArc(r, 180f, 90f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - 4f, cy - 5.5f, 5f, p);
    }

    private void setVolume(float x) {
        float pct = (x - TRACK_X0) / (TRACK_X1 - TRACK_X0);
        if (pct < 0) pct = 0;
        if (pct > 1) pct = 1;
        volume = (int) (pct * 100);
        try {
            android.media.AudioManager am = (android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, Math.round(pct * max), 0);
        } catch (Throwable ignored) {}
        invalidate();
    }

    private String ellipsize(String s, Paint paint, float maxW) {
        if (s == null) return "";
        if (paint.measureText(s) <= maxW) return s;
        int n = paint.breakText(s, true, maxW - paint.measureText("…"), null);
        if (n <= 0) return "";
        return s.substring(0, n) + "…";
    }

    private void drawTile(Canvas c, int i, String label, boolean on, int icon) {
        float x = TILE_X0 + i * (TILE_W + TILE_GAP);
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? BLUE : DARK);
        c.drawRect(x, TILE_Y, x + TILE_W, TILE_Y + TILE_H, p);

        String iconName = icon == TILE_WIFI ? "wifi" : icon == TILE_BT ? "bt" : icon == TILE_DARK ? "moon" : "vibrate";
        drawIcon(c, iconName, x + 21 + 23, TILE_Y + 27 + 23, 46f);
        tp.setTextSize(30f);
        tp.setTextAlign(Paint.Align.LEFT);
        c.drawText(label, x + 17, TILE_Y + 151, tp);
    }

    private void drawSlider(Canvas c, float ix, float cy, int pct, int icon) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        switch (icon) {
            case IMG_SUN: drawSunIcon(c, ix, cy); break;
            case IMG_VOL: drawVolIcon(c, ix, cy); break;
        }
        // 轨道
        p.setColor(0xFF1A1A1A);
        r.set(TRACK_X0, cy - 15, TRACK_X1, cy + 15);
        c.drawRect(r, p);
        // 填充
        p.setColor(BLUE);
        r.set(TRACK_X0, cy - 15, TRACK_X0 + (TRACK_X1 - TRACK_X0) * pct / 100f, cy + 15);
        c.drawRect(r, p);
        // 手柄
        p.setColor(0xFFFFFFFF);
        float hx = TRACK_X0 + (TRACK_X1 - TRACK_X0) * pct / 100f;
        r.set(hx - 26, cy - 32, hx + 26, cy + 32);
        c.drawRect(r, p);
    }

    static final int IMG_SUN = 0, IMG_VOL = 1;

    private void drawWifiIcon(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        float[] rr = {26f, 18f, 10f};
        for (float rad : rr) {
            r.set(cx - rad, cy + 12 - rad, cx + rad, cy + 12 + rad);
            c.drawArc(r, 180f, 90f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - 3f, cy + 8f, 4f, p);
    }

    private void drawBtIcon(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setStrokeJoin(Paint.Join.ROUND);
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(cx, cy - 20);
        path.lineTo(cx, cy + 20);
        path.moveTo(cx, cy - 20); path.lineTo(cx + 12, cy - 8); path.lineTo(cx - 12, cy + 8);
        path.moveTo(cx, cy + 20); path.lineTo(cx + 12, cy + 8); path.lineTo(cx - 12, cy - 8);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawMoonIcon(Canvas c, float cx, float cy) {
        android.graphics.Path path = new android.graphics.Path();
        r.set(cx - 20, cy - 20, cx + 20, cy + 20);
        path.addArc(r, 60, 240);
        android.graphics.Path inner = new android.graphics.Path();
        r.set(cx - 8, cy - 28, cx + 32, cy + 12);
        path.addCircle(cx + 6, cy - 8, 22, android.graphics.Path.Direction.CW);
        path.setFillType(android.graphics.Path.FillType.EVEN_ODD);
        c.drawPath(path, p);
    }

    private void drawVibIcon(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.FILL);
        r.set(cx - 10, cy - 20, cx + 10, cy + 20);
        c.drawRoundRect(r, 4, 4, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        for (int i = 1; i <= 2; i++) {
            float d = 10 + i * 9;
            c.drawLine(cx - d, cy - 12, cx - d, cy + 12, p);
            c.drawLine(cx + d, cy - 12, cx + d, cy + 12, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawSunIcon(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, 16f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            float x1 = (float) (cx + Math.cos(a) * 21), y1 = (float) (cy + Math.sin(a) * 21);
            float x2 = (float) (cx + Math.cos(a) * 27), y2 = (float) (cy + Math.sin(a) * 27);
            c.drawLine(x1, y1, x2, y2, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawVolIcon(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.FILL);
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(cx - 20, cy - 8);
        path.lineTo(cx - 8, cy - 8);
        path.lineTo(cx + 6, cy - 20);
        path.lineTo(cx + 6, cy + 20);
        path.lineTo(cx - 8, cy + 8);
        path.lineTo(cx - 20, cy + 8);
        path.close();
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f);
        r.set(cx + 4, cy - 14, cx + 26, cy + 14);
        c.drawArc(r, -60, 120, false, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawGear(Canvas c, float cx, float cy, float rad) {
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            float x = (float) (cx + Math.cos(a) * rad), y = (float) (cy + Math.sin(a) * rad);
            c.drawCircle(x, y, 5f, p);
        }
        c.drawCircle(cx, cy, rad * 0.75f, p);
        p.setColor(0xFF000000);
        c.drawCircle(cx, cy, rad * 0.3f, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float s = Math.min(getWidth() / 1280f, getHeight() / 2772f);
        float x = e.getX() / s, y = e.getY() / s;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downY = y;
            downX = x;
            startT = getTranslationY();
            // 磁贴
            if (y >= TILE_Y && y <= TILE_Y + TILE_H) {
                for (int i = 0; i < 4; i++) {
                    float tx = TILE_X0 + i * (TILE_W + TILE_GAP);
                    if (x >= tx && x <= tx + TILE_W) {
                        toggle(i);
                        return true;
                    }
                }
            }
            // 亮度滑条
            if (Math.abs(y - BRIGHT_Y) < 40 && x > TRACK_X0 - 40 && x < TRACK_X1 + 40) {
                draggingBright = true;
                setBrightness(x);
                return true;
            }
            // 音量滑条
            if (Math.abs(y - VOL_Y) < 40 && x > TRACK_X0 - 40 && x < TRACK_X1 + 40) {
                draggingVol = true;
                setVolume(x);
                return true;
            }
            // 全部清除
            if (y > 720 && y < 800 && x < 480) {
                synchronized (com.hbuli.metrobar.NotifListener.ITEMS) {
                    for (com.hbuli.metrobar.NotifListener.Item it : com.hbuli.metrobar.NotifListener.ITEMS) {
                        HIDDEN.add(it.key);
                    }
                }
                com.hbuli.metrobar.NotifListener.cancelAll();
                invalidate();
                return true;
            }
            // 媒体控制按钮
            for (float[] b : mediaBtns) {
                if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) {
                    android.media.session.MediaController m2 = getMediaController();
                    android.util.Log.d("MetroBar", "media click k=" + (int) b[4] + " mc=" + m2);
                    if (m2 != null) {
                        try {
                            int k = (int) b[4];
                            int code = k == 0 ? android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
                                    : k == 2 ? android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                                    : android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
                            // 直接用媒体键（B 站等不吃外部 transportControls），走 root 注入
                            final int keyCode = code;
                            new Thread(new Runnable() {
                                public void run() {
                                    try {
                                        java.lang.Process pr = Runtime.getRuntime().exec(new String[]{"su", "-c", "input keyevent " + keyCode});
                                        pr.waitFor();
                                    } catch (Throwable ignored) {}
                                }
                            }).start();
                        } catch (Throwable t) {
                            android.util.Log.e("MetroBar", "media key fail", t);
                        }
                    }
                    invalidate();
                    return true;
                }
            }
            // 所有设置
            if (y > 720 && y < 800) {
                try {
                    Intent i = new Intent(Settings.ACTION_SETTINGS);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                } catch (Throwable ignored) {}
                if (onClose != null) onClose.run();
                return true;
            }
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_MOVE) {
            if (downX >= 0 && x - downX > 120f && Math.abs(y - downY) < 90f) {
                for (float[] cr : cardRects) {
                    if (y >= cr[0] && y <= cr[1]) {
                        java.util.List<com.hbuli.metrobar.NotifListener.Item> l3;
                        synchronized (com.hbuli.metrobar.NotifListener.ITEMS) {
                            l3 = new java.util.ArrayList<>(com.hbuli.metrobar.NotifListener.ITEMS);
                        }
                        int idx = (int) cr[2];
                        if (idx < l3.size()) {
                            String k = l3.get(idx).key;
                            HIDDEN.add(k);
                            com.hbuli.metrobar.NotifListener.cancelKey(k);
                        }
                        downX = -1f;
                        invalidate();
                        return true;
                    }
                }
            }
            float dy = y - downY;
            float dx = x - downX;
            if (downY >= 0 && Math.abs(dy) > Math.abs(dx) && dy < 0) {
                setTranslationY(Math.min(0f, startT + dy));
                return true;
            }
            if (draggingBright) { setBrightness(x); return true; }
            if (draggingVol) { setVolume(x); return true; }
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            draggingBright = false;
            draggingVol = false;
            if (getTranslationY() < -getHeight() * 0.18f) {
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(getTranslationY(), -getHeight());
                va.setDuration(200);
                va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    public void onAnimationUpdate(android.animation.ValueAnimator a) {
                        setTranslationY((Float) a.getAnimatedValue());
                    }
                });
                va.addListener(new android.animation.AnimatorListenerAdapter() {
                    public void onAnimationEnd(android.animation.Animator a) {
                        // 先隐藏再通知关闭，彻底避免移除前的最后一帧回闪
                        setVisibility(INVISIBLE);
                        if (onClose != null) onClose.run();
                    }
                });
                va.start();
                downY = -1;
                return true;
            } else if (getTranslationY() < 0f) {
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(getTranslationY(), 0f);
                va.setDuration(200);
                va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    public void onAnimationUpdate(android.animation.ValueAnimator a) {
                        setTranslationY((Float) a.getAnimatedValue());
                    }
                });
                va.start();
            }
            if (y > 720 && y < 800 && x < 480) {
                com.hbuli.metrobar.NotifListener.cancelAll();
                invalidate();
                downY = -1;
                return true;
            }
            downY = -1;
            for (float[] b : btnRects) {
                if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) {
                    java.util.List<com.hbuli.metrobar.NotifListener.Item> l2;
                    synchronized (com.hbuli.metrobar.NotifListener.ITEMS) {
                        l2 = new java.util.ArrayList<>(com.hbuli.metrobar.NotifListener.ITEMS);
                    }
                    int i = (int) b[4], a = (int) b[5];
                    if (i < l2.size()) {
                        com.hbuli.metrobar.NotifListener.Item item = l2.get(i);
                        if (a < 0) {
                            com.hbuli.metrobar.NotifListener.cancelKey(item.key);
                        } else {
                            android.app.RemoteInput[] ris = com.hbuli.metrobar.NotifListener.remoteInputs(item, a);
                            if (ris != null && ris.length > 0) {
                                com.hbuli.metrobar.ReplyActivity.target = item.actionIntents.get(a);
                                com.hbuli.metrobar.ReplyActivity.inputs = ris;
                                com.hbuli.metrobar.ReplyActivity.hint = item.actionTitles.get(a);
                                try {
                                    android.content.Intent i2 = new android.content.Intent(getContext(), com.hbuli.metrobar.ReplyActivity.class);
                                    i2.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                                    getContext().startActivity(i2);
                                } catch (Throwable ignored) {}
                            } else {
                                com.hbuli.metrobar.NotifListener.fire(item, a);
                            }
                        }
                    }
                    invalidate();
                    return true;
                }
            }
            return true;
        }
        return true;
    }

    private void setBrightness(float x) {
        float pct = Math.max(0, Math.min(1, (x - TRACK_X0) / (TRACK_X1 - TRACK_X0)));
        brightness = Math.round(pct * 100);
        try {
            Settings.System.putInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, (int) (pct * 255));
        } catch (Throwable ignored) {}
        invalidate();
    }

    private void toggle(int i) {
        try {
            if (i == 0) {
                wifi = !wifi;
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) wm.setWifiEnabled(wifi);
            } else if (i == 1) {
                bt = !bt;
                android.bluetooth.BluetoothManager bm = (android.bluetooth.BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
                if (bm != null && bm.getAdapter() != null) bm.getAdapter().enable();
            } else if (i == 2) {
                dark = !dark;
                try {
                    Settings.Secure.putInt(getContext().getContentResolver(), "ui_night_mode", dark ? 2 : 1);
                } catch (Throwable ignored) {}
            } else {
                vibrate = !vibrate;
                android.media.AudioManager am = (android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
                if (am != null) am.setRingerMode(vibrate ? android.media.AudioManager.RINGER_MODE_VIBRATE : android.media.AudioManager.RINGER_MODE_NORMAL);
            }
        } catch (Throwable ignored) {}
        invalidate();
    }
}
