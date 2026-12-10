package com.dsh.digest;

import android.content.Context;
import android.content.SharedPreferences;

/** 设置都在这里，SharedPreferences 一份。 */
public final class Config {
    private static final String NAME = "digest";

    public String time = "22:30";
    public String apiKey = "";
    public String model = "deepseek-chat";
    public String baseUrl = "https://api.deepseek.com";
    public boolean enabled = true;
    public boolean autoPop = false;
    public String tone = "normal";
    public boolean wakeHealth = true;
    public String wakeTime = "21:50";

    public static Config load(Context c) {
        SharedPreferences sp = c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        Config s = new Config();
        s.time = sp.getString("time", "22:30");
        s.apiKey = sp.getString("apiKey", "");
        s.model = sp.getString("model", "deepseek-chat");
        s.baseUrl = sp.getString("baseUrl", "https://api.deepseek.com");
        s.enabled = sp.getBoolean("enabled", true);
        s.autoPop = sp.getBoolean("autoPop", false);
        s.tone = sp.getString("tone", "normal");
        s.wakeHealth = sp.getBoolean("wakeHealth", true);
        s.wakeTime = sp.getString("wakeTime", "21:50");
        return s;
    }

    public void save(Context c) {
        c.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
                .putString("time", time)
                .putString("apiKey", apiKey)
                .putString("model", model)
                .putString("baseUrl", baseUrl)
                .putBoolean("enabled", enabled)
                .putBoolean("autoPop", autoPop)
                .putString("tone", tone)
                .putBoolean("wakeHealth", wakeHealth)
                .putString("wakeTime", wakeTime)
                .apply();
    }

    /** 最近 30 天的数字，JSON 数组字符串。 */
    public static String historyJson(Context c) {
        return sp(c).getString("history", "[]");
    }

    public static void setHistoryJson(Context c, String json) {
        sp(c).edit().putString("history", json).apply();
    }

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
}
