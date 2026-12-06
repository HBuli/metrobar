package com.hbuli.metrobar;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ReplyActivity extends Activity {

    public static PendingIntent target;
    public static RemoteInput[] inputs;
    public static String hint = "回复";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = (int) (getResources().getDisplayMetrics().density * 18);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1A1A1A);
        root.setPadding(pad, pad, pad, pad);

        TextView tv = new TextView(this);
        tv.setText(hint);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16);
        root.addView(tv);

        final EditText et = new EditText(this);
        et.setHint("输入内容");
        et.setHintTextColor(0xFF888888);
        et.setTextColor(Color.WHITE);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        et.setMinLines(2);
        et.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = pad / 2;
        root.addView(et, lp);

        Button send = new Button(this);
        send.setText("发送");
        send.setTextColor(Color.WHITE);
        send.setBackgroundColor(0xFF203BA8);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = pad / 2;
        root.addView(send, lp2);

        send.setOnClickListener(new android.view.View.OnClickListener() {
            public void onClick(android.view.View v) {
                String text = et.getText().toString();
                if (text.isEmpty()) { finish(); return; }
                try {
                    Intent i = new Intent();
                    Bundle results = new Bundle();
                    for (RemoteInput ri : inputs) results.putCharSequence(ri.getResultKey(), text);
                    RemoteInput.addResultsToIntent(inputs, i, results);
                    target.send(ReplyActivity.this, 0, i);
                } catch (Throwable ignored) {}
                finish();
            }
        });

        setContentView(root);
        et.requestFocus();
    }
}
