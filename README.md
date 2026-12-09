# DSH 每日总结

一个跑在小米手机上的「每日总结」小工具：每天固定时间，读一遍小米运动健康的身体数据和系统的应用使用时长，交给大模型写成一小段话，推到通知栏，点一下就在当前界面上弹出来。

分两半：

- **一个普通 App**（`com.dsh.digest`）：设置界面、定时任务、读使用时长、调模型、发通知、弹悬浮窗。
- **一个 LSPosed 模块**（同一个 APK）：注入小米运动健康的进程，直接问它自己的数据仓库要步数、睡眠、心率、血氧。

两半在同一个包里，装一次就有。

## 它怎么拿数据

**身体数据**不走读屏。小米运动健康的 Kotlin 数据层是公开接口（`RepositoryManager` → `getRepository` → `getReport(sid, 秒级时间戳)`），模块在它进程里反射调用：

```java
RepositoryManager.Companion.getInstance()
    .getRepository(IStepRepository.class)
    .getReport(null, 当天0点的秒级时间戳)
    // → DailyStepReport.getSteps() / getCalories()
    // → ISleepRepository → AllDaySleepReport.getTotalDuration()/getAvgHr()/getAvgSpo2()/getScore()
```

两个坑记一下：`sid` 传 `null` 就行；时间参数是**秒**不是毫秒，传毫秒会静默返回 `null`。

**使用时长**用系统的 `UsageStatsManager.queryEvents()` 自己配对前台区间，比 `queryAndAggregateUsageStats` 准（后者实测会把所有包算成同一个，且总量虚高）。

## 生成

数据先翻成人话再喂给模型，提示词要求必须说出具体数字，没有的项不许编。默认走 DeepSeek 的 OpenAI 兼容接口，也可以换成任何同协议的地址。

两档语气：正常、毒舌。

## 环境要求

- 小米手机 + 小米运动健康
- LSPosed（要 root）
- 自备 API Key（DeepSeek 或任意 OpenAI 兼容服务）

## 构建

需要 JDK 17、`android.jar`（API 30）、build-tools 里的 `d8.jar`，以及系统的 `aapt` / `zipalign` / `apksigner`。

```bash
AJ=/path/to/android-30/android.jar D8=/path/to/build-tools/lib/d8.jar bash build.sh
```

产物是 `dsh-digest.apk`。图标由 `icon2.py` 用纯 Python 画出来（不依赖 PIL），改颜色/形状直接改那个脚本重跑。

## 用法

1. 安装 APK，桌面会出现「DSH 每日总结」。
2. 打开，按首次引导依次允许：使用情况访问、电池优化豁免、自启动、悬浮窗。
3. LSPosed 里勾选本模块，作用域勾「小米运动健康」，重启手机。
4. 打开一次小米运动健康（让 hook 注进去），之后 App 里就能看到当天的身体数据。
5. 填 API Key、选时间、保存。

HyperOS 上「自启动」和「省电策略 = 无限制」必须开，不然到点不会跑。

## 已知限制

- 身体数据依赖小米运动健康进程活着。手环连着它会自动拉起；进程被彻底杀掉又没被唤醒的那段时间拿不到数。
- 读使用时长需要在系统设置里授予「使用情况访问」权限。
- 小米运动健康改版可能换掉仓库接口，那时要重新对一遍类名。

## 隐私

API Key 只存在本机 App 的 SharedPreferences 里，除了你填的那个接口地址，不发往任何别的地方。日志只写本机，超过 64 KB 自动只留最近一半。

## 撤销

卸载 APK，LSPosed 里取消勾选，重启。这个项目没往系统分区写任何东西。

## License

MIT
