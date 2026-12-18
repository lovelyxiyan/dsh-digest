package com.dsh.digest;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 把数据交给模型，拿一段总结回来。走 OpenAI 兼容的 /chat/completions。 */
public final class ApiClient {

    private static final String TONE_HINT_SPICY = "这次换个语气：刻薄、冲、不留情面，像被这堆数据气到的人。"
            + "用短句，多用反问和挖苦，可以带口语脏字（他妈的、真服了你这种），可以笑你自欺欺人。"
            + "别给台阶、别安慰、别写鸡汤。最后一句要像命令，逼你明天做一件具体的事。"
            + "不许攻击外貌、家人、身份，不碰歧视。";

    /** 每次随机抽一个写法，别天天一个模子。 */
    private static final String[] SEEDS = {
            "从一个数字开刀，别先讲道理",
            "用一句反问开场",
            "先损一句，再摆数据",
            "站在旁边看热闹的口气，少用「你」",
            "把建议放在最前面，再解释为什么",
            "先讲这周的趋势，再落到今天",
            "拿昨天的自己当对照，少训人",
            "从一件小事切入（比如某个 App 的分钟数）"
    };

    private static final java.util.Random RND = new java.util.Random();

    private static final String SYSTEM = "你是手机上的助手，帮用户写一条「今日总结」。"
            + "中文，口语，第二人称。必须把数据里的具体数字说出来，数据里没有的别编。"
            + "按这四块写，中间自然衔接，不要标题、不要列表、不用 markdown："
            + "① 今天怎么样：步数、睡眠、屏幕时长，跟昨天比是多了还是少了；"
            + "② 今晚几点睡：按他最近的入睡时间给个具体点位，说清为什么；"
            + "③ 明天一件事：具体到能照做；"
            + "④ 这周的趋势：近七天跟上周比，好还是差，一句话。"
            + "长度 150~300 字，写得像人说话。emoji 最多 1 个。"
            + "每次换一种开头和句式，别套用固定口头禅。";

    private static String hm(int min) {
        return min >= 60 ? (min / 60) + " 小时 " + (min % 60) + " 分" : min + " 分";
    }

    /** 把 JSON 数据翻成人话，模型照着说数字就行。 */
    private static String brief(JSONObject data, String extra) {
        StringBuilder sb = new StringBuilder();
        JSONObject h = data.optJSONObject("health");
        JSONObject u = data.optJSONObject("usage");
        boolean any = false;
        if (h != null) {
            if (h.has("steps") && h.optInt("steps") > 0) { sb.append("身体数据：").append(h.optInt("steps")).append(" 步"); any = true; }
            if (h.has("sleepMin") && h.optInt("sleepMin") > 0) {
                sb.append(any ? "，" : "身体数据：").append("睡了 ").append(hm(h.optInt("sleepMin")));
                any = true;
            }
            if (h.has("hr") && h.optInt("hr") > 0) sb.append("，心率 ").append(h.optInt("hr"));
            if (h.has("spo2") && h.optInt("spo2") > 0) sb.append("，血氧 ").append(h.optInt("spo2")).append("%");
            if (any) sb.append("。\n");
        }
        if (!any) sb.append("身体数据：今天还没采到（小米运动健康没被唤起过）。\n");
        if (extra != null && extra.length() > 0) sb.append(extra);
        if (u != null && u.has("screenMin") && u.optInt("screenMin") > 0) {
            sb.append("屏幕使用：").append(hm(u.optInt("screenMin")));
            JSONArray apps = u.optJSONArray("apps");
            if (apps != null && apps.length() > 0) {
                sb.append("，花时间最多的是 ");
                for (int i = 0; i < Math.min(3, apps.length()); i++) {
                    JSONObject a = apps.optJSONObject(i);
                    if (i > 0) sb.append("、");
                    sb.append(a.optString("name")).append(" ").append(a.optInt("min")).append(" 分钟");
                }
            }
            sb.append("。\n");
        }
        return sb.toString();
    }

    public static String generate(Config s, JSONObject data, String extra, String lastText) throws Exception {
        if (s.apiKey == null || s.apiKey.trim().isEmpty()) throw new Exception("还没填 API Key");
        String base = s.baseUrl == null || s.baseUrl.trim().isEmpty() ? "https://api.deepseek.com" : s.baseUrl.trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        URL url = new URL(base + "/chat/completions");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(90000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + s.apiKey.trim());

        JSONObject body = new JSONObject();
        body.put("model", s.model == null || s.model.trim().isEmpty() ? "deepseek-chat" : s.model.trim());
        body.put("max_tokens", 500);
        JSONArray messages = new JSONArray();
        JSONObject sys = new JSONObject();
        sys.put("role", "system");
        String system = SYSTEM + ("spicy".equals(s.tone) ? TONE_HINT_SPICY : "");
        sys.put("content", system);
        messages.put(sys);
        JSONObject user = new JSONObject();
        user.put("role", "user");
        StringBuilder ut = new StringBuilder();
        ut.append("今天的实际情况：\n").append(brief(data, extra));
        if (lastText != null && lastText.trim().length() > 0) {
            ut.append("\n上一次的总结（这次换个说法，别复用它的开头、句式和口头禅）：\n")
              .append(lastText.trim().length() > 400 ? lastText.trim().substring(0, 400) : lastText.trim()).append("\n");
        }
        ut.append("\n今天的写法：").append(SEEDS[RND.nextInt(SEEDS.length)]).append("\n按四块写今天的总结。");
        user.put("content", ut.toString());
        messages.put(user);
        body.put("messages", messages);

        OutputStream os = conn.getOutputStream();
        os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        os.close();

        int code = conn.getResponseCode();
        StringBuilder sb = new StringBuilder();
        BufferedReader br = new BufferedReader(new InputStreamReader(
                code >= 400 ? conn.getErrorStream() : conn.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        if (code >= 400) throw new Exception("HTTP " + code + " " + sb.toString().substring(0, Math.min(120, sb.length())));

        JSONObject resp = new JSONObject(sb.toString());
        String text = resp.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "");
        text = text.trim();
        if (text.isEmpty()) throw new Exception("模型没给内容");
        return text;
    }

    public static String fallback(JSONObject data) {
        JSONObject h = data.optJSONObject("health");
        JSONObject u = data.optJSONObject("usage");
        StringBuilder sb = new StringBuilder();
        if (h != null) {
            if (h.has("steps")) sb.append("今天 ").append(h.optInt("steps")).append(" 步");
            if (h.has("sleepMin")) sb.append(sb.length() > 0 ? "，" : "").append("睡了 ").append(h.optInt("sleepMin") / 60).append(" 小时 ").append(h.optInt("sleepMin") % 60).append(" 分");
        }
        if (u != null && u.has("screenMin")) {
            sb.append(sb.length() > 0 ? "，" : "").append("屏幕 ").append(u.optInt("screenMin") / 60).append(" 小时 ").append(u.optInt("screenMin") % 60).append(" 分");
        }
        if (sb.length() == 0) sb.append("今天的数据还没采到");
        sb.append("。模型这次没接上，先把数字放这儿。");
        return sb.toString();
    }
}
