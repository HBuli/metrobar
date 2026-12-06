package com.hbuli.metrobar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

public class MainActivity extends Activity {

    private SharedPreferences sp;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("metrobar", 0);
        build();
    }

    private LinearLayout section(String title) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setPadding(0, dp(28), 0, dp(8));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(19);
        t.setTextColor(0xFF4F7CFF);
        t.setPadding(0, 0, 0, dp(10));
        s.addView(t);
        return s;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setTextColor(0xFFFFFFFF);
        t.setPadding(0, dp(10), 0, dp(6));
        return t;
    }

    private Switch toggle(String key, String text, boolean def) {
        Switch sw = new Switch(this);
        sw.setText(text);
        sw.setTextColor(0xFFFFFFFF);
        sw.setTextSize(16);
        sw.setChecked(sp.getBoolean(key, def));
        try {
            if (sw.getThumbDrawable() != null) sw.getThumbDrawable().setColorFilter(0xFFFFFFFF, android.graphics.PorterDuff.Mode.SRC_IN);
            if (sw.getTrackDrawable() != null) sw.getTrackDrawable().setColorFilter(0xFF4F7CFF, android.graphics.PorterDuff.Mode.SRC_IN);
        } catch (Throwable ignored) {}
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton btn, boolean v) {
                sp.edit().putBoolean(key, v).apply();
                StatusBarService.refresh();
            }
        });
        return sw;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void build() {
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF000000);
        root.setPadding(dp(24), dp(70), dp(24), dp(40));
        sv.addView(root);

        // ---------- 状态栏 ----------
        root.addView(section("状态栏"));
        root.addView(label("图标水平间距：" + sp.getInt("bar_gap", 30) + " px"));
        SeekBar gap = new SeekBar(this);
        gap.setMax(80);
        gap.setProgress(Math.max(0, sp.getInt("bar_gap", 30) - 10));
        gap.getProgressDrawable().setColorFilter(0xFF4F7CFF, android.graphics.PorterDuff.Mode.SRC_IN);
        if (gap.getThumb() != null) gap.getThumb().setColorFilter(0xFFFFFFFF, android.graphics.PorterDuff.Mode.SRC_IN);
        gap.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                int real = v + 10;
                sp.edit().putInt("bar_gap", real).apply();
                ((TextView) root.getChildAt(1)).setText("图标水平间距：" + real + " px");
                StatusBarService.refresh();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(gap);

        root.addView(toggle("show_wifi", "显示 Wi-Fi 图标", true));
        root.addView(toggle("show_sig", "显示飞行/信号图标", true));
        root.addView(toggle("show_batt", "显示电量", true));
        root.addView(toggle("show_time", "显示时间", true));

        // ---------- 通知中心 ----------
        root.addView(section("通知中心"));
        root.addView(toggle("panel_enabled", "允许下拉打开通知中心", true));

        // ---------- 锁屏 ----------
        root.addView(section("锁屏"));
        root.addView(toggle("lock_enabled", "启用 MetroBar 锁屏", true));
        root.addView(label("锁屏出现延迟：" + sp.getInt("lock_delay", 2) + " 秒"));
        SeekBar delay = new SeekBar(this);
        delay.setMax(8);
        delay.setProgress(Math.max(0, sp.getInt("lock_delay", 2) - 1));
        delay.getProgressDrawable().setColorFilter(0xFF4F7CFF, android.graphics.PorterDuff.Mode.SRC_IN);
        if (delay.getThumb() != null) delay.getThumb().setColorFilter(0xFFFFFFFF, android.graphics.PorterDuff.Mode.SRC_IN);
        delay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                sp.edit().putInt("lock_delay", v + 1).apply();
                ((TextView) root.getChildAt(root.getChildCount() - 2)).setText("锁屏出现延迟：" + (v + 1) + " 秒");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(delay);

        Button wp = new Button(this);
        wp.setText("选择锁屏壁纸");
        wp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("image/*");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                startActivityForResult(i, 1001);
            }
        });
        root.addView(wp);

        Button clearWp = new Button(this);
        clearWp.setText("清除锁屏壁纸（纯色）");
        clearWp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                sp.edit().remove("lock_wallpaper").apply();
                Toast.makeText(MainActivity.this, "已清除", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(clearWp);

        Button pin = new Button(this);
        pin.setText(sp.getString("pin", "").isEmpty() ? "设置锁屏 PIN" : "修改/清除锁屏 PIN");
        pin.setOnClickListener(new View.OnClickListener() {
            public void onClick(final View v) {
                final EditText et = new EditText(MainActivity.this);
                et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
                et.setHint("4-8 位数字，留空=取消 PIN");
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("锁屏 PIN")
                        .setView(et)
                        .setPositiveButton("保存", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                String s2 = et.getText().toString().trim();
                                sp.edit().putString("pin", s2).apply();
                                Toast.makeText(MainActivity.this, s2.isEmpty() ? "已取消 PIN" : "PIN 已保存", Toast.LENGTH_SHORT).show();
                                ((Button) v).setText(s2.isEmpty() ? "设置锁屏 PIN" : "修改/清除锁屏 PIN");
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });
        root.addView(pin);

        // ---------- 服务 ----------
        root.addView(section("服务"));
        Button grant = new Button(this);
        grant.setText("授予悬浮窗权限");
        grant.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        root.addView(grant);

        Button start = new Button(this);
        start.setText("启动状态栏 + 锁屏");
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "请先授予悬浮窗权限", Toast.LENGTH_LONG).show();
                    return;
                }
                startForegroundService(new Intent(MainActivity.this, StatusBarService.class));
                startForegroundService(new Intent(MainActivity.this, LockService.class));
                Toast.makeText(MainActivity.this, "已启动", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(start);

        Button stop = new Button(this);
        stop.setText("全部停止");
        stop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, StatusBarService.class));
                stopService(new Intent(MainActivity.this, LockService.class));
                Toast.makeText(MainActivity.this, "已停止", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(stop);

        setContentView(sv);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 1001 && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            sp.edit().putString("lock_wallpaper", u.toString()).apply();
            Toast.makeText(this, "壁纸已设置", Toast.LENGTH_SHORT).show();
        }
    }
}
