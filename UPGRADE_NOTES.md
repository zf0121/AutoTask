# AutoTask 2.0 升级核对清单

升级日期：2026-12-03。源仓库：https://github.com/zf0121/AutoTask（公开仓库，只读克隆参考，未 push，未索要任何账号密码，代码里无密钥）。
工作目录：`~/workspace/autotask-upgrade/`（源仓库 `/tmp/AutoTask` 未改动）。

## 改了什么文件

| 文件 | 改动 |
|---|---|
| `src/main/java/com/diy/autotask/App.java` | 1136 行 → 约 2600 行，全部升级都在这一个文件（无新依赖） |
| `build.gradle` | versionCode 1→2、versionName 1.0→2.0；AGP 8.5.2、compileSdk/targetSdk 34、minSdk 24 均未动 |
| `src/main/AndroidManifest.xml` | 只新增 `android.permission.VIBRATE`（“震动”命令用）；其余权限未动，未加高危权限 |
| `README.md` | 全文重写（中文）：2.0 新功能、命令表、设置说明、两种编译方法、权限说明、未验证项 |
| `UPGRADE_NOTES.md` | 本文件 |
| 未动 | `settings.gradle`、`.github/workflows/build.yml`、AndroidManifest 其余部分、`src/main/res/`（仍用程序化 UI，未引入 XML 布局/新资源） |

## 新功能清单

### 1. UI 精美化
- 统一样式：深蓝主色 `#1565C0` + 青绿强调色、圆角卡片（GradientDrawable 圆角 18 + 描边）、状态色（运行绿 / 警告橙 / 未开启红）、主按钮蓝底白字、次按钮白底描边、小按钮浅灰圆角。
- 首页：顶部状态卡（无障碍状态 + 下个任务 + 已启用任务数 + 精确闹钟缺权限提示）、三步设置检查清单（①无障碍 ②电池优化 ③自启动，可点跳转）、任务卡片（名称、时间、重复、启用 Switch、下次运行时间、立即执行/编辑/复制/删除），空状态友好提示。
- 编辑页：任务名、时间选择、星期点选、启用开关、“失败后停止”开关、步骤列表卡片（序号、命令名、参数摘要、上移/下移/编辑/删除）、底部「+ 添加步骤」「保存」「测试（10 秒后）」「删除任务」、上次运行记录 + 运行历史区（可刷新、可清空）。

### 2. 步骤编辑器（不用手输命令）
- 「+ 添加步骤」弹出分类列表：屏幕 / 启动 / 点击 / 文字 / 等待 / 系统 / 高级，共 41 个已知命令 + 自定义。
- 选后按命令类型弹参数表单：启动用应用选择器（按中文名排序、去重）；点击/滑动支持像素（540）或百分比（50%）；等待填秒数（支持 0.5）；文字类填文字；重复/如果文字的子命令可用选择器选（模板填入输入框后可再改参数）；打开设置用列表选设置页。
- 「查看 / 编辑原始脚本」入口：高级用户直接改文本，应用时解析回步骤列表；不认识的行保留为「自定义命令」，不丢数据。
- 别名归一化：旧脚本里的“唤醒→亮屏、解锁→上滑解锁、打开→启动、桌面→主页”，编辑时按主命令出表单。

### 3. 新命令（ScriptRunner.exec，全部实现；步骤选择器、Help.COMMANDS、默认脚本均已同步）
- 双击、长按文字、输入文字、清空输入、粘贴、滚动到文字、等待文字消失、如果文字（子命令条件执行）。
- 点击坐标支持百分比（`点击 50% 30%`，按当前屏幕宽高换算）。
- 打开链接、打开设置（无障碍/电池/应用详情/通知/精确闹钟）、停止应用（打开应用详情页手动强停，不假装自动强停）、结束任务（回主页）。
- 音量+ / 音量- / 静音、亮度 0-100（无“修改系统设置”权限时明确报错）、震动、通知。
- 重复支持嵌套一层；等待小数已保留。
- 未加截图命令：无障碍服务拿不到真截图，宁缺勿滥（见 README）。

### 4. 多任务与任务管理
- 任务按时间排序显示；卡片显示“下次 M月d日 HH:mm”；启用 Switch 一键切换并立即重排闹钟。
- 任务复制（副本默认不启用，名字加“副本”）、立即执行（Scheduler.runNow，不等定时；无障碍未运行时弹窗提示）。
- 运行历史：每次运行记一条（成功/失败步数），TaskStore 用 `log_history_<id>` 存最近 20 条；旧的单条 `log_<id>` 保留兼容。
- 导入/导出：导出把全部任务 JSON 复制到剪贴板并弹窗展示；导入从剪贴板粘贴 JSON 解析，失败弹窗说明错在哪（空剪贴板 / 非法 JSON / 没有一条能导入），不闪退；导入的任务一律当新任务（id 清零，不覆盖现有）。

## 稳定性修了哪几处

1. `findText`/`waitText`：命中节点由调用方 recycle，其余列表节点和根节点全部 recycle；`getWindows()` 加 try/catch；`waitTextGone`/`scrollToText`/`clickText`/`setFocusedText` 均在 finally 里 recycle。
2. 点击文字失败重试 2 次（间隔 1 秒）；手势 dispatch 失败重试 1 次。
3. 单步失败可配置：任务级开关“失败后停止”（默认继续），停止时写日志并结束任务；每步失败都在日志写清原因。
4. WakeLock：AlarmReceiver 里只有没交接给 runTask 时才释放（避免 double-release）；runTask 的 finally 里只在持有时释放并 try/catch；screenLock 统一 `releaseScreenLock()`（持有才释放，置空）。
5. Scheduler：`nextTime()` 在 days==0 时返回 -1 不排闹钟；`schedule()` 检查 Android 12+ 精确闹钟权限（`canScheduleExactAlarms()`），无权限降级 `setExactAndAllowWhileIdle` 并在首页提示；`scheduleAll`/`BootReceiver` 单个任务失败不影响其他任务。
6. TaskStore：`load()` 单条坏 JSON 跳过不丢全部；保存改 `apply()`（不阻塞主线程，同进程内存同步更新，后续 load 能读到最新值）；`put`/`delete` 后立即 schedule 的读一致性靠 SharedPreferences 的内存同步保证。
7. Help.COMMANDS 里写死的 1080x2340 改成 `commandsText(Context)` 运行时拼接真实宽高。
8. `launch()` 按应用名查找去重、包名优先；找不到时日志写清“找不到应用XXX，请用包名试试”。
9. 所有 Toast/Dialog 都用 Activity 引用；后台线程（ScriptRunner）只写日志/发通知，不直接碰 UI。
10. versionCode 2 / versionName 2.0。

## 核对方法与结果（本机无 Java/Android SDK，未编译）

用 grep + 人工逐项核对，未用 Android Studio / Gradle 编译：

- 花括号/圆括号数量平衡：`{` 与 `}` 各 479 个，`(` 与 `)` 各 2165 个。
- `Step.KNOWN` 41 个命令在 `ScriptRunner.exec` 的 switch 里都有对应 case（含“唤醒/解锁/打开/桌面”别名 case），无遗漏。
- 步骤选择器 `StepPicker.GROUPS` 里的每个命令都在 `KNOWN` 里（除“自定义”外），无多余命令；无重复项。
- Manifest 引用的 5 个类（`.App$MainActivity`、`.App$EditActivity`、`.App$AlarmReceiver`、`.App$BootReceiver`、`.App$AutoService`）与代码里的类名一致，各出现 1 次。
- 所有新引用的类（ClipboardManager、AudioManager、Vibrator、VibrationEffect、GradientDrawable、Switch、CompoundButton 等）均有 import；代码里无“截图”假功能；无密钥/账号密码。
- 步骤→脚本→步骤往返：`Step.parseScript` / `Step.toScript` 对示例行（亮屏、点击 50% 30%、点击文字 签到、重复 5 上滑、如果文字 签到 点击文字 签到、通知 标题 内容、打开设置 无障碍）均能解析；解析失败的行进“自定义”，不丢。
- build.yml 未动：AGP 8.5.2、compileSdk 34、Gradle 8.9、Java 17，与原配置一致；未引入新依赖/新仓库。

## 已知未验证项（必须如实说明，不要假装编过）

- **没有本地编译过**：本机无 Java、无 Android SDK，无法跑 Gradle / 编出 APK；上述核对只是静态检查，不能代替编译。第一次编译请按 README 的两种方式实测。
- **没有真机测试**：精确闹钟降级、亮度写入（需“修改系统设置”权限）、输入文字/粘贴（依赖目标输入框支持 ACTION_SET_TEXT）、各厂商自启动/电池优化跳转（华为三个 Activity 类名沿用原代码，未在新机型上验证）都需真机验证。
- **细节风险**：
  - `findText` 命中时返回的节点由调用方 recycle，但根节点的回收路径较绕，极端情况下仍可能有少量节点泄漏（比 1.0 的完全不回收已大幅改善）。
  - `findEditableRecursive` 里对中间节点的 recycle 逻辑按 Android 文档处理，但未在真机验证。
  - 步骤表单的必填校验在点“确定”后才 Toast 提示，弹窗会先关闭（需重新点添加步骤），体验可再优化。
  - 导入/导出用剪贴板而非系统文件选择器，是为简单可靠；任务很多时 JSON 很长，弹窗展示会很长。
  - `apply()` 异步落盘：App 被系统立即杀掉的极端情况下，最后一次保存理论上有丢失可能（SharedPreferences 内存已更新，一般使用无影响）。

## 用户拿到代码后怎么编译出 APK

- 方式一（推荐，有电脑）：Android Studio 打开本目录 → 等 Gradle 同步 → Run 到真机，或 Build → Build APK(s)，产物在 `app/build/outputs/apk/debug/`。
- 方式二（不用装 Studio）：把本目录 push 到自己的 GitHub 仓库 → Actions → Build APK → 等跑完 → Artifacts 下载 `DingShiZhuShou-APK`。
- 装到手机后按 README「使用前必做的设置」走一遍（无障碍、电池优化、自启动、精确闹钟、关闭锁屏密码），每个任务先点「测试」跑通一次。
