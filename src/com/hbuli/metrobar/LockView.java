package com.hbuli.metrobar;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.media.session.MediaController;
import android.view.MotionEvent;
import android.view.View;
import java.util.Calendar;
import java.util.Locale;

public class LockView extends View {

    interface Callback {
        void onUnlock();
        void onMedia(int kind);
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Callback cb;
    private Bitmap wallpaper;
    private String pin = "";
    private String entered = "";
    private boolean showPinPad = false;
    private float downY = -1;
    private float offsetY = 0f;
    private android.animation.ValueAnimator lockAnim;
    private final java.util.List<float[]> mediaBtns = new java.util.ArrayList<>();
    private final java.util.List<float[]> numBtns = new java.util.ArrayList<>();

    public LockView(Context c) {
        super(c);
        tp.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        SharedPreferences sp = c.getSharedPreferences("metrobar", 0);
        pin = sp.getString("pin", "");
        String wp = sp.getString("lock_wallpaper", "");
        if (!wp.isEmpty()) {
            try {
                if (wp.startsWith("content://")) {
                    java.io.InputStream is = c.getContentResolver().openInputStream(android.net.Uri.parse(wp));
                    wallpaper = BitmapFactory.decodeStream(is);
                    if (is != null) is.close();
                } else {
                    wallpaper = BitmapFactory.decodeFile(wp);
                }
            } catch (Throwable ignored) {}
        }
    }

    public void setCallback(Callback c) { cb = c; }
    public boolean hasPin() { return pin != null && pin.length() >= 4; }

    @Override
    protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight();
        c.save();
        c.translate(0f, offsetY);

        if (wallpaper != null) {
            int sw = wallpaper.getWidth(), sh = wallpaper.getHeight();
            float sc = Math.max(W / sw, H / sh);
            int dw = (int) (sw * sc), dh = (int) (sh * sc);
            r.set((W - dw) / 2f, (H - dh) / 2f, (W + dw) / 2f, (H + dh) / 2f);
            c.drawBitmap(wallpaper, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
        } else {
            c.drawColor(0xFF141414);
        }
        // 暗化，保证白字可读
        c.drawColor(0x55000000);

        // 顶部状态栏
        drawTopBar(c, W);

        // 媒体信息（截图坐标：歌名 baseline 239，副标题 315，按钮圆心 y=455）
        MediaController mc = NotifListener.getMedia();
        String t1 = "", t2 = "";
        boolean playing = false;
        if (mc != null) {
            try {
                if (mc.getMetadata() != null) {
                    t1 = str(mc.getMetadata().getString(android.media.MediaMetadata.METADATA_KEY_ARTIST));
                    t2 = str(mc.getMetadata().getString(android.media.MediaMetadata.METADATA_KEY_TITLE));
                }
                playing = mc.getPlaybackState() != null
                        && mc.getPlaybackState().getState() == android.media.session.PlaybackState.STATE_PLAYING;
            } catch (Throwable ignored) {}
        }
        mediaBtns.clear();
        if (mc != null && !t1.isEmpty()) {
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(68f);
        tp.setColor(0xFFFFFFFF);
        c.drawText(ell(t1, tp, W - 160f), 71f, 239f, tp);
        tp.setColor(0xFFE0E0E0);
        c.drawText(ell(t2, tp, W - 160f), 72f, 315f, tp);

        // 三个圆形按钮（直径 118，间距 175）
        float bcy = 455f;
        for (int k = 0; k < 3; k++) {
            float bx = 71f + k * 175f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4f);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(bx + 59f, bcy, 59f, p);
            drawMedia(c, k == 0 ? 0 : (k == 2 ? 3 : (playing ? 2 : 1)), bx + 59f, bcy, 44f);
            mediaBtns.add(new float[]{bx, bcy - 59f, bx + 118f, bcy + 59f, k});
        }
        }

        // 后台下载进度
        float dy = 560f;
        try {
            synchronized (NotifListener.ITEMS) {
                for (NotifListener.Item it : NotifListener.ITEMS) {
                    if (it.progress >= 0 && it.progressMax > 0) {
                        tp.setTextAlign(Paint.Align.LEFT);
                        tp.setTextSize(40f);
                        tp.setColor(0xFFFFFFFF);
                        c.drawText(it.appName, 71f, dy, tp);
                        float pct = Math.max(0f, Math.min(1f, it.progress / (float) it.progressMax));
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(0xFF333333);
                        r.set(71f, dy + 16f, W - 71f, dy + 26f);
                        c.drawRect(r, p);
                        p.setColor(0xFF4F7CFF);
                        r.set(71f, dy + 16f, 71f + (W - 142f) * pct, dy + 26f);
                        c.drawRect(r, p);
                        dy += 86f;
                        if (dy > 1000f) break;
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 时间 / 星期 / 日期（截图坐标：2012 / 2238 / 2436）
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY), mi = cal.get(Calendar.MINUTE);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(0xFFFFFFFF);
        tp.setTextSize(205f);
        c.drawText(h + ":" + String.format(Locale.US, "%02d", mi), 71f, 2012f, tp);

        tp.setTextSize(190f);
        String[] wd = {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};
        c.drawText(wd[cal.get(Calendar.DAY_OF_WEEK) - 1], 71f, 2238f, tp);
        c.drawText((cal.get(Calendar.MONTH) + 1) + "月" + cal.get(Calendar.DAY_OF_MONTH) + "日", 71f, 2436f, tp);

        // 闹钟
        try {
            android.app.AlarmManager am = (android.app.AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
            android.app.AlarmManager.AlarmClockInfo aci = am == null ? null : am.getNextAlarmClock();
            if (aci != null) {
                java.util.Calendar ac = java.util.Calendar.getInstance();
                ac.setTimeInMillis(aci.getTriggerTime());
                // 自绘闹钟图标（不用 emoji）
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(4f);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(96f, 2528f, 22f, p);
                c.drawLine(96f, 2516f, 96f, 2528f, p);
                c.drawLine(96f, 2528f, 106f, 2534f, p);
                tp.setTextSize(52f);
                tp.setTextAlign(Paint.Align.LEFT);
                tp.setColor(0xFFFFFFFF);
                c.drawText(String.format(Locale.US, "%02d:%02d", ac.get(Calendar.HOUR_OF_DAY), ac.get(Calendar.MINUTE)), 134f, 2546f, tp);
            }
        } catch (Throwable ignored) {}

        // 提示
        tp.setTextSize(34f);
        tp.setColor(0xAAFFFFFF);
        c.drawText(hasPin() ? "上滑输入 PIN 码解锁" : "上滑解锁", 71f, H - 80f, tp);

        c.restore();

        // PIN 键盘（不随滑动位移）
        if (showPinPad) {
            c.drawColor(0xCC000000);
            drawPinPad(c, W, H);
        }
    }

    private void animateLock(float to, final boolean unlock) {
        if (lockAnim != null) lockAnim.cancel();
        lockAnim = android.animation.ValueAnimator.ofFloat(offsetY, to);
        lockAnim.setDuration(330);
        lockAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
        lockAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                offsetY = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        lockAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            public void onAnimationEnd(android.animation.Animator a) {
                if (unlock && cb != null) cb.onUnlock();
            }
        });
        lockAnim.start();
    }

    private void drawTopBar(Canvas c, float W) {
        // 借用状态栏那套（简化：WiFi 图标 + 电量 + 时间）
        drawWifi(c, 99f, 62f);
        int bp = 0;
        try {
            android.os.BatteryManager bm = (android.os.BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) bp = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        } catch (Throwable ignored) {}
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setTextSize(49f);
        tp.setColor(0xFFFFFFFF);
        c.drawText(bp + "%", 986f, 79f, tp);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFFFFFFFF);
        r.set(999f, 45f, 1049f, 80f);
        c.drawRect(r, p);
        p.setStyle(Paint.Style.FILL);
        r.set(1050f, 53f, 1055f, 73f);
        c.drawRect(r, p);
        r.set(1004f, 50f, 1004f + 40f * bp / 100f, 75f);
        c.drawRect(r, p);
        Calendar cal = Calendar.getInstance();
        c.drawText(cal.get(Calendar.HOUR_OF_DAY) + ":" + String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE)), 1185f, 79f, tp);
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private void drawPinPad(Canvas c, float W, float H) {
        numBtns.clear();
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(52f);
        tp.setColor(0xFFFFFFFF);
        c.drawText(entered.replaceAll(".", "●"), W / 2f, H * 0.30f, tp);
        String[] keys = {"1","2","3","4","5","6","7","8","9","","0","⌫"};
        float top = H * 0.42f, cw = W / 3f, ch = 140f;
        for (int i = 0; i < 12; i++) {
            float x = (i % 3) * cw + cw / 2f;
            float y = top + (i / 3) * ch + 50f;
            if (!keys[i].isEmpty()) {
                tp.setTextSize(56f);
                c.drawText(keys[i], x, y, tp);
                numBtns.add(new float[]{x - cw / 2f, y - 70f, x + cw / 2f, y + 40f, i});
            }
        }
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private void drawMedia(Canvas c, int kind, float cx, float cy, float s) {
        float hh = s / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        Path path = new Path();
        if (kind == 1) {
            path.moveTo(cx - hh * 0.55f, cy - hh); path.lineTo(cx + hh * 0.85f, cy); path.lineTo(cx - hh * 0.55f, cy + hh); path.close();
            c.drawPath(path, p);
        } else if (kind == 2) {
            c.drawRect(cx - hh * 0.62f, cy - hh, cx - hh * 0.18f, cy + hh, p);
            c.drawRect(cx + hh * 0.18f, cy - hh, cx + hh * 0.62f, cy + hh, p);
        } else if (kind == 0) {
            c.drawRect(cx - hh * 0.85f, cy - hh, cx - hh * 0.60f, cy + hh, p);
            path.moveTo(cx + hh * 0.75f, cy - hh); path.lineTo(cx - hh * 0.40f, cy); path.lineTo(cx + hh * 0.75f, cy + hh); path.close();
            c.drawPath(path, p);
        } else {
            path.moveTo(cx - hh * 0.75f, cy - hh); path.lineTo(cx + hh * 0.40f, cy); path.lineTo(cx - hh * 0.75f, cy + hh); path.close();
            c.drawPath(path, p);
            c.drawRect(cx + hh * 0.60f, cy - hh, cx + hh * 0.85f, cy + hh, p);
        }
    }

    private void drawWifi(Canvas c, float cx, float cy) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(6.5f);
        float base = cy + 10f;
        float[] radii = {39f, 29f, 18f};
        for (int i = 0; i < 3; i++) {
            p.setColor(0xFFFFFFFF);
            r.set(cx - radii[i], base - radii[i], cx + radii[i], base + radii[i]);
            c.drawArc(r, 180f, 90f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - 4f, base - 5.5f, 5f, p);
    }

    private String ell(String s, Paint pt, float max) {
        if (pt.measureText(s) <= max) return s;
        while (s.length() > 1 && pt.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    private String str(CharSequence cs) { return cs == null ? "" : cs.toString(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float s = Math.min(getWidth() / 1280f, getHeight() / 2772f);
        float x = e.getX() / s, y = e.getY() / s;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downY = y;
            if (lockAnim != null && lockAnim.isRunning()) lockAnim.cancel();
            if (showPinPad) {
                for (float[] b : numBtns) {
                    if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) {
                        int i = (int) b[4];
                        if (i == 11) { if (entered.length() > 0) entered = entered.substring(0, entered.length() - 1); }
                        else if (i != 9) {
                            entered += (i == 10 ? "0" : String.valueOf(i + 1));
                            if (entered.length() >= pin.length()) {
                                if (entered.equals(pin)) { if (cb != null) cb.onUnlock(); }
                                else entered = "";
                            }
                        }
                        invalidate();
                        return true;
                    }
                }
                return true;
            }
            for (float[] b : mediaBtns) {
                if (x >= b[0] && x <= b[2] && y >= b[1] && y <= b[3]) {
                    if (cb != null) cb.onMedia((int) b[4]);
                    return true;
                }
            }
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_MOVE) {
            if (!showPinPad && downY >= 0) {
                float d = y - downY;
                offsetY = Math.min(0f, Math.max(-getHeight(), d));
                invalidate();
            }
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (!showPinPad && downY >= 0) {
                if (-offsetY > getHeight() * 0.18f) {
                    if (hasPin()) {
                        offsetY = 0f;
                        showPinPad = true;
                        invalidate();
                    } else {
                        animateLock(-getHeight(), true);
                    }
                } else {
                    animateLock(0f, false);
                }
            }
            downY = -1;
            return true;
        }
        return true;
    }
}
