package com.hbuli.metrobar;

import android.app.PendingIntent;
import android.content.Context;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

public class NotifListener extends NotificationListenerService {

    public static class Item {
        public String key, pkg, appName, title, text, time;
        public int progress = -1, progressMax = 0;
        public android.graphics.Bitmap icon;
        public int color = 0xFF203BA8;
        public List<String> actionTitles = new ArrayList<>();
        public List<PendingIntent> actionIntents = new ArrayList<>();
        public List<android.app.Notification.Action> actions = new ArrayList<>();
    }

    public static final List<Item> ITEMS = new ArrayList<>();
    private static NotifListener INST;

    public static android.media.session.MediaController getMedia() {
        try {
            if (INST == null) return null;
            android.media.session.MediaSessionManager msm =
                    (android.media.session.MediaSessionManager) INST.getSystemService(Context.MEDIA_SESSION_SERVICE);
            java.util.List<android.media.session.MediaController> l =
                    msm.getActiveSessions(new android.content.ComponentName(INST, NotifListener.class));
            for (android.media.session.MediaController m : l) {
                android.media.session.PlaybackState ps = m.getPlaybackState();
                if (ps != null && (ps.getState() == android.media.session.PlaybackState.STATE_PLAYING
                        || ps.getState() == android.media.session.PlaybackState.STATE_PAUSED)) return m;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static void mediaKey(int kind) {
        try {
            int code = kind == 0 ? android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    : kind == 2 ? android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                    : android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            new Thread(new Runnable() {
                public void run() {
                    try {
                        int c = code;
                        java.lang.Process pr = Runtime.getRuntime().exec(new String[]{"su", "-c", "input keyevent " + c});
                        pr.waitFor();
                    } catch (Throwable ignored) {}
                }
            }).start();
        } catch (Throwable ignored) {}
    }

    public static void cancelAll() {
        try {
            android.util.Log.d("MetroBar", "cancelAll inst=" + INST);
            if (INST == null) return;
            java.util.List<Item> copy;
            synchronized (ITEMS) { copy = new java.util.ArrayList<>(ITEMS); }
            for (Item it : copy) {
                android.util.Log.d("MetroBar", "cancel " + it.key);
                INST.cancelNotification(it.key);
            }
        } catch (Throwable ignored) {}
    }

    public static void cancelKey(String key) {
        try { if (INST != null) INST.cancelNotification(key); } catch (Throwable ignored) {}
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) { reload(); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { reload(); }
    @Override public void onListenerConnected() { INST = this; reload(); }

    private void reload() {
        List<Item> list = new ArrayList<>();
        try {
            StatusBarNotification[] all = getActiveNotifications();
            if (all != null) for (StatusBarNotification sbn : all) {
                if (sbn == null || sbn.getNotification() == null) continue;
                if ((sbn.getNotification().flags & android.app.Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                Item it = new Item();
                it.key = sbn.getKey();
                it.pkg = sbn.getPackageName();
                loadApp(it);
                try {
                    java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("H:mm");
                    it.time = f.format(new java.util.Date(sbn.getPostTime()));
                } catch (Throwable ignored) { it.time = ""; }
                android.os.Bundle ex = sbn.getNotification().extras;
                CharSequence t = ex.getCharSequence(android.app.Notification.EXTRA_TITLE);
                try {
                    it.progress = ex.getInt(android.app.Notification.EXTRA_PROGRESS, -1);
                    it.progressMax = ex.getInt(android.app.Notification.EXTRA_PROGRESS_MAX, 0);
                } catch (Throwable ignored) {}
                CharSequence x = ex.getCharSequence(android.app.Notification.EXTRA_TEXT);
                it.title = t == null ? "" : t.toString();
                it.text = x == null ? "" : x.toString();
                android.app.Notification.Action[] acts = sbn.getNotification().actions;
                if (acts != null) for (android.app.Notification.Action a : acts) {
                    if (a == null || a.actionIntent == null) continue;
                    CharSequence tt = a.title;
                    it.actionTitles.add(tt == null ? "操作" : tt.toString());
                    it.actionIntents.add(a.actionIntent);
                    it.actions.add(a);
                }
                list.add(it);
            }
        } catch (Throwable ignored) {}
        synchronized (ITEMS) {
            ITEMS.clear();
            ITEMS.addAll(list);
        }
    }

    private static final java.util.HashMap<String, Object[]> APP_CACHE = new java.util.HashMap<>();

    private void loadApp(Item it) {
        Object[] c = APP_CACHE.get(it.pkg);
        if (c == null) {
            String name = it.pkg;
            android.graphics.Bitmap bmp = null;
            int col = 0xFF203BA8;
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(it.pkg, 0);
                CharSequence lb = pm.getApplicationLabel(ai);
                if (lb != null) name = lb.toString();
                android.graphics.drawable.Drawable d = ai.loadIcon(pm);
                if (d instanceof android.graphics.drawable.AdaptiveIconDrawable) {
                    android.graphics.drawable.Drawable fg = ((android.graphics.drawable.AdaptiveIconDrawable) d).getForeground();
                    if (fg != null) d = fg;
                }
                bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
                d.setBounds(0, 0, 96, 96);
                d.draw(cv);
                col = dominantColor(bmp, col);
                // 保留原始图标（不再丢弃）
            } catch (Throwable t) {
                android.util.Log.e("MetroBar", "icon fail " + it.pkg, t);
            }
            c = new Object[]{name, bmp, col};
            APP_CACHE.put(it.pkg, c);
        }
        it.appName = (String) c[0];
        it.icon = (android.graphics.Bitmap) c[1];
        it.color = (Integer) c[2];
    }

    private static boolean isFlat(android.graphics.Bitmap b) {
        try {
            int w = b.getWidth(), h = b.getHeight();
            java.util.HashSet<Integer> set = new java.util.HashSet<>();
            for (int y = 0; y < h; y += 4) for (int x = 0; x < w; x += 4) {
                int px = b.getPixel(x, y);
                if ((px >>> 24) < 40) continue;
                set.add(px & 0xF0F0F0);
                if (set.size() > 6) return false;
            }
            return true;
        } catch (Throwable t) { return true; }
    }

    private static int dominantColor(android.graphics.Bitmap b, int fallback) {
        try {
            int w = b.getWidth(), h = b.getHeight();
            long r = 0, g = 0, bl = 0, n = 0;
            for (int y = 0; y < h; y += 3) {
                for (int x = 0; x < w; x += 3) {
                    int px = b.getPixel(x, y);
                    if ((px >>> 24) < 200) continue;
                    int rr = (px >> 16) & 0xFF, gg = (px >> 8) & 0xFF, bb = px & 0xFF;
                    if (rr + gg + bb > 700) continue;
                    r += rr; g += gg; bl += bb; n++;
                }
            }
            if (n == 0) return fallback;
            return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (bl / n);
        } catch (Throwable t) { return fallback; }
    }

    public static android.app.RemoteInput[] remoteInputs(Item it, int idx) {
        try {
            android.app.Notification.Action a = it.actions.get(idx);
            return a == null ? null : a.getRemoteInputs();
        } catch (Throwable t) { return null; }
    }

    /** 供面板调用：发送某个通知的动作 */
    public static boolean fire(Item it, int idx) {
        try {
            PendingIntent pi = it.actionIntents.get(idx);
            pi.send();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
