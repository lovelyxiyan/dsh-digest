package com.dsh.digest;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.PowerManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private Config s;
    private TextView status;
    private TextView result;
    private Button timeBtn;

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.parseColor("#8FA3B5"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setPadding(0, dp(14), 0, dp(4));
        return t;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        s = Config.load(this);
        Notifier.channels(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0F1419"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("每日总结");
        title.setTextColor(Color.parseColor("#EAF0F6"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("到点读一次小米运动健康和屏幕使用时长，交给模型写一句话，推到通知栏。点开就是这里。");
        sub.setTextColor(Color.parseColor("#8FA3B5"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        sub.setPadding(0, dp(6), 0, dp(2));
        root.addView(sub);

        TextView ver = new TextView(this);
        ver.setTextColor(Color.parseColor("#5E7285"));
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        ver.setText("v" + versionName());
        root.addView(ver);

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#B9C6D2"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        status.setPadding(0, dp(10), 0, dp(6));
        root.addView(status);

        root.addView(label("提醒时间"));
        timeBtn = new Button(this);
        timeBtn.setAllCaps(false);
        timeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] hm = s.time.split(":");
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker view, int h, int m) {
                        s.time = String.format(Locale.US, "%02d:%02d", h, m);
                        timeBtn.setText("每天 " + s.time + "（点这里改）");
                        saveAndSchedule();
                    }
                }, Integer.parseInt(hm[0]), Integer.parseInt(hm[1]), true).show();
            }
        });
        root.addView(timeBtn);

        root.addView(label("API Key（DeepSeek 或任何 OpenAI 兼容接口）"));
        final EditText key = new EditText(this);
        key.setText(s.apiKey);
        key.setHint("sk-...");
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setTextColor(Color.parseColor("#EAF0F6"));
        key.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        root.addView(key);

        root.addView(label("模型"));
        final EditText model = new EditText(this);
        model.setText(s.model);
        model.setSingleLine(true);
        model.setTextColor(Color.parseColor("#EAF0F6"));
        model.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        root.addView(model);

        root.addView(label("说话风格"));
        final RadioGroup toneGroup = new RadioGroup(this);
        toneGroup.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton rn = new RadioButton(this);
        rn.setText("正常");
        rn.setTextColor(Color.parseColor("#D5DEE7"));
        rn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        rn.setId(View.generateViewId());
        final RadioButton rs = new RadioButton(this);
        rs.setText("毒舌一点");
        rs.setTextColor(Color.parseColor("#D5DEE7"));
        rs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        rs.setId(View.generateViewId());
        toneGroup.addView(rn);
        toneGroup.addView(rs);
        toneGroup.check("spicy".equals(s.tone) ? rs.getId() : rn.getId());
        toneGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                s.tone = checkedId == rs.getId() ? "spicy" : "normal";
                s.save(MainActivity.this);
            }
        });
        root.addView(toneGroup);

        root.addView(label("接口地址"));
        final EditText base = new EditText(this);
        base.setText(s.baseUrl);
        base.setSingleLine(true);
        base.setTextColor(Color.parseColor("#EAF0F6"));
        base.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        root.addView(base);

        Button save = new Button(this);
        save.setAllCaps(false);
        save.setText("保存并排程");
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                s.apiKey = key.getText().toString().trim();
                s.model = model.getText().toString().trim();
                s.baseUrl = base.getText().toString().trim();
                saveAndSchedule();
                Toast.makeText(MainActivity.this, "存了，下次 " + Scheduler.nextText(MainActivity.this), Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(save);

        final CheckBox wakeHealth = new CheckBox(this);
        wakeHealth.setText("每天 " + s.wakeTime + " 唤起小米运动健康同步一次");
        wakeHealth.setTextColor(Color.parseColor("#D5DEE7"));
        wakeHealth.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        wakeHealth.setChecked(s.wakeHealth);
        wakeHealth.setPadding(dp(4), dp(8), 0, dp(4));
        wakeHealth.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton v, boolean checked) {
                s.wakeHealth = checked;
                s.save(MainActivity.this);
                Scheduler.scheduleWake(MainActivity.this);
            }
        });
        root.addView(wakeHealth);

        final CheckBox autoPop = new CheckBox(this);
        autoPop.setText("生成后直接弹悬浮窗（不用点通知）");
        autoPop.setTextColor(Color.parseColor("#D5DEE7"));
        autoPop.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        autoPop.setChecked(s.autoPop);
        autoPop.setPadding(dp(4), dp(8), 0, dp(4));
        autoPop.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton v, boolean checked) {
                s.autoPop = checked;
                s.save(MainActivity.this);
            }
        });
        root.addView(autoPop);

        Button usage = new Button(this);
        usage.setAllCaps(false);
        usage.setText("授权读取使用时长");
        usage.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    Toast.makeText(MainActivity.this, "在列表里找到「DSH 每日总结」并允许", Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "打不开这个设置页", Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(usage);

        Button now = new Button(this);
        now.setAllCaps(false);
        now.setText("现在生成一次（测试）");
        now.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, DigestService.class);
                i.putExtra("source", "手动");
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                else startService(i);
                Toast.makeText(MainActivity.this, "跑起来了，十来秒后看通知", Toast.LENGTH_SHORT).show();
                status.postDelayed(new Runnable() { public void run() { refresh(); } }, 3000);
            }
        });
        root.addView(now);

        Button overlayBtn = new Button(this);
        overlayBtn.setAllCaps(false);
        overlayBtn.setText("允许悬浮窗");
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askOverlay(); }
        });
        root.addView(overlayBtn);

        Button tryOverlay = new Button(this);
        tryOverlay.setAllCaps(false);
        tryOverlay.setText("预览悬浮窗");
        tryOverlay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String text = Config.sp(MainActivity.this).getString("lastText", "");
                if (text.isEmpty()) text = "这是悬浮窗的效果。它盖在当前界面上，不跳 App。";
                Overlay.show(MainActivity.this, text);
            }
        });
        root.addView(tryOverlay);

        Button grab = new Button(this);
        grab.setAllCaps(false);
        grab.setText("重启小米运动健康（重新挂钩子）");
        grab.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { restartMiHealth(); }
        });
        root.addView(grab);

        Button export = new Button(this);
        export.setAllCaps(false);
        export.setText("导出日志");
        export.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { exportLog(); }
        });
        root.addView(export);

        root.addView(label("最近一次"));
        result = new TextView(this);
        result.setTextColor(Color.parseColor("#EAF0F6"));
        result.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        result.setPadding(0, dp(4), 0, dp(8));
        result.setTextIsSelectable(true);
        root.addView(result);

        setContentView(scroll);
        timeBtn.setText("每天 " + s.time + "（点这里改）");
        refresh();
        if (!Config.sp(this).getBoolean("onboarded", false)) {
            timeBtn.post(new Runnable() { public void run() { showOnboard(); } });
        }
    }

    private String versionName() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName + " (" + pi.versionCode + ")";
        } catch (Throwable t) {
            return "?";
        }
    }

    private boolean batteryExempt() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    /** 结束小米运动健康的进程再拉起来，让 hook 重新注入。 */
    private void restartMiHealth() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) am.killBackgroundProcesses("com.mi.health");
            Toast.makeText(this, "已让系统结束它的后台进程", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Logs.add("结束小米运动健康失败：" + t);
        }
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            public void run() {
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage("com.mi.health");
                    if (i != null) {
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } else {
                        Toast.makeText(MainActivity.this, "没找到小米运动健康", Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "打不开，去最近任务里手动划掉它", Toast.LENGTH_LONG).show();
                }
            }
        }, 1200L);
    }

    private void askOverlay() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开悬浮窗设置页", Toast.LENGTH_LONG).show();
        }
    }

    private void askBattery() {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "打不开，去设置里手动找「电池 - 应用省电策略」", Toast.LENGTH_LONG).show();
        }
    }

    private void askAutostart() {
        String[][] cands = new String[][]{
                {"com.miui.permcenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
        };
        for (String[] c : cands) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Throwable ignored) {}
        }
        Toast.makeText(this, "没找到自启动设置页，去 应用信息 → 自启动 手动开", Toast.LENGTH_LONG).show();
    }

    /** 第一次进来：把要在后台活下去的几件事一次说清。 */
    private void showOnboard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));

        TextView t = new TextView(this);
        t.setText("它要靠系统闹钟在后台把自己叫起来。下面三样放行之后，划掉任务卡也不会漏：\n\n"
                + "1. 使用情况访问：用来算今天各 App 用了多久\n"
                + "2. 电池优化豁免：不然系统会拖着不跑\n"
                + "3. 自启动：HyperOS 会把划掉的 App 冻住\n"
                + "4. 悬浮窗：总结不跳 App，直接盖在屏幕上");
        t.setTextColor(Color.parseColor("#D5DEE7"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(0, 0, 0, dp(12));
        box.addView(t);

        Button b1 = new Button(this);
        b1.setAllCaps(false);
        b1.setText("① 允许读取使用时长");
        b1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Throwable ignored) {}
            }
        });
        box.addView(b1);

        Button b2 = new Button(this);
        b2.setAllCaps(false);
        b2.setText("② 关掉电池优化");
        b2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askBattery(); }
        });
        box.addView(b2);

        Button b3 = new Button(this);
        b3.setAllCaps(false);
        b3.setText("③ 打开自启动设置");
        b3.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askAutostart(); }
        });
        box.addView(b3);

        Button b4 = new Button(this);
        b4.setAllCaps(false);
        b4.setText("④ 允许悬浮窗（总结直接盖在屏幕上）");
        b4.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askOverlay(); }
        });
        box.addView(b4);

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("先给后台放行")
                .setView(box)
                .setPositiveButton("好了", null)
                .setNegativeButton("稍后再说", null)
                .create();
        dlg.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
            public void onShow(android.content.DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Config.sp(MainActivity.this).edit().putBoolean("onboarded", true).apply();
                        dlg.dismiss();
                        refresh();
                    }
                });
                dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Config.sp(MainActivity.this).edit().putBoolean("onboarded", true).apply();
                        dlg.dismiss();
                    }
                });
            }
        });
        dlg.show();
    }

    private void saveAndSchedule() {
        s.save(this);
        if (s.enabled) Scheduler.scheduleNext(this);
        Scheduler.scheduleWake(this);
        refresh();
    }

    private boolean usageGranted() {
        try {
            AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    private void refresh() {
        StringBuilder sb = new StringBuilder();
        sb.append("下次提醒：").append(Scheduler.nextText(this)).append('\n');
        sb.append("使用时长权限：").append(usageGranted() ? "已开" : "没开（要去系统设置里开）").append('\n');
        sb.append("电池优化豁免：").append(batteryExempt() ? "已放行" : "没放行（会被省电策略掐）").append('\n');
        sb.append("日志：").append(Logs.size(this) / 1024).append(" KB（超过 64 KB 自动只留最近一半）").append('\n');
        sb.append("悬浮窗权限：").append(Overlay.canShow(this) ? "已开" : "没开（总结弹不出来）").append('\n');
        JSONObject h = Health.today(this);
        if (h == null) {
            sb.append("身体数据：还没抓到（打开一次小米运动健康）");
        } else {
            long at = h.optLong("at", 0);
            String when = at > 0 ? new SimpleDateFormat("HH:mm", Locale.US).format(new Date(at)) : "?";
            sb.append("身体数据：").append(h.optInt("steps")).append(" 步 · 睡 ")
              .append(h.optInt("sleepMin") / 60).append(" 小时 ").append(h.optInt("sleepMin") % 60).append(" 分")
              .append(" · 更新于 ").append(when);
        }
        status.setText(sb.toString());

        long at = Config.sp(this).getLong("lastAt", 0);
        String text = Config.sp(this).getString("lastText", "");
        if (at > 0) {
            String when = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(at));
            result.setText("（" + when + "）\n" + text);
        } else {
            result.setText("还没生成过。");
        }
    }

    private void exportLog() {
        StringBuilder body = new StringBuilder();
        body.append("# DSH 每日总结 导出 ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append("\n\n");
        body.append("## 设置\n时间=").append(s.time)
                .append("\n模型=").append(s.model)
                .append("\n接口=").append(s.baseUrl)
                .append("\n使用时长权限=").append(usageGranted() ? "已开" : "没开")
                .append("\nAPI Key=").append(s.apiKey.isEmpty() ? "(空)" : "已填 " + s.apiKey.length() + " 位")
                .append("\n\n## 最近一次\n").append(Config.sp(this).getString("lastText", "(还没生成)"))
                .append("\n\n## 最近一次数据\n").append(Config.sp(this).getString("lastData", "(没有)"))
                .append("\n\n## 日志\n").append(Logs.text());
        String name = "dsh-digest-" + new SimpleDateFormat("MMdd-HHmm", Locale.US).format(new Date()) + ".txt";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DSH-Go");
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(body.toString().getBytes("UTF-8"));
                os.close();
                Toast.makeText(this, "已导出到 下载/DSH-Go/" + name, Toast.LENGTH_LONG).show();
            } else {
                java.io.File f = new java.io.File(getExternalFilesDir(null), name);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(body.toString().getBytes("UTF-8"));
                fos.close();
                Toast.makeText(this, "已导出到 " + f.getAbsolutePath(), Toast.LENGTH_LONG).show();
            }
        } catch (Throwable t) {
            Toast.makeText(this, "导出失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
