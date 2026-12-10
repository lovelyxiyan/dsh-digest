package com.dsh.digest;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 小米运动健康页面文字 -> 数字。hook 那边只负责把页面文字发过来。 */
public final class Health {
    public static String dayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static int indexOf(List<String> lines, String kw) {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).contains(kw)) return i;
        return -1;
    }

    private static Integer numberAfter(List<String> ls, String kw) {
        int i = indexOf(ls, kw);
        if (i < 0) return null;
        for (int j = i; j < Math.min(ls.size(), i + 5); j++) {
            String s = ls.get(j).trim().replace(",", "");
            if (s.matches("^[0-9]{1,6}$")) return Integer.parseInt(s);
        }
        return null;
    }

    /** "5小时58分钟" / "23分钟" -> 分钟 */
    private static Integer minutesOf(String s) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(\\d+)\\s*小时\\s*(\\d+)\\s*分|(\\d+)\\s*分钟").matcher(s);
            if (!m.find()) return null;
            if (m.group(1) != null) return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
            return Integer.parseInt(m.group(3));
        } catch (Throwable t) {
            return null;
        }
    }

    public static JSONObject parse(List<String> ls) {
        JSONObject o = new JSONObject();
        try {
            Integer steps = numberAfter(ls, "步数");
            if (steps == null) return null;
            o.put("steps", (int) steps);
            Integer cal = numberAfter(ls, "卡路里");
            if (cal != null) o.put("calorie", (int) cal);
            Integer act = numberAfter(ls, "活动时长");
            if (act != null) o.put("activeMin", (int) act);
            int si = indexOf(ls, "睡眠");
            if (si >= 0) {
                for (int j = si; j < Math.min(ls.size(), si + 6); j++) {
                    Integer min = minutesOf(ls.get(j));
                    if (min != null) { o.put("sleepMin", (int) min); break; }
                }
                for (int j = si; j < Math.min(ls.size(), si + 6); j++) {
                    if (ls.get(j).contains("睡眠质量")) { o.put("sleepQuality", ls.get(j).trim()); break; }
                }
            }
            Integer hr = numberAfter(ls, "心率");
            if (hr != null && hr < 250) o.put("hr", (int) hr);
            Integer spo2 = numberAfter(ls, "血氧");
            if (spo2 != null) o.put("spo2", (int) spo2);
            Integer stress = numberAfter(ls, "压力");
            if (stress != null) o.put("stress", (int) stress);
            o.put("day", dayKey());
            o.put("at", System.currentTimeMillis());
            return o;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void store(Context c, JSONObject o) {
        try {
            JSONObject old = today(c);
            if (old != null) {
                for (String k : new String[]{"sleepMin", "sleepQuality", "hr", "spo2", "stress", "calorie", "activeMin", "sleepStart", "sleepEnd"}) {
                    if (!o.has(k) && old.has(k)) o.put(k, old.get(k));
                }
            }
        } catch (Throwable ignored) {}
        SharedPreferences.Editor e = Config.sp(c).edit();
        e.putString("health", o.toString()).apply();
        Logs.add("健康数据更新 " + o.toString());
    }

    /** 当天的健康数据，没有或不是今天就返回 null。 */
    public static JSONObject today(Context c) {
        try {
            String raw = Config.sp(c).getString("health", "");
            if (TextUtils.isEmpty(raw)) return null;
            JSONObject o = new JSONObject(raw);
            if (!dayKey().equals(o.optString("day"))) return null;
            return o;
        } catch (Throwable t) {
            return null;
        }
    }
}
