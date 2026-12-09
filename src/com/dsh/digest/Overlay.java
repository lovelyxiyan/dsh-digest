package com.dsh.digest;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 不跳 App，直接盖在别的界面上的那张总结卡片。 */
public final class Overlay {
    private static View shown;
    private static WindowManager wm;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable AUTO_HIDE = new Runnable() {
        public void run() { hide(); }
    };

    public static boolean canShow(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 23) return Settings.canDrawOverlays(c);
        } catch (Throwable ignored) {}
        return false;
    }

    public static void hide() {
        MAIN.removeCallbacks(AUTO_HIDE);
        final View v = shown;
        final WindowManager w = wm;
        shown = null;
        wm = null;
        if (v == null || w == null) return;
        try { w.removeView(v); } catch (Throwable ignored) {}
    }

    public static void show(final Context ctx, final String text) {
        if (!canShow(ctx)) {
            Logs.add("没有悬浮窗权限，弹不出来");
            return;
        }
        MAIN.post(new Runnable() {
            public void run() {
                hide();
                final Context c = ctx.getApplicationContext();
                float d = c.getResources().getDisplayMetrics().density;
                int dp = (int) (c.getResources().getDisplayMetrics().density);

                LinearLayout card = new LinearLayout(c);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding((int) (22 * d), (int) (18 * d), (int) (22 * d), (int) (14 * d));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.parseColor("#F2121A22"));
                bg.setCornerRadius(22 * d);
                bg.setStroke(Math.max(1, (int) d), Color.parseColor("#33414F"));
                card.setBackground(bg);
                card.setElevation(12 * d);

                TextView head = new TextView(c);
                head.setText("今日总结");
                head.setTextColor(Color.parseColor("#9FB6C9"));
                head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                card.addView(head);

                TextView body = new TextView(c);
                body.setText(text == null ? "" : text);
                body.setTextColor(Color.parseColor("#EDF3F8"));
                body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                body.setLineSpacing(6 * d, 1f);
                body.setPadding(0, (int) (10 * d), 0, (int) (12 * d));
                card.addView(body);

                Button close = new Button(c);
                close.setText("知道了");
                close.setAllCaps(false);
                close.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { hide(); }
                });
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                bp.gravity = Gravity.END;
                card.addView(close, bp);

                WindowManager w = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
                if (w == null) return;
                int type = Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE;
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        type,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP;
                lp.y = (int) (72 * d);
                lp.horizontalMargin = 0.06f;
                try {
                    w.addView(card, lp);
                    shown = card;
                    wm = w;
                    MAIN.postDelayed(AUTO_HIDE, 45_000L);
                } catch (Throwable t) {
                    Logs.add("弹悬浮窗失败：" + t);
                }
            }
        });
    }
}
