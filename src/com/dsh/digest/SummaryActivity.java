package com.dsh.digest;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 点通知弹出来的那块悬浮卡片。 */
public class SummaryActivity extends Activity {
    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String text = getIntent() == null ? null : getIntent().getStringExtra("text");
        if (text == null) text = Config.sp(this).getString("lastText", "");

        Window w = getWindow();
        try { w.setBackgroundDrawableResource(android.R.color.transparent); } catch (Throwable ignored) {}
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = 0.55f;
        w.setAttributes(lp);
        setFinishOnTouchOutside(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(20), dp(22), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#12181F"));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.parseColor("#26303B"));
        card.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("今日总结");
        title.setTextColor(Color.parseColor("#9FB3C6"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        card.addView(title);

        TextView body = new TextView(this);
        body.setText(text);
        body.setTextColor(Color.parseColor("#EAF0F6"));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        body.setLineSpacing(dp(4), 1f);
        body.setPadding(0, dp(10), 0, dp(16));
        card.addView(body);

        Button close = new Button(this);
        close.setText("知道了");
        close.setAllCaps(false);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.END;
        card.addView(close, bp);

        FrameLayout root = new FrameLayout(this);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.CENTER;
        root.addView(card, cp);
        setContentView(root);
    }
}
