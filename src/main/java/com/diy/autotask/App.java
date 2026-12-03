package com.diy.autotask;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 定时助手 2.0：全部代码仍在 App.java 一个文件里（无第三方依赖）。 */
public final class App {

    // ================= 视觉常量 =================
    static final int C_PRIMARY = 0xFF1565C0;
    static final int C_ACCENT = 0xFF00897B;
    static final int C_BG = 0xFFF2F5F9;
    static final int C_CARD = 0xFFFFFFFF;
    static final int C_TEXT = 0xFF1A2533;
    static final int C_MUTED = 0xFF6B7A8D;
    static final int C_LINE = 0xFFE2E8F0;
    static final int C_GREEN = 0xFF2E7D32;
    static final int C_ORANGE = 0xFFE65100;
    static final int C_RED = 0xFFC62828;

    static GradientDrawable cardBg() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(C_CARD);
        d.setCornerRadius(18);
        d.setStroke(2, C_LINE);
        return d;
    }

    static GradientDrawable pillBg(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(24);
        return d;
    }

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static Button btn(Context c, String text, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setOnClickListener(l);
        return b;
    }

    static Button primaryBtn(Context c, String text, View.OnClickListener l) {
        Button b = btn(c, text, l);
        GradientDrawable d = new GradientDrawable();
        d.setColor(C_PRIMARY);
        d.setCornerRadius(14);
        b.setBackground(d);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return b;
    }

    static Button ghostBtn(Context c, String text, View.OnClickListener l) {
        Button b = btn(c, text, l);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.WHITE);
        d.setCornerRadius(14);
        d.setStroke(2, C_LINE);
        b.setBackground(d);
        b.setTextColor(C_TEXT);
        b.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        return b;
    }

    static Button miniBtn(Context c, String text, View.OnClickListener l) {
        Button b = btn(c, text, l);
        b.setTextSize(12);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFFEDF2F7);
        d.setCornerRadius(10);
        b.setBackground(d);
        b.setTextColor(C_TEXT);
        b.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        return b;
    }

    static TextView titleTv(Context c, String s, int size) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(size);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(C_TEXT);
        return tv;
    }

    static TextView bodyTv(Context c, String s, int size) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(size);
        tv.setTextColor(C_MUTED);
        return tv;
    }

    // =====================================================================
    // 任务数据
    // =====================================================================
    public static class Task {
        public int id = 0;
        public String name = "新任务";
        public int hour = 8;
        public int minute = 0;
        public boolean enabled = true;
        /** 位0=周一 ... 位6=周日 */
        public int days = 0x7F;
        public String script = "";
        /** 单步失败后是否停止整个任务（默认 false=继续执行） */
        public boolean stopOnFail = false;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("hour", hour);
            o.put("minute", minute);
            o.put("enabled", enabled);
            o.put("days", days);
            o.put("script", script);
            o.put("stopOnFail", stopOnFail);
            return o;
        }

        public static Task fromJson(JSONObject o) {
            Task t = new Task();
            t.id = o.optInt("id", 0);
            t.name = o.optString("name", "任务");
            t.hour = o.optInt("hour", 8);
            t.minute = o.optInt("minute", 0);
            t.enabled = o.optBoolean("enabled", true);
            t.days = o.optInt("days", 0x7F);
            t.script = o.optString("script", "");
            t.stopOnFail = o.optBoolean("stopOnFail", false);
            return t;
        }

        public String timeText() {
            return String.format(Locale.US, "%02d:%02d", hour, minute);
        }

        public String daysText() {
            if (days == 0x7F) return "每天";
            if (days == 0x1F) return "工作日";
            if (days == 0x60) return "周末";
            if (days == 0) return "不重复";
            String[] n = {"一", "二", "三", "四", "五", "六", "日"};
            StringBuilder sb = new StringBuilder("周");
            for (int i = 0; i < 7; i++) {
                if ((days & (1 << i)) != 0) sb.append(n[i]);
            }
            return sb.toString();
        }
    }

    // =====================================================================
    // 步骤模型：可视化步骤编辑器的核心
    // =====================================================================
    /** 一条步骤 = 一行脚本。custom=true 时 args 存原始整行（解析失败也不丢）。 */
    public static class Step {
        public String cmd;
        public String args;
        public boolean custom;

        public Step(String cmd, String args) {
            this.cmd = cmd;
            this.args = args == null ? "" : args.trim();
            this.custom = false;
        }

        public static Step customLine(String raw) {
            Step s = new Step("自定义", raw);
            s.custom = true;
            return s;
        }

        public String toLine() {
            if (custom) return args;
            return args.isEmpty() ? cmd : cmd + " " + args;
        }

        public String title() {
            return custom ? "自定义命令" : cmd;
        }

        public String summary() {
            if (custom) return args;
            return args.isEmpty() ? "无需参数" : args;
        }

        public static final Set<String> KNOWN = new HashSet<>(Arrays.asList(
                "亮屏", "唤醒", "上滑解锁", "解锁", "锁屏",
                "启动", "打开", "打开链接", "打开设置", "停止应用", "结束任务",
                "点击", "双击", "长按", "滑动", "上滑", "下滑", "左滑", "右滑",
                "等待", "点击文字", "长按文字", "等待文字", "等待文字消失",
                "滚动到文字", "输入文字", "清空输入", "粘贴",
                "返回", "主页", "桌面", "最近", "通知栏",
                "音量+", "音量-", "静音", "亮度", "震动", "通知",
                "重复", "如果文字"));

        public static Step parse(String rawLine) {
            if (rawLine == null) return null;
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) return null;
            int sp = line.indexOf(' ');
            String cmd = sp < 0 ? line : line.substring(0, sp);
            String args = sp < 0 ? "" : line.substring(sp + 1).trim();
            if (!KNOWN.contains(cmd)) return customLine(line);
            return new Step(cmd, args);
        }

        public static List<Step> parseScript(String script) {
            List<Step> out = new ArrayList<>();
            if (script == null) return out;
            for (String raw : script.split("\n")) {
                Step s = parse(raw);
                if (s != null) out.add(s);
            }
            return out;
        }

        public static String toScript(List<Step> steps) {
            StringBuilder sb = new StringBuilder();
            for (Step s : steps) sb.append(s.toLine()).append("\n");
            return sb.toString();
        }
    }

    // =====================================================================
    // 保存任务 + 运行历史
    // =====================================================================
    public static class TaskStore {
        private static SharedPreferences sp(Context c) {
            return c.getApplicationContext().getSharedPreferences("store", Context.MODE_PRIVATE);
        }

        public static synchronized List<Task> load(Context c) {
            List<Task> list = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(sp(c).getString("tasks", "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    try {
                        list.add(Task.fromJson(arr.getJSONObject(i)));
                    } catch (Exception oneBad) {
                        // 单条坏数据跳过，不丢全部任务
                    }
                }
            } catch (Exception ignored) {
            }
            return list;
        }

        private static void saveAll(Context c, List<Task> list) {
            JSONArray arr = new JSONArray();
            try {
                for (Task t : list) arr.put(t.toJson());
            } catch (Exception ignored) {
            }
            // apply() 不阻塞主线程；同进程内内存已同步更新，后续 load() 能读到最新值
            sp(c).edit().putString("tasks", arr.toString()).apply();
        }

        public static synchronized Task get(Context c, int id) {
            for (Task t : load(c)) {
                if (t.id == id) return t;
            }
            return null;
        }

        public static synchronized void put(Context c, Task task) {
            List<Task> list = load(c);
            if (task.id == 0) {
                int next = sp(c).getInt("next_id", 1);
                task.id = next;
                sp(c).edit().putInt("next_id", next + 1).apply();
                list.add(task);
            } else {
                boolean found = false;
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).id == task.id) {
                        list.set(i, task);
                        found = true;
                        break;
                    }
                }
                if (!found) list.add(task);
            }
            saveAll(c, list);
        }

        public static synchronized Task duplicate(Context c, int id) {
            Task src = get(c, id);
            if (src == null) return null;
            Task copy = new Task();
            copy.name = src.name + " 副本";
            copy.hour = src.hour;
            copy.minute = src.minute;
            copy.enabled = false;
            copy.days = src.days;
            copy.script = src.script;
            copy.stopOnFail = src.stopOnFail;
            put(c, copy);
            return copy;
        }

        public static synchronized void delete(Context c, int id) {
            List<Task> list = load(c);
            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.get(i).id == id) list.remove(i);
            }
            saveAll(c, list);
            sp(c).edit().remove("log_" + id).remove("log_history_" + id).apply();
        }

        public static void saveLog(Context c, int id, String log) {
            sp(c).edit().putString("log_" + id, log).apply();
        }

        public static String getLog(Context c, int id) {
            return sp(c).getString("log_" + id, "（还没运行过）");
        }

        public static synchronized void addHistory(Context c, int id, String summary) {
            try {
                List<String> old = getHistory(c, id);
                old.add(0, new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date())
                        + "  " + summary);
                while (old.size() > 20) old.remove(old.size() - 1);
                JSONArray arr = new JSONArray();
                for (String s : old) arr.put(s);
                sp(c).edit().putString("log_history_" + id, arr.toString()).apply();
            } catch (Exception ignored) {
            }
        }

        public static synchronized List<String> getHistory(Context c, int id) {
            List<String> out = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(sp(c).getString("log_history_" + id, "[]"));
                for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
            } catch (Exception ignored) {
            }
            return out;
        }

        public static synchronized void clearHistory(Context c, int id) {
            sp(c).edit().remove("log_history_" + id).remove("log_" + id).apply();
        }

        public static String exportJson(Context c) {
            JSONArray arr = new JSONArray();
            try {
                for (Task t : load(c)) arr.put(t.toJson());
            } catch (Exception ignored) {
            }
            return arr.toString();
        }

        /** @return 成功导入的条数；失败抛 Exception，message 即错误说明 */
        public static int importJson(Context c, String json) throws Exception {
            if (json == null || json.trim().isEmpty()) throw new Exception("剪贴板是空的，没有可导入的内容");
            JSONArray arr;
            try {
                arr = new JSONArray(json.trim());
            } catch (Exception e) {
                throw new Exception("不是合法的任务 JSON：" + e.getMessage());
            }
            int n = 0;
            List<String> bad = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                try {
                    Task t = Task.fromJson(arr.getJSONObject(i));
                    t.id = 0;
                    put(c, t);
                    n++;
                } catch (Exception e) {
                    bad.add("第" + (i + 1) + "条");
                }
            }
            if (n == 0) throw new Exception("没有一条任务能导入" + (bad.isEmpty() ? "" : "（" + bad + "）"));
            return n;
        }
    }

    // =====================================================================
    // 闹钟调度
    // =====================================================================
    public static class Scheduler {
        public static final String EXTRA_ID = "id";
        public static final String EXTRA_TEST = "test";

        private static PendingIntent runIntent(Context c, int id, boolean test) {
            Intent i = new Intent(c, AlarmReceiver.class);
            i.setAction("com.diy.autotask.RUN_" + id + (test ? "_TEST" : ""));
            i.putExtra(EXTRA_ID, id);
            i.putExtra(EXTRA_TEST, test);
            return PendingIntent.getBroadcast(c, test ? 100000 + id : id, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        public static long nextTime(Task t) {
            if (t.days == 0) return -1;
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, t.hour);
            cal.set(Calendar.MINUTE, t.minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            for (int i = 0; i < 9; i++) {
                int dow = cal.get(Calendar.DAY_OF_WEEK);
                int bit = (dow + 5) % 7;
                if (cal.getTimeInMillis() > now && (t.days & (1 << bit)) != 0) {
                    return cal.getTimeInMillis();
                }
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
            return cal.getTimeInMillis();
        }

        public static boolean canExactAlarm(Context c) {
            if (Build.VERSION.SDK_INT < 31) return true;
            try {
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                return am != null && am.canScheduleExactAlarms();
            } catch (Exception e) {
                return false;
            }
        }

        public static void schedule(Context c, Task t) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = runIntent(c, t.id, false);
            am.cancel(pi);
            if (!t.enabled || t.days == 0) return;
            long when = nextTime(t);
            if (when < 0) return;
            PendingIntent show = PendingIntent.getActivity(c, 0,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            if (canExactAlarm(c)) {
                try {
                    am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), pi);
                    return;
                } catch (SecurityException ignored) {
                }
            }
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } catch (SecurityException e) {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            }
        }

        public static void cancel(Context c, int id) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            am.cancel(runIntent(c, id, false));
            am.cancel(runIntent(c, id, true));
        }

        public static void scheduleAll(Context c) {
            for (Task t : TaskStore.load(c)) {
                try {
                    schedule(c, t);
                } catch (Exception ignored) {
                }
            }
        }

        public static void scheduleTest(Context c, int id, int seconds) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long when = System.currentTimeMillis() + seconds * 1000L;
            PendingIntent pi = runIntent(c, id, true);
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } catch (SecurityException e) {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            }
        }

        public static boolean runNow(Context c, int id) {
            Task t = TaskStore.get(c, id);
            if (t == null) return false;
            AutoService s = AutoService.instance;
            if (s == null) return false;
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autotask:run-now");
            wl.acquire(15 * 60 * 1000L);
            s.runTask(t, wl);
            return true;
        }
    }

    // =====================================================================
    // 到点触发
    // =====================================================================
    public static class AlarmReceiver extends android.content.BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            int id = intent.getIntExtra(Scheduler.EXTRA_ID, -1);
            boolean test = intent.getBooleanExtra(Scheduler.EXTRA_TEST, false);
            Task t = TaskStore.get(c, id);
            if (t == null) return;
            if (!test) {
                Scheduler.schedule(c, t);
                if (!t.enabled) return;
            }
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autotask:run");
            wl.acquire(15 * 60 * 1000L);
            boolean handedOff = false;
            try {
                AutoService s = AutoService.instance;
                if (s == null) {
                    String msg = "无障碍服务没有运行，任务「" + t.name + "」没有执行。\n"
                            + "请打开「定时助手」，点「① 无障碍」重新开启。华为系统有时会自动把它关掉。";
                    TaskStore.saveLog(c, t.id, msg);
                    TaskStore.addHistory(c, t.id, "失败：无障碍服务未运行");
                    Notifier.show(c, "任务未执行：" + t.name, msg);
                    return;
                }
                handedOff = true;
                s.runTask(t, wl);
            } finally {
                if (!handedOff && wl.isHeld()) {
                    try {
                        wl.release();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }

    public static class BootReceiver extends android.content.BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            Scheduler.scheduleAll(c);
        }
    }

    // =====================================================================
    // 通知
    // =====================================================================
    public static class Notifier {
        public static void show(Context c, String title, String text) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel("main", "定时助手提醒",
                        NotificationManager.IMPORTANCE_HIGH));
                b = new Notification.Builder(c, "main");
            } else {
                b = new Notification.Builder(c);
            }
            PendingIntent pi = PendingIntent.getActivity(c, 1,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
        }
    }

    // =====================================================================
    // 无障碍服务
    // =====================================================================
    public static class AutoService extends AccessibilityService {
        public static volatile AutoService instance;
        private static final Object LOCK = new Object();

        @Override
        protected void onServiceConnected() {
            super.onServiceConnected();
            instance = this;
            Scheduler.scheduleAll(this);
        }

        @Override
        public void onAccessibilityEvent(AccessibilityEvent event) {
        }

        @Override
        public void onInterrupt() {
        }

        @Override
        public boolean onUnbind(Intent intent) {
            instance = null;
            return super.onUnbind(intent);
        }

        @Override
        public void onDestroy() {
            instance = null;
            super.onDestroy();
        }

        public void runTask(final Task t, final PowerManager.WakeLock wl) {
            final AutoService self = this;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    synchronized (LOCK) {
                        try {
                            new ScriptRunner(self, t).run();
                        } finally {
                            if (wl != null && wl.isHeld()) {
                                try {
                                    wl.release();
                                } catch (Exception ignored) {
                                }
                            }
                        }
                    }
                }
            }, "task-" + t.id).start();
        }
    }

    // =====================================================================
    // 脚本执行器（2.0：新命令 + 重试 + 节点 recycle + 运行历史）
    // =====================================================================
    public static class ScriptRunner {
        private final AutoService s;
        private final Task t;
        private final StringBuilder out = new StringBuilder();
        private PowerManager.WakeLock screenLock;
        private final int W, H;
        private int okCount = 0;
        private int failCount = 0;

        public ScriptRunner(AutoService s, Task t) {
            this.s = s;
            this.t = t;
            DisplayMetrics dm = new DisplayMetrics();
            ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
            W = dm.widthPixels;
            H = dm.heightPixels;
        }

        private void log(String m) {
            out.append(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()))
                    .append("  ").append(m).append('\n');
        }

        private void releaseScreenLock() {
            if (screenLock != null && screenLock.isHeld()) {
                try {
                    screenLock.release();
                } catch (Exception ignored) {
                }
            }
            screenLock = null;
        }

        public void run() {
            log("开始执行「" + t.name + "」 屏幕 " + W + "x" + H);
            List<Step> steps = Step.parseScript(t.script);
            int n = 0;
            boolean stopped = false;
            try {
                for (Step step : steps) {
                    n++;
                    String line = step.toLine();
                    try {
                        exec(step);
                        okCount++;
                        log("✓ " + line);
                    } catch (InterruptedException ie) {
                        throw ie;
                    } catch (Exception e) {
                        failCount++;
                        log("✗ 第" + n + "步「" + line + "」失败：" + e.getMessage());
                        if (t.stopOnFail) {
                            log("已按设置停止任务（失败后停止）");
                            stopped = true;
                            break;
                        }
                    }
                    Thread.sleep(300);
                }
                log(stopped ? "任务已停止" : "全部执行完毕");
            } catch (InterruptedException e) {
                log("被中断");
            } finally {
                releaseScreenLock();
                TaskStore.saveLog(s, t.id, out.toString());
                TaskStore.addHistory(s, t.id, "成功 " + okCount + " 步 / 失败 " + failCount + " 步"
                        + (stopped ? "（中途停止）" : ""));
            }
        }

        /** 执行一条步骤。cmd 为命令名，args 为参数原文。 */
        private void exec(Step step) throws Exception {
            String cmd = step.custom ? step.args : step.cmd;
            String[] a;
            if (step.custom) {
                a = cmd.trim().split("\\s+");
            } else {
                String line = step.toLine();
                a = line.trim().split("\\s+");
                // “点击文字/等待文字/输入文字”等命令的参数可能含空格：用 args 还原
                // 这里 a[0] 是命令，文本类命令在各分支里用 step.args 取完整参数
            }
            String c0 = a[0];
            switch (c0) {
                case "亮屏":
                case "唤醒":
                    wake();
                    break;
                case "上滑解锁":
                case "解锁":
                    unlock();
                    break;
                case "锁屏":
                    if (Build.VERSION.SDK_INT < 28) throw new Exception("系统版本太低，不支持锁屏");
                    global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
                    break;
                case "启动":
                case "打开":
                    launch(rest(a, 1));
                    break;
                case "打开链接": {
                    String url = rest(a, 1);
                    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url;
                    Intent it = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    s.startActivity(it);
                    break;
                }
                case "打开设置":
                    openSetting(rest(a, 1));
                    break;
                case "停止应用": {
                    String pkg = rest(a, 1);
                    Intent it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + pkg));
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    s.startActivity(it);
                    log("已打开「" + pkg + "」的应用详情，请手动点“强行停止”"
                            + "（系统不允许 App 直接强停其他应用）");
                    break;
                }
                case "结束任务":
                    global(AccessibilityService.GLOBAL_ACTION_HOME);
                    break;
                case "点击":
                    tap(coord(a[1], W), coord(a[2], H), 60);
                    break;
                case "双击": {
                    float x = coord(a[1], W), y = coord(a[2], H);
                    tap(x, y, 60);
                    Thread.sleep(150);
                    tap(x, y, 60);
                    break;
                }
                case "长按":
                    tap(coord(a[1], W), coord(a[2], H), dur(a, 3, 800));
                    break;
                case "滑动":
                    swipe(coord(a[1], W), coord(a[2], H), coord(a[3], W), coord(a[4], H), dur(a, 5, 400));
                    break;
                case "上滑":
                    swipe(W / 2f, H * 0.75f, W / 2f, H * 0.25f, dur(a, 1, 350));
                    break;
                case "下滑":
                    swipe(W / 2f, H * 0.25f, W / 2f, H * 0.75f, dur(a, 1, 350));
                    break;
                case "左滑":
                    swipe(W * 0.85f, H / 2f, W * 0.15f, H / 2f, dur(a, 1, 300));
                    break;
                case "右滑":
                    swipe(W * 0.15f, H / 2f, W * 0.85f, H / 2f, dur(a, 1, 300));
                    break;
                case "等待":
                    Thread.sleep((long) (f(a, 1) * 1000));
                    break;
                case "点击文字":
                    clickText(step.args, 10);
                    break;
                case "长按文字": {
                    // 格式：长按文字 <文字> [毫秒] —— 文字不含空格；毫秒在最后且为纯数字时剥离
                    String[] parts = step.args.trim().split("\\s+");
                    long ms = 800;
                    String txt = step.args;
                    if (parts.length > 1 && parts[parts.length - 1].matches("\\d+")) {
                        ms = Long.parseLong(parts[parts.length - 1]);
                        txt = step.args.substring(0, step.args.lastIndexOf(parts[parts.length - 1])).trim();
                    }
                    AccessibilityNodeInfo n = waitText(txt, 10);
                    Rect b = new Rect();
                    try {
                        n.getBoundsInScreen(b);
                        tap(b.centerX(), b.centerY(), ms);
                    } finally {
                        recycleQuietly(n);
                    }
                    break;
                }
                case "等待文字":
                    waitText(step.args, 30);
                    break;
                case "等待文字消失": {
                    String[] parts = step.args.trim().split("\\s+");
                    int timeout = 30;
                    String txt = step.args;
                    if (parts.length > 1 && parts[parts.length - 1].matches("\\d+")) {
                        timeout = Integer.parseInt(parts[parts.length - 1]);
                        txt = step.args.substring(0, step.args.lastIndexOf(parts[parts.length - 1])).trim();
                    }
                    waitTextGone(txt, timeout);
                    break;
                }
                case "滚动到文字":
                    scrollToText(step.args, 10);
                    break;
                case "输入文字":
                    setFocusedText(step.args);
                    break;
                case "清空输入":
                    setFocusedText("");
                    break;
                case "粘贴": {
                    ClipboardManager cm = (ClipboardManager) s.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm == null || !cm.hasPrimaryClip()) throw new Exception("剪贴板是空的，没东西可粘贴");
                    ClipData clip = cm.getPrimaryClip();
                    if (clip == null || clip.getItemCount() == 0) throw new Exception("剪贴板是空的，没东西可粘贴");
                    CharSequence cs = clip.getItemAt(0).coerceToText(s);
                    if (cs == null || cs.length() == 0) throw new Exception("剪贴板是空的，没东西可粘贴");
                    setFocusedText(cs.toString());
                    break;
                }
                case "返回":
                    global(AccessibilityService.GLOBAL_ACTION_BACK);
                    break;
                case "主页":
                case "桌面":
                    global(AccessibilityService.GLOBAL_ACTION_HOME);
                    break;
                case "最近":
                    global(AccessibilityService.GLOBAL_ACTION_RECENTS);
                    break;
                case "通知栏":
                    global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
                    break;
                case "音量+": {
                    AudioManager am = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE);
                    am.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
                    break;
                }
                case "音量-": {
                    AudioManager am = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE);
                    am.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                    break;
                }
                case "静音": {
                    AudioManager am = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE);
                    am.adjustVolume(AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI);
                    break;
                }
                case "亮度": {
                    int v = (int) f(a, 1);
                    if (v < 0 || v > 100) throw new Exception("亮度要在 0~100 之间，当前是 " + v);
                    if (!Settings.System.canWrite(s)) {
                        throw new Exception("没有“修改系统设置”权限：请去设置 → 应用 → 定时助手 → 修改系统设置，打开后再试");
                    }
                    Settings.System.putInt(s.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS, v * 255 / 100);
                    break;
                }
                case "震动": {
                    long ms = a.length > 1 ? (long) f(a, 1) : 200;
                    Vibrator vib = (Vibrator) s.getSystemService(Context.VIBRATOR_SERVICE);
                    if (vib == null || !vib.hasVibrator()) throw new Exception("这台手机没有震动马达");
                    if (Build.VERSION.SDK_INT >= 26) {
                        vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                    } else {
                        vib.vibrate(ms);
                    }
                    break;
                }
                case "通知": {
                    if (a.length < 2) throw new Exception("通知要写标题，如：通知 签到完成 今天已签到");
                    String title = a[1];
                    String content = a.length > 2 ? join(a, 2) : title;
                    Notifier.show(s, title, content);
                    break;
                }
                case "重复": {
                    int times = (int) f(a, 1);
                    if (a.length < 3) throw new Exception("重复后面要写命令，如：重复 5 上滑");
                    String subLine = join(a, 2);
                    Step sub = Step.parse(subLine);
                    if (sub == null) throw new Exception("重复的子命令解析失败：「" + subLine + "」");
                    for (int i = 0; i < times; i++) {
                        exec(sub); // 支持嵌套一层重复
                        Thread.sleep(1000);
                    }
                    break;
                }
                case "如果文字": {
                    // 格式：如果文字 <文字> <子命令…> —— 文字为单个词（不含空格）
                    if (a.length < 3) throw new Exception("如果文字后面要写文字和子命令，如：如果文字 签到 点击文字 签到");
                    String txt = a[1];
                    String subLine = join(a, 2);
                    AccessibilityNodeInfo found = findText(txt);
                    boolean exists = found != null;
                    recycleQuietly(found);
                    if (exists) {
                        Step sub = Step.parse(subLine);
                        if (sub == null) throw new Exception("如果文字的子命令解析失败：「" + subLine + "」");
                        exec(sub);
                    } else {
                        log("（文字「" + txt + "」不在屏幕上，跳过子命令）");
                    }
                    break;
                }
                default:
                    throw new Exception("不认识的命令「" + c0 + "」");
            }
        }

        private static String join(String[] a, int from) {
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < a.length; i++) {
                if (i > from) sb.append(' ');
                sb.append(a[i]);
            }
            return sb.toString();
        }

        private static float f(String[] a, int i) throws Exception {
            if (i >= a.length) throw new Exception("缺少参数");
            try {
                return Float.parseFloat(a[i]);
            } catch (NumberFormatException e) {
                throw new Exception("参数「" + a[i] + "」不是数字");
            }
        }

        /** 坐标解析：支持像素（540）和百分比（50%）两种写法。 */
        private static float coord(String s, int total) throws Exception {
            if (s == null) throw new Exception("缺少坐标参数");
            s = s.trim();
            try {
                if (s.endsWith("%")) {
                    float pct = Float.parseFloat(s.substring(0, s.length() - 1));
                    return pct * total / 100f;
                }
                return Float.parseFloat(s);
            } catch (NumberFormatException e) {
                throw new Exception("坐标「" + s + "」不是数字（可写像素如 540，或百分比如 50%）");
            }
        }

        private static long dur(String[] a, int i, long def) throws Exception {
            return i < a.length ? (long) f(a, i) : def;
        }

        private static String rest(String[] a, int from) throws Exception {
            if (from >= a.length) throw new Exception("缺少参数");
            return join(a, from);
        }

        private void openSetting(String name) throws Exception {
            Intent it = null;
            String n = name.trim();
            if (n.equals("无障碍") || n.equals("辅助功能")) {
                it = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            } else if (n.equals("电池") || n.equals("电池优化")) {
                it = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            } else if (n.startsWith("应用详情") || n.equals("应用信息")) {
                String pkg = n.length() > 4 ? n.substring(4).trim() : s.getPackageName();
                it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + pkg));
            } else if (n.equals("通知")) {
                it = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, s.getPackageName());
            } else if (n.equals("精确闹钟") || n.equals("闹钟")) {
                if (Build.VERSION.SDK_INT >= 31) {
                    it = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + s.getPackageName()));
                } else {
                    throw new Exception("这台手机是 Android 12 以下，不用开精确闹钟权限");
                }
            } else {
                throw new Exception("不认识的设置页「" + n + "」：可用 无障碍 / 电池 / 应用详情 / 通知 / 精确闹钟");
            }
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                s.startActivity(it);
            } catch (Exception e) {
                throw new Exception("打不开设置页「" + n + "」：" + e.getMessage());
            }
        }

        @SuppressWarnings("deprecation")
        private void wake() throws Exception {
            PowerManager pm = (PowerManager) s.getSystemService(Context.POWER_SERVICE);
            if (screenLock == null) {
                screenLock = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                        | PowerManager.ACQUIRE_CAUSES_WAKEUP
                        | PowerManager.ON_AFTER_RELEASE, "autotask:screen");
                screenLock.acquire(15 * 60 * 1000L);
            }
            Thread.sleep(800);
            if (!pm.isInteractive()) throw new Exception("屏幕没有亮起");
        }

        private void unlock() throws Exception {
            KeyguardManager km = (KeyguardManager) s.getSystemService(Context.KEYGUARD_SERVICE);
            if (!km.isKeyguardLocked()) {
                log("（当前没有锁屏）");
                return;
            }
            if (km.isKeyguardSecure()) {
                log("提示：检测到锁屏密码/指纹，系统不允许自动输入密码");
            }
            for (int i = 0; i < 3 && km.isKeyguardLocked(); i++) {
                swipe(W / 2f, H * 0.85f, W / 2f, H * 0.25f, 300);
                Thread.sleep(1200);
            }
            if (km.isKeyguardLocked()) throw new Exception("上滑后仍在锁屏界面（请关闭锁屏密码）");
        }

        private void launch(String name) throws Exception {
            PackageManager pm = s.getPackageManager();
            Intent it = pm.getLaunchIntentForPackage(name);
            if (it == null) {
                // 按应用名查找：包名优先已在上面试过；这里按显示名匹配，去重后取第一个
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> found = pm.queryIntentActivities(q, 0);
                Set<String> seen = new HashSet<>();
                for (ResolveInfo r : found) {
                    String label = r.loadLabel(pm).toString();
                    if (name.equals(label) && seen.add(r.activityInfo.packageName)) {
                        it = pm.getLaunchIntentForPackage(r.activityInfo.packageName);
                        break;
                    }
                }
            }
            if (it == null) throw new Exception("找不到应用「" + name + "」，请用包名试试（如 com.tencent.mm）");
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            s.startActivity(it);
        }

        private float cx(float x) {
            return Math.max(0, Math.min(W - 1, x));
        }

        private float cy(float y) {
            return Math.max(0, Math.min(H - 1, y));
        }

        private void tap(float x, float y, long ms) throws Exception {
            Path p = new Path();
            p.moveTo(cx(x), cy(y));
            gesture(p, ms);
        }

        private void swipe(float x1, float y1, float x2, float y2, long ms) throws Exception {
            Path p = new Path();
            p.moveTo(cx(x1), cy(y1));
            p.lineTo(cx(x2), cy(y2));
            gesture(p, ms);
        }

        /** 手势发送失败重试 1 次。 */
        private void gesture(Path p, long ms) throws Exception {
            Exception lastErr = null;
            for (int attempt = 0; attempt < 2; attempt++) {
                GestureDescription g = new GestureDescription.Builder()
                        .addStroke(new GestureDescription.StrokeDescription(p, 0, Math.max(1, ms)))
                        .build();
                final CountDownLatch latch = new CountDownLatch(1);
                final boolean[] ok = {false};
                boolean sent = s.dispatchGesture(g, new AccessibilityService.GestureResultCallback() {
                    @Override
                    public void onCompleted(GestureDescription d) {
                        ok[0] = true;
                        latch.countDown();
                    }

                    @Override
                    public void onCancelled(GestureDescription d) {
                        latch.countDown();
                    }
                }, null);
                if (!sent) {
                    lastErr = new Exception("手势发送失败");
                    continue;
                }
                latch.await(ms + 3000, TimeUnit.MILLISECONDS);
                if (ok[0]) return;
                lastErr = new Exception("手势被系统取消");
            }
            throw lastErr;
        }

        private static void recycleQuietly(AccessibilityNodeInfo n) {
            if (n == null) return;
            try {
                n.recycle();
            } catch (Exception ignored) {
            }
        }

        /** 找文字：返回的节点由调用方负责 recycle；其余节点一律 recycle。 */
        private AccessibilityNodeInfo findText(String txt) {
            List<AccessibilityNodeInfo> roots = new ArrayList<>();
            AccessibilityNodeInfo active = s.getRootInActiveWindow();
            if (active != null) roots.add(active);
            try {
                for (AccessibilityWindowInfo w : s.getWindows()) {
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null) roots.add(r);
                }
            } catch (Exception ignored) {
            }
            for (AccessibilityNodeInfo r : roots) {
                List<AccessibilityNodeInfo> found = null;
                try {
                    found = r.findAccessibilityNodeInfosByText(txt);
                } catch (Exception ignored) {
                }
                if (found != null) {
                    for (AccessibilityNodeInfo n : found) {
                        if (n.isVisibleToUser()) {
                            // 命中：回收同列表其他节点和其余根节点，只留命中节点
                            for (AccessibilityNodeInfo other : found) {
                                if (other != n) recycleQuietly(other);
                            }
                            for (AccessibilityNodeInfo root : roots) {
                                if (root != r) recycleQuietly(root);
                            }
                            recycleQuietly(r);
                            return n;
                        }
                    }
                    for (AccessibilityNodeInfo n : found) recycleQuietly(n);
                }
                if (r != active) recycleQuietly(r);
            }
            recycleQuietly(active);
            return null;
        }

        private AccessibilityNodeInfo waitText(String txt, int timeoutSec) throws Exception {
            long end = System.currentTimeMillis() + timeoutSec * 1000L;
            while (true) {
                AccessibilityNodeInfo n = findText(txt);
                if (n != null) return n;
                if (System.currentTimeMillis() > end) {
                    throw new Exception(timeoutSec + " 秒内没找到文字「" + txt + "」");
                }
                Thread.sleep(500);
            }
        }

        private void waitTextGone(String txt, int timeoutSec) throws Exception {
            long end = System.currentTimeMillis() + timeoutSec * 1000L;
            while (true) {
                AccessibilityNodeInfo n = findText(txt);
                if (n == null) return;
                recycleQuietly(n);
                if (System.currentTimeMillis() > end) {
                    throw new Exception(timeoutSec + " 秒后文字「" + txt + "」还在屏幕上");
                }
                Thread.sleep(500);
            }
        }

        private void scrollToText(String txt, int maxSwipes) throws Exception {
            for (int i = 0; i < maxSwipes; i++) {
                AccessibilityNodeInfo n = findText(txt);
                if (n != null) {
                    recycleQuietly(n);
                    return;
                }
                swipe(W / 2f, H * 0.75f, W / 2f, H * 0.25f, 350);
                Thread.sleep(600);
            }
            AccessibilityNodeInfo n = findText(txt);
            if (n == null) throw new Exception("上下滑了 " + maxSwipes + " 次还是没找到文字「" + txt + "」");
            recycleQuietly(n);
        }

        /** 点击文字：失败重试 2 次（每次间隔 1 秒）。 */
        private void clickText(String txt, int timeoutSec) throws Exception {
            Exception last = null;
            for (int attempt = 0; attempt < 3; attempt++) {
                AccessibilityNodeInfo n = null;
                try {
                    n = waitText(txt, timeoutSec);
                    AccessibilityNodeInfo c = n;
                    while (c != null && !c.isClickable()) c = c.getParent();
                    if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
                    Rect b = new Rect();
                    n.getBoundsInScreen(b);
                    tap(b.centerX(), b.centerY(), 60);
                    return;
                } catch (Exception e) {
                    last = e;
                    if (attempt < 2) Thread.sleep(1000);
                } finally {
                    recycleQuietly(n);
                }
            }
            throw last;
        }

        /** 找到当前聚焦的可编辑输入框并填入文字。 */
        private AccessibilityNodeInfo findFocusedInput() {
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root == null) return null;
            AccessibilityNodeInfo found = findEditableRecursive(root);
            if (found != root) recycleQuietly(root);
            return found;
        }

        private AccessibilityNodeInfo findEditableRecursive(AccessibilityNodeInfo node) {
            if (node == null) return null;
            if (node.isEditable() && node.isFocused()) return node;
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                AccessibilityNodeInfo found = findEditableRecursive(child);
                if (found != null) {
                    if (found != child) recycleQuietly(child);
                    return found;
                }
                recycleQuietly(child);
            }
            return null;
        }

        private void setFocusedText(String text) throws Exception {
            AccessibilityNodeInfo input = findFocusedInput();
            if (input == null) {
                throw new Exception("没找到聚焦的输入框：请先点一下输入框，再执行输入文字/清空/粘贴");
            }
            try {
                Bundle args = new Bundle();
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                if (!input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                    throw new Exception("输入框拒绝写入文字（这个输入框可能不支持自动输入）");
                }
            } finally {
                recycleQuietly(input);
            }
        }

        private void global(int action) throws Exception {
            if (!s.performGlobalAction(action)) throw new Exception("系统拒绝了这个操作");
        }
    }

// =====================================================================
// 说明文字
// =====================================================================
public static class Help {
public static final String DEFAULT_SCRIPT =
"# 点「+ 添加步骤」选命令，不用手输\n"
+ "亮屏\n"
+ "等待 1\n"
+ "上滑解锁\n"
+ "等待 1\n"
+ "启动 微信\n"
+ "等待 8\n"
+ "点击文字 发现\n"
+ "等待 2\n"
+ "通知 签到完成 今天的任务已跑完\n";

public static final String COMMANDS =
"每行一条命令，也可以在编辑页点「+ 添加步骤」选。\n\n"
+ "\n"
+ "亮屏：唤醒屏幕（任务期间保持亮屏）\n"
+ "上滑解锁：在无密码锁屏上自动上滑\n"
+ "锁屏：锁屏（Android 9+）\n"
+ "亮度 0-100：调屏幕亮度（需“修改系统设置”权限）\n\n"
+ "\n"
+ "启动 应用名或包名 例：启动 微信 / 启动 com.tencent.mm\n"
+ "打开链接 https://…：用浏览器打开链接\n"
+ "打开设置 无障碍 / 电池 / 应用详情 / 通知 / 精确闹钟\n"
+ "停止应用 包名：打开该应用的详情页，手动点“强行停止”\n"
+ "结束任务：回到主页\n\n"
+ "\n"
+ "点击 x y 例：点击 540 1200，也可写百分比：点击 50% 30%\n"
+ "双击 x y\n"
+ "长按 x y [毫秒] 默认 800 毫秒\n"
+ "滑动 x1 y1 x2 y2 [毫秒]\n"
+ "上滑 / 下滑 / 左滑 / 右滑 [毫秒]\n\n"
+ "\n"
+ "点击文字 文字（最多等 10 秒，失败重试 2 次）\n"
+ "长按文字 文字 [毫秒]\n"
+ "等待文字 文字（最多等 30 秒）\n"
+ "等待文字消失 文字 [秒]\n"
+ "滚动到文字 文字（上下滑最多 10 次）\n"
+ "输入文字 文字：填入当前聚焦的输入框\n"
+ "清空输入：清空当前聚焦的输入框\n"
+ "粘贴：把剪贴板内容填入当前聚焦的输入框\n\n"
+ "\n"
+ "等待 秒数 例：等待 5（可写 0.5）\n"
+ "重复 次数 命令 例：重复 5 上滑（支持嵌套一层）\n"
+ "如果文字 文字 子命令 例：如果文字 签到 点击文字 签到\n\n"
+ "\n"
+ "返回 / 主页 / 最近 / 通知栏\n"
+ "音量+ / 音量- / 静音\n"
+ "震动 毫秒 例：震动 200\n"
+ "通知 标题 内容 例：通知 签到完成 今天已签到\n\n"
+ "设置 → 系统和更新 → 开发人员选项 → 打开「指针位置」，"
+ "手指按住屏幕时顶部会显示 X、Y。坐标也可以写百分比，"
+ "如 50% 30% 表示屏幕宽一半、高 30% 的位置，换手机也不用重算。\n";

public static final String HUAWEI =
"华为/荣耀手机必须做的设置：\n\n"
+ "1. 无障碍：设置 → 辅助功能 → 无障碍 → 定时助手 → 开启\n\n"
+ "2. 自启动：设置 → 应用和服务 → 应用启动管理 → 定时助手 → 关闭「自动管理」，"
+ "打开「允许自启动、允许关联启动、允许后台活动」\n\n"
+ "3. 电池优化：首页点「② 电池优化」→ 允许\n\n"
+ "4. 精确闹钟：设置 → 应用 → 定时助手 → 闹钟和提醒 → 允许（Android 12+，否则定时可能不准）\n\n"
+ "5. 锁定后台：打开最近任务，把「定时助手」卡片往下拉，出现小锁\n\n"
+ "6. 锁屏密码：设置 → 生物识别和密码 → 关闭锁屏密码"
+ "（系统不允许任何软件自动输入密码，这一步无法绕过）\n\n"
+ "7. 如果某天任务没执行：先看首页无障碍状态，华为有时会自动关掉它，重新打开即可。\n\n"
+ "建议：每个任务先点「测试」确认能跑通，再等定时。\n\n"
+ "小米/OPPO/vivo 等手机也一样：自启动 + 电池优化（无限制）+ 锁定后台，三项都要开。";

/** 命令说明 + 当前手机的真实屏幕尺寸（不再写死 1080x2340）。 */
public static String commandsText(Context c) {
DisplayMetrics dm = new DisplayMetrics();
((WindowManager) c.getSystemService(Context.WINDOW_SERVICE))
.getDefaultDisplay().getRealMetrics(dm);
return COMMANDS + "\n你的屏幕：宽 " + dm.widthPixels + "，高 " + dm.heightPixels
+ "，左上角是 0 0。";
}

public static boolean isAccessibilityEnabled(Context c) {
String s = Settings.Secure.getString(c.getContentResolver(),
Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
return s!= null && s.contains(c.getPackageName() + "/");
}
}

// =====================================================================
// 步骤选择器：分类选命令 → 参数表单（不用手输整行命令）
// =====================================================================
public static class StepPicker {
public interface OnStepChosen {
void onStep(Step step);
}

/** 分类 → 命令（显示用“分类 · 命令”） */
private static final String[][] GROUPS = {
{"屏幕", "亮屏", "上滑解锁", "锁屏", "亮度"},
{"启动", "启动", "打开链接", "打开设置", "停止应用", "结束任务"},
{"点击", "点击", "双击", "长按", "滑动", "上滑", "下滑", "左滑", "右滑"},
{"文字", "点击文字", "长按文字", "等待文字", "等待文字消失", "滚动到文字", "输入文字", "清空输入", "粘贴"},
{"等待", "等待", "重复", "如果文字"},
{"系统", "返回", "主页", "最近", "通知栏", "音量+", "音量-", "静音", "震动", "通知"},
{"高级", "自定义"},
};

private static final String[] NO_PARAM = {"亮屏", "上滑解锁", "锁屏", "结束任务",
"返回", "主页", "最近", "通知栏", "音量+", "音量-", "静音", "清空输入", "粘贴"};

public static void showPicker(final Activity act, final OnStepChosen cb) {
final List<String> labels = new ArrayList<>();
final List<String> cmds = new ArrayList<>();
for (String[] g: GROUPS) {
for (int i = 1; i < g.length; i++) {
labels.add(g[0] + " · " + g[i]);
cmds.add(g[i]);
}
}
new AlertDialog.Builder(act).setTitle("添加步骤：先选命令")
.setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
public void onClick(DialogInterface d, int which) {
showParamForm(act, cmds.get(which), "", cb);
}
})
.setNegativeButton("取消", null).show();
}

/** 子命令选择（用于“重复/如果文字”）：选后把模板填进输入框，可再改参数。 */
public static void showSubPicker(final Activity act, final EditText target) {
final List<String> labels = new ArrayList<>();
final List<String> cmds = new ArrayList<>();
for (String[] g: GROUPS) {
for (int i = 1; i < g.length; i++) {
if (g[i].equals("重复") || g[i].equals("如果文字") || g[i].equals("自定义")) continue;
labels.add(g[0] + " · " + g[i]);
cmds.add(g[i]);
}
}
new AlertDialog.Builder(act).setTitle("选择子命令")
.setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
public void onClick(DialogInterface d, int which) {
target.setText(cmds.get(which) + " ");
target.setSelection(target.getText().length());
}
})
.setNegativeButton("取消", null).show();
}

private static EditText makeEdit(Activity act, String hint, int inputType) {
EditText e = new EditText(act);
e.setHint(hint);
e.setInputType(inputType);
e.setTextSize(15);
e.setPadding(dp(act, 8), dp(act, 8), dp(act, 8), dp(act, 8));
return e;
}

private static EditText textEdit(Activity act, String hint) {
return makeEdit(act, hint, InputType.TYPE_CLASS_TEXT);
}

private static EditText numEdit(Activity act, String hint) {
return makeEdit(act, hint, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
}

private static void toast(Activity act, String s) {
Toast.makeText(act, s, Toast.LENGTH_LONG).show();
}

/** 按命令类型弹出参数表单；无参命令直接回调。 */
public static void showParamForm(final Activity act, String cmdIn, String preset, final OnStepChosen cb) {
            final String cmd;
            if (cmdIn.equals("唤醒")) cmd = "亮屏";
            else if (cmdIn.equals("解锁")) cmd = "上滑解锁";
            else if (cmdIn.equals("打开")) cmd = "启动";
            else if (cmdIn.equals("桌面")) cmd = "主页";
            else cmd = cmdIn;
for (String n: NO_PARAM) {
if (n.equals(cmd)) {
cb.onStep(new Step(cmd, ""));
return;
}
}
if (cmd.equals("打开设置")) {
final String[] items = {"无障碍", "电池", "应用详情", "通知", "精确闹钟"};
new AlertDialog.Builder(act).setTitle("打开哪个设置页？")
.setItems(items, new DialogInterface.OnClickListener() {
public void onClick(DialogInterface d, int w) {
cb.onStep(new Step("打开设置", items[w]));
}
})
.setNegativeButton("取消", null).show();
return;
}

final LinearLayout root = new LinearLayout(act);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(dp(act, 20), dp(act, 8), dp(act, 20), dp(act, 4));
final List<EditText> fields = new ArrayList<>();
String title = cmd;
String[] presetParts = preset == null? new String[0]: preset.trim().split("\\s+");

// 按命令准备输入框
if (cmd.equals("启动")) {
final EditText app = textEdit(act, "应用名或包名，如：微信 / com.tencent.mm");
if (presetParts.length > 0) app.setText(preset);
root.addView(app);
fields.add(app);
Button pick = ghostBtn(act, "从已安装应用里选", new View.OnClickListener() {
public void onClick(View v) {
pickApp(act, app);
}
});
root.addView(pick);
title = "启动应用";
} else if (cmd.equals("点击") || cmd.equals("双击")) {
EditText x = textEdit(act, "横坐标 X：像素如 540，或百分比 50%");
EditText y = textEdit(act, "纵坐标 Y：像素如 1200，或百分比 30%");
if (presetParts.length > 0) x.setText(presetParts[0]);
if (presetParts.length > 1) y.setText(presetParts[1]);
root.addView(x);
root.addView(y);
fields.add(x);
fields.add(y);
} else if (cmd.equals("长按")) {
EditText x = textEdit(act, "横坐标 X（540 或 50%）");
EditText y = textEdit(act, "纵坐标 Y（1200 或 30%）");
EditText ms = numEdit(act, "长按毫秒（默认 800，可不填）");
if (presetParts.length > 0) x.setText(presetParts[0]);
if (presetParts.length > 1) y.setText(presetParts[1]);
if (presetParts.length > 2) ms.setText(presetParts[2]);
root.addView(x);
root.addView(y);
root.addView(ms);
fields.add(x);
fields.add(y);
fields.add(ms);
} else if (cmd.equals("滑动")) {
EditText x1 = textEdit(act, "起点 X（540 或 50%）");
EditText y1 = textEdit(act, "起点 Y（1800 或 75%）");
EditText x2 = textEdit(act, "终点 X（540 或 50%）");
EditText y2 = textEdit(act, "终点 Y（600 或 25%）");
EditText ms = numEdit(act, "滑动毫秒（默认 400，可不填）");
EditText[] arr = {x1, y1, x2, y2, ms};
for (int i = 0; i < arr.length; i++) {
if (i < presetParts.length) arr[i].setText(presetParts[i]);
root.addView(arr[i]);
fields.add(arr[i]);
}
} else if (cmd.equals("上滑") || cmd.equals("下滑") || cmd.equals("左滑") || cmd.equals("右滑")) {
EditText ms = numEdit(act, "滑动毫秒（默认 300~350，可不填）");
if (presetParts.length > 0) ms.setText(presetParts[0]);
root.addView(ms);
fields.add(ms);
} else if (cmd.equals("等待")) {
EditText sec = numEdit(act, "等待几秒，如 5（可写 0.5）");
if (presetParts.length > 0) sec.setText(presetParts[0]);
root.addView(sec);
fields.add(sec);
} else if (cmd.equals("点击文字") || cmd.equals("等待文字") || cmd.equals("滚动到文字")
|| cmd.equals("输入文字")) {
EditText txt = textEdit(act, cmd.equals("输入文字")? "要输入的文字": "屏幕上的文字，如：签到");
if (!preset.isEmpty()) txt.setText(preset);
root.addView(txt);
fields.add(txt);
} else if (cmd.equals("长按文字") || cmd.equals("等待文字消失")) {
EditText txt = textEdit(act, "屏幕上的文字，如：签到");
EditText ms = numEdit(act, cmd.equals("长按文字")? "长按毫秒（默认 800，可不填）": "最多等几秒（默认 30，可不填）");
String p = preset;
if (!p.isEmpty()) {
String[] pp = p.trim().split("\\s+");
if (pp.length > 1 && pp[pp.length - 1].matches("\\d+")) {
ms.setText(pp[pp.length - 1]);
txt.setText(p.substring(0, p.lastIndexOf(pp[pp.length - 1])).trim());
} else {
txt.setText(p);
}
}
root.addView(txt);
root.addView(ms);
fields.add(txt);
fields.add(ms);
} else if (cmd.equals("重复")) {
final EditText times = numEdit(act, "重复几次，如 5");
final EditText sub = textEdit(act, "子命令，如：上滑");
if (presetParts.length > 0) times.setText(presetParts[0]);
if (presetParts.length > 1) sub.setText(joinParts(presetParts, 1));
root.addView(times);
root.addView(sub);
Button pickSub = ghostBtn(act, "选择子命令", new View.OnClickListener() {
public void onClick(View v) {
showSubPicker(act, sub);
}
});
root.addView(pickSub);
fields.add(times);
fields.add(sub);
} else if (cmd.equals("如果文字")) {
final EditText txt = textEdit(act, "文字（单个词，如：签到）");
final EditText sub = textEdit(act, "子命令，如：点击文字 签到");
String[] pp = preset.trim().split("\\s+");
if (pp.length > 0 &&!preset.isEmpty()) txt.setText(pp[0]);
if (pp.length > 1) sub.setText(joinParts(pp, 1));
root.addView(txt);
root.addView(sub);
Button pickSub = ghostBtn(act, "选择子命令", new View.OnClickListener() {
public void onClick(View v) {
showSubPicker(act, sub);
}
});
root.addView(pickSub);
fields.add(txt);
fields.add(sub);
} else if (cmd.equals("打开链接")) {
EditText url = textEdit(act, "链接，如 https://example.com");
if (!preset.isEmpty()) url.setText(preset);
root.addView(url);
fields.add(url);
} else if (cmd.equals("亮度")) {
EditText v = numEdit(act, "亮度 0~100，如 80");
if (presetParts.length > 0) v.setText(presetParts[0]);
root.addView(v);
fields.add(v);
} else if (cmd.equals("震动")) {
EditText ms = numEdit(act, "震动几毫秒，如 200");
if (presetParts.length > 0) ms.setText(presetParts[0]);
root.addView(ms);
fields.add(ms);
} else if (cmd.equals("通知")) {
EditText t = textEdit(act, "通知标题，如：签到完成");
EditText c = textEdit(act, "通知内容，如：今天已签到");
if (presetParts.length > 0) t.setText(presetParts[0]);
if (presetParts.length > 1) c.setText(joinParts(presetParts, 1));
root.addView(t);
root.addView(c);
fields.add(t);
fields.add(c);
} else if (cmd.equals("停止应用")) {
EditText pkg = textEdit(act, "应用包名，如 com.tencent.mm");
if (!preset.isEmpty()) pkg.setText(preset);
root.addView(pkg);
fields.add(pkg);
} else { // 自定义
EditText raw = textEdit(act, "整行命令，如：点击 540 1200");
if (!preset.isEmpty()) raw.setText(preset);
root.addView(raw);
fields.add(raw);
title = "自定义命令";
}

final String fTitle = title;
new AlertDialog.Builder(act).setTitle(fTitle)
.setView(root)
.setPositiveButton("确定", new DialogInterface.OnClickListener() {
public void onClick(DialogInterface d, int w) {
String args = buildArgs(cmd, fields);
if (args == null) {
toast(act, "参数没填完整，请再检查一下");
return;
}
if (cmd.equals("自定义")) {
if (args.trim().isEmpty()) {
toast(act, "请先写一行命令");
return;
}
cb.onStep(Step.customLine(args.trim()));
return;
}
cb.onStep(new Step(cmd, args));
}
})
.setNegativeButton("取消", null).show();
}

private static String joinParts(String[] a, int from) {
StringBuilder sb = new StringBuilder();
for (int i = from; i < a.length; i++) {
if (i > from) sb.append(' ');
sb.append(a[i]);
}
return sb.toString();
}

/** 收集表单值拼成参数；必填缺失返回 null。 */
private static String buildArgs(String cmd, List<EditText> f) {
StringBuilder sb = new StringBuilder();
for (int i = 0; i < f.size(); i++) {
String s = f.get(i).getText().toString().trim();
if (i > 0 &&!s.isEmpty()) sb.append(' ');
sb.append(s);
}
String all = sb.toString().trim();
// 必填校验（可选参数的命令：长按/滑动/方向滑动/长按文字/等待文字消失允许只填必填部分）
if (cmd.equals("点击") || cmd.equals("双击")) {
if (f.size() < 2 || f.get(0).getText().toString().trim().isEmpty()
|| f.get(1).getText().toString().trim().isEmpty()) return null;
} else if (cmd.equals("滑动")) {
for (int i = 0; i < 4; i++) {
if (f.get(i).getText().toString().trim().isEmpty()) return null;
}
} else if (cmd.equals("等待") || cmd.equals("亮度") || cmd.equals("震动")) {
if (f.get(0).getText().toString().trim().isEmpty()) return null;
} else if (cmd.equals("点击文字") || cmd.equals("等待文字") || cmd.equals("滚动到文字")
|| cmd.equals("输入文字") || cmd.equals("打开链接") || cmd.equals("停止应用")
|| cmd.equals("启动")) {
if (f.get(0).getText().toString().trim().isEmpty()) return null;
} else if (cmd.equals("重复") || cmd.equals("如果文字")) {
if (f.get(0).getText().toString().trim().isEmpty()
|| f.get(1).getText().toString().trim().isEmpty()) return null;
} else if (cmd.equals("通知")) {
if (f.get(0).getText().toString().trim().isEmpty()) return null;
}
return all;
}

/** 应用选择器（启动命令用）：按中文名排序，去重。 */
public static void pickApp(final Activity act, final EditText target) {
PackageManager pm = act.getPackageManager();
Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
final List<String[]> apps = new ArrayList<>();
Set<String> seen = new HashSet<>();
for (ResolveInfo r: list) {
if (seen.add(r.activityInfo.packageName)) {
apps.add(new String[]{r.loadLabel(pm).toString(), r.activityInfo.packageName});
}
}
final Collator col = Collator.getInstance(Locale.CHINA);
Collections.sort(apps, new Comparator<String[]>() {
public int compare(String[] x, String[] y) {
return col.compare(x[0], y[0]);
}
});
String[] labels = new String[apps.size()];
for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i)[0] + "（" + apps.get(i)[1] + "）";
new AlertDialog.Builder(act).setTitle("选择要启动的应用")
.setItems(labels, new DialogInterface.OnClickListener() {
public void onClick(DialogInterface d, int which) {
target.setText(apps.get(which)[1]);
}
})
.setNegativeButton("取消", null).show();
}
}

    // =====================================================================
    // 首页（2.0 卡片式）
    // =====================================================================
    public static class MainActivity extends Activity {
        private TextView statusTv;
        private TextView nextTv;
        private LinearLayout tasksBox;

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            final Activity me = this;

            ScrollView sv = new ScrollView(this);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(this, 16), dp(this, 16), dp(this, 16), dp(this, 32));
            root.setBackgroundColor(C_BG);
            sv.addView(root);

            TextView title = titleTv(this, "定时助手", 24);
            root.addView(title);
            TextView sub = bodyTv(this, "2.0 · 定时自动操作 · 到点自动点、自动滑", 13);
            sub.setPadding(0, dp(this, 2), 0, dp(this, 12));
            root.addView(sub);

            // ---- 状态卡 ----
            LinearLayout statusCard = new LinearLayout(this);
            statusCard.setOrientation(LinearLayout.VERTICAL);
            statusCard.setBackground(cardBg());
            statusCard.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
            statusTv = titleTv(this, "", 16);
            statusCard.addView(statusTv);
            nextTv = bodyTv(this, "", 14);
            nextTv.setPadding(0, dp(this, 6), 0, 0);
            statusCard.addView(nextTv);
            root.addView(statusCard);

            // ---- 设置检查清单 ----
            TextView setupTitle = titleTv(this, "使用前先完成这三步", 16);
            setupTitle.setPadding(0, dp(this, 16), 0, dp(this, 8));
            root.addView(setupTitle);
            LinearLayout setupCard = new LinearLayout(this);
            setupCard.setOrientation(LinearLayout.VERTICAL);
            setupCard.setBackground(cardBg());
            setupCard.setPadding(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 8));
            setupCard.addView(setupRow("① 无障碍服务", "任务靠它执行操作", new View.OnClickListener() {
                public void onClick(View v) {
                    openAccessibility();
                }
            }));
            setupCard.addView(setupRow("② 电池优化", "允许后台运行，别被杀掉", new View.OnClickListener() {
                public void onClick(View v) {
                    openBattery();
                }
            }));
            setupCard.addView(setupRow("③ 自启动", "华为/小米等需开自启动", new View.OnClickListener() {
                public void onClick(View v) {
                    openStartup();
                }
            }));
            root.addView(setupCard);

            // ---- 操作按钮 ----
            LinearLayout row1 = new LinearLayout(this);
            row1.setPadding(0, dp(this, 16), 0, 0);
            row1.addView(primaryBtn(this, "＋ 新建任务", new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(new Intent(me, EditActivity.class));
                }
            }), weight());
            row1.addView(ghostBtn(this, "导出任务", new View.OnClickListener() {
                public void onClick(View v) {
                    exportTasks();
                }
            }), weight());
            row1.addView(ghostBtn(this, "导入任务", new View.OnClickListener() {
                public void onClick(View v) {
                    importTasks();
                }
            }), weight());
            root.addView(row1);

            LinearLayout row2 = new LinearLayout(this);
            row2.setPadding(0, dp(this, 8), 0, 0);
            row2.addView(ghostBtn(this, "命令说明", new View.OnClickListener() {
                public void onClick(View v) {
                    dialog("命令说明", Help.commandsText(me));
                }
            }), weight());
            row2.addView(ghostBtn(this, "华为 / 各品牌设置", new View.OnClickListener() {
                public void onClick(View v) {
                    dialog("设置说明", Help.HUAWEI);
                }
            }), weight());
            root.addView(row2);

            TextView listTitle = titleTv(this, "我的任务", 16);
            listTitle.setPadding(0, dp(this, 20), 0, dp(this, 8));
            root.addView(listTitle);

            tasksBox = new LinearLayout(this);
            tasksBox.setOrientation(LinearLayout.VERTICAL);
            root.addView(tasksBox);

            setContentView(sv);
        }

        private LinearLayout.LayoutParams weight() {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            p.setMargins(dp(this, 4), 0, dp(this, 4), 0);
            return p;
        }

        private View setupRow(String name, String hint, View.OnClickListener go) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(this, 10), 0, dp(this, 10));
            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            txt.setLayoutParams(lp);
            TextView n = titleTv(this, name, 15);
            txt.addView(n);
            TextView h = bodyTv(this, hint, 12);
            txt.addView(h);
            row.addView(txt);
            Button b = miniBtn(this, "去设置 ›", go);
            row.addView(b);
            return row;
        }

        @Override
        protected void onResume() {
            super.onResume();
            refresh();
            Scheduler.scheduleAll(this);
        }

        private void refresh() {
            boolean running = AutoService.instance != null;
            boolean enabled = Help.isAccessibilityEnabled(this);
            if (running) {
                statusTv.setText("无障碍服务：✅ 运行中");
                statusTv.setTextColor(C_GREEN);
            } else if (enabled) {
                statusTv.setText("无障碍服务：⚠ 已开启但没在运行");
                statusTv.setTextColor(C_ORANGE);
            } else {
                statusTv.setText("无障碍服务：❌ 未开启（必须开启）");
                statusTv.setTextColor(C_RED);
            }

            List<Task> tasks = TaskStore.load(this);
            Collections.sort(tasks, new Comparator<Task>() {
                public int compare(Task a, Task b) {
                    if (a.hour != b.hour) return a.hour - b.hour;
                    return a.minute - b.minute;
                }
            });
            // 下一个任务
            Task next = null;
            long nextWhen = Long.MAX_VALUE;
            int todayCount = 0;
            for (Task t : tasks) {
                if (!t.enabled) continue;
                long w = Scheduler.nextTime(t);
                if (w > 0 && w < nextWhen) {
                    nextWhen = w;
                    next = t;
                }
                todayCount++;
            }
            StringBuilder sb = new StringBuilder();
            if (next != null) {
                sb.append("下个任务：「").append(next.name).append("」 ")
                        .append(new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(nextWhen)));
            } else {
                sb.append("暂无启用的定时任务");
            }
            sb.append("  ·  已启用 ").append(todayCount).append(" 个");
            if (!Scheduler.canExactAlarm(this)) {
                sb.append("\n⚠ 未开精确闹钟权限，定时可能不准：点这里去开 → 设置-应用-定时助手-闹钟和提醒");
            }
            nextTv.setText(sb.toString());

            tasksBox.removeAllViews();
            if (tasks.isEmpty()) {
                LinearLayout empty = new LinearLayout(this);
                empty.setOrientation(LinearLayout.VERTICAL);
                empty.setBackground(cardBg());
                empty.setPadding(dp(this, 16), dp(this, 20), dp(this, 16), dp(this, 20));
                TextView e1 = titleTv(this, "还没有任务", 16);
                e1.setGravity(Gravity.CENTER);
                empty.addView(e1);
                TextView e2 = bodyTv(this, "点「＋ 新建任务」开始。\n第一次使用请先完成上面三步设置，\n每个任务建议先点「测试」跑通一次。", 14);
                e2.setGravity(Gravity.CENTER);
                e2.setPadding(0, dp(this, 8), 0, 0);
                empty.addView(e2);
                tasksBox.addView(empty);
                return;
            }
            for (final Task t : tasks) {
                tasksBox.addView(taskCard(t));
                LinearLayout spacer = new LinearLayout(this);
                spacer.setMinimumHeight(dp(this, 10));
                tasksBox.addView(spacer);
            }
        }

        private View taskCard(final Task t) {
            final Activity me = this;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(cardBg());
            card.setPadding(dp(this, 16), dp(this, 12), dp(this, 16), dp(this, 12));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = titleTv(this, (t.enabled ? "" : "⏸ ") + t.name, 16);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            name.setLayoutParams(lp);
            top.addView(name);
            TextView time = titleTv(this, t.timeText(), 20);
            time.setTextColor(C_PRIMARY);
            top.addView(time);
            card.addView(top);

            TextView meta = bodyTv(this, t.daysText() + "  ·  "
                    + Step.parseScript(t.script).size() + " 个步骤", 13);
            meta.setPadding(0, dp(this, 4), 0, 0);
            card.addView(meta);

            long w = Scheduler.nextTime(t);
            TextView next = bodyTv(this, t.enabled && w > 0
                    ? "下次运行：" + new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(w))
                    : (t.enabled ? "未排期（请检查重复日期）" : "已停用"), 13);
            next.setPadding(0, dp(this, 2), 0, dp(this, 8));
            card.addView(next);

            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            Switch sw = new Switch(this);
            sw.setChecked(t.enabled);
            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    t.enabled = checked;
                    TaskStore.put(me, t);
                    Scheduler.schedule(me, t);
                    refresh();
                    Toast.makeText(me, checked ? "已启用「" + t.name + "」" : "已停用「" + t.name + "」",
                            Toast.LENGTH_SHORT).show();
                }
            });
            row.addView(sw);
            row.addView(miniBtn(this, "▶ 立即执行", new View.OnClickListener() {
                public void onClick(View v) {
                    if (!Scheduler.runNow(me, t.id)) {
                        new AlertDialog.Builder(me)
                                .setMessage("无障碍服务没有运行。请先点「① 无障碍」开启「定时助手」后再执行。")
                                .setPositiveButton("好", null).show();
                    } else {
                        Toast.makeText(me, "开始执行「" + t.name + "」，执行记录可在编辑页查看", Toast.LENGTH_LONG).show();
                    }
                }
            }));
            row.addView(miniBtn(this, "编辑", new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(me, EditActivity.class);
                    i.putExtra("id", t.id);
                    startActivity(i);
                }
            }));
            row.addView(miniBtn(this, "复制", new View.OnClickListener() {
                public void onClick(View v) {
                    Task copy = TaskStore.duplicate(me, t.id);
                    Scheduler.schedule(me, copy);
                    refresh();
                    Toast.makeText(me, "已复制为「" + copy.name + "」（默认不启用）", Toast.LENGTH_SHORT).show();
                }
            }));
            row.addView(miniBtn(this, "删除", new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(me).setMessage("确定删除「" + t.name + "」？")
                            .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface d, int w2) {
                                    Scheduler.cancel(me, t.id);
                                    TaskStore.delete(me, t.id);
                                    refresh();
                                }
                            })
                            .setNegativeButton("取消", null).show();
                }
            }));
            card.addView(row);
            return card;
        }

        private void dialog(String title, String msg) {
            TextView tv = new TextView(this);
            tv.setText(msg);
            tv.setTextSize(14);
            tv.setPadding(dp(this, 20), dp(this, 8), dp(this, 20), dp(this, 8));
            ScrollView sv = new ScrollView(this);
            sv.addView(tv);
            new AlertDialog.Builder(this).setTitle(title).setView(sv)
                    .setPositiveButton("知道了", null).show();
        }

        private void exportTasks() {
            String json = TaskStore.exportJson(this);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("autotask-tasks", json));
            int n = TaskStore.load(this).size();
            new AlertDialog.Builder(this).setTitle("导出任务（已复制到剪贴板）")
                    .setMessage("共 " + n + " 个任务，JSON 已复制到剪贴板，粘贴到备忘录或发给自己保存即可。\n\n" + json)
                    .setPositiveButton("知道了", null).show();
        }

        private void importTasks() {
            final Activity me = this;
            final EditText et = new EditText(this);
            et.setHint("粘贴导出的任务 JSON");
            et.setMinLines(6);
            et.setGravity(Gravity.TOP | Gravity.START);
            et.setPadding(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 8));
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                    && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (cs != null) et.setText(cs.toString());
            }
            new AlertDialog.Builder(this).setTitle("导入任务")
                    .setMessage("从剪贴板粘贴之前导出的 JSON（已自动填入剪贴板内容，可修改）。导入的任务会当作新任务加入，不会覆盖现有的。")
                    .setView(et)
                    .setPositiveButton("导入", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            try {
                                int n = TaskStore.importJson(me, et.getText().toString());
                                Scheduler.scheduleAll(me);
                                refresh();
                                Toast.makeText(me, "成功导入 " + n + " 个任务", Toast.LENGTH_LONG).show();
                            } catch (Exception e) {
                                new AlertDialog.Builder(me).setTitle("导入失败")
                                        .setMessage(e.getMessage())
                                        .setPositiveButton("知道了", null).show();
                            }
                        }
                    })
                    .setNegativeButton("取消", null).show();
        }

        private void openAccessibility() {
            Toast.makeText(this, "找到「定时助手」并开启", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }

        private void openBattery() {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                } catch (Exception ignored) {
                    openAppDetails();
                }
            }
        }

        private void openStartup() {
            String[][] comps = {
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"},
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            };
            for (String[] c : comps) {
                try {
                    Intent i = new Intent();
                    i.setComponent(new ComponentName(c[0], c[1]));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    Toast.makeText(this, "找到「定时助手」：关闭自动管理，打开三个开关", Toast.LENGTH_LONG).show();
                    return;
                } catch (Exception ignored) {
                }
            }
            Toast.makeText(this, "请手动进入：设置 → 应用和服务 → 应用启动管理", Toast.LENGTH_LONG).show();
            openAppDetails();
        }

        private void openAppDetails() {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
        }
    }

    // =====================================================================
    // 编辑任务（2.0：可视化步骤列表 + 原始脚本入口 + 运行历史）
    // =====================================================================
    public static class EditActivity extends Activity {
        private Task task;
        private List<Step> steps = new ArrayList<>();
        private EditText nameEt;
        private Button timeBtn;
        private CheckBox enabledCb;
        private CheckBox stopOnFailCb;
        private final CheckBox[] dayCbs = new CheckBox[7];
        private LinearLayout stepsBox;
        private TextView logTv;
        private TextView historyTv;
        private static final String[] DAY_NAMES = {"一", "二", "三", "四", "五", "六", "日"};

        private TextView label(String s) {
            TextView tv = new TextView(this);
            tv.setText(s);
            tv.setTextSize(14);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(C_TEXT);
            tv.setPadding(0, dp(this, 16), 0, dp(this, 6));
            return tv;
        }

        private void toast(String s) {
            Toast.makeText(this, s, Toast.LENGTH_LONG).show();
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            final EditActivity me = this;
            int id = getIntent().getIntExtra("id", 0);
            task = id == 0 ? null : TaskStore.get(this, id);
            if (task == null) {
                task = new Task();
                task.script = Help.DEFAULT_SCRIPT;
            }
            steps = Step.parseScript(task.script);
            setTitle(task.id == 0 ? "新建任务" : "编辑任务");

            ScrollView sv = new ScrollView(this);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 40));
            root.setBackgroundColor(C_BG);
            sv.addView(root);

            root.addView(label("任务名称"));
            nameEt = new EditText(this);
            nameEt.setSingleLine(true);
            nameEt.setText(task.name);
            nameEt.setBackground(cardBg());
            nameEt.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
            root.addView(nameEt);

            root.addView(label("执行时间"));
            timeBtn = new Button(this);
            updateTimeBtn();
            timeBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new TimePickerDialog(me, new TimePickerDialog.OnTimeSetListener() {
                        public void onTimeSet(android.widget.TimePicker tp, int h, int m) {
                            task.hour = h;
                            task.minute = m;
                            updateTimeBtn();
                        }
                    }, task.hour, task.minute, true).show();
                }
            });
            root.addView(timeBtn);

            enabledCb = new CheckBox(this);
            enabledCb.setText("启用这个任务");
            enabledCb.setChecked(task.enabled);
            root.addView(enabledCb);

            stopOnFailCb = new CheckBox(this);
            stopOnFailCb.setText("某一步失败后停止任务（不勾选则继续执行后面的步骤）");
            stopOnFailCb.setChecked(task.stopOnFail);
            root.addView(stopOnFailCb);

            root.addView(label("重复（点星期切换）"));
            LinearLayout days = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                CheckBox cb = new CheckBox(this);
                cb.setText(DAY_NAMES[i]);
                cb.setChecked((task.days & (1 << i)) != 0);
                dayCbs[i] = cb;
                days.addView(cb, weight());
            }
            root.addView(days);

            root.addView(label("操作步骤（点「+ 添加步骤」选命令，不用手输）"));
            stepsBox = new LinearLayout(this);
            stepsBox.setOrientation(LinearLayout.VERTICAL);
            root.addView(stepsBox);
            rebuildSteps();

            root.addView(primaryBtn(this, "＋ 添加步骤", new View.OnClickListener() {
                public void onClick(View v) {
                    StepPicker.showPicker(me, new StepPicker.OnStepChosen() {
                        public void onStep(Step s) {
                            steps.add(s);
                            rebuildSteps();
                        }
                    });
                }
            }));

            LinearLayout row1 = new LinearLayout(this);
            row1.setPadding(0, dp(this, 12), 0, 0);
            row1.addView(ghostBtn(this, "查看 / 编辑原始脚本", new View.OnClickListener() {
                public void onClick(View v) {
                    showRawScript();
                }
            }), weight());
            row1.addView(ghostBtn(this, "命令说明", new View.OnClickListener() {
                public void onClick(View v) {
                    TextView tv = new TextView(me);
                    tv.setText(Help.commandsText(me));
                    tv.setTextSize(14);
                    tv.setPadding(dp(me, 20), dp(me, 8), dp(me, 20), dp(me, 8));
                    ScrollView s2 = new ScrollView(me);
                    s2.addView(tv);
                    new AlertDialog.Builder(me).setTitle("命令说明").setView(s2)
                            .setPositiveButton("知道了", null).show();
                }
            }), weight());
            root.addView(row1);

            LinearLayout row2 = new LinearLayout(this);
            row2.setPadding(0, dp(this, 12), 0, 0);
            row2.addView(primaryBtn(this, "💾 保存", new View.OnClickListener() {
                public void onClick(View v) {
                    if (save()) finish();
                }
            }), weight());
            row2.addView(ghostBtn(this, "▶ 测试（10秒后）", new View.OnClickListener() {
                public void onClick(View v) {
                    test();
                }
            }), weight());
            root.addView(row2);

            root.addView(ghostBtn(this, "🗑 删除任务", new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete();
                }
            }));

            root.addView(label("运行历史（最近 20 次）"));
            historyTv = new TextView(this);
            historyTv.setTypeface(Typeface.MONOSPACE);
            historyTv.setTextSize(12);
            historyTv.setTextColor(C_MUTED);
            historyTv.setBackground(cardBg());
            historyTv.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
            root.addView(historyTv);
            root.addView(miniBtn(this, "刷新历史", new View.OnClickListener() {
                public void onClick(View v) {
                    refreshHistory();
                    refreshLog();
                }
            }));
            root.addView(miniBtn(this, "清空运行记录", new View.OnClickListener() {
                public void onClick(View v) {
                    TaskStore.clearHistory(me, task.id);
                    refreshHistory();
                    refreshLog();
                    toast("运行记录已清空");
                }
            }));

            root.addView(label("上次运行记录（点击刷新）"));
            logTv = new TextView(this);
            logTv.setTypeface(Typeface.MONOSPACE);
            logTv.setTextSize(12);
            logTv.setTextIsSelectable(true);
            logTv.setBackground(cardBg());
            logTv.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
            logTv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    refreshLog();
                }
            });
            root.addView(logTv);

            setContentView(sv);
        }

        private LinearLayout.LayoutParams weight() {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            p.setMargins(dp(this, 4), 0, dp(this, 4), 0);
            return p;
        }

        /** 重建步骤列表 UI。 */
        private void rebuildSteps() {
            stepsBox.removeAllViews();
            if (steps.isEmpty()) {
                TextView empty = bodyTv(this, "还没有步骤，点「＋ 添加步骤」选第一个命令。", 14);
                empty.setPadding(dp(this, 4), dp(this, 8), dp(this, 4), dp(this, 8));
                stepsBox.addView(empty);
                return;
            }
            for (int i = 0; i < steps.size(); i++) {
                stepsBox.addView(stepCard(i, steps.get(i)));
                LinearLayout sp = new LinearLayout(this);
                sp.setMinimumHeight(dp(this, 8));
                stepsBox.addView(sp);
            }
        }

        private View stepCard(final int index, final Step step) {
            final EditActivity me = this;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(cardBg());
            card.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView num = new TextView(this);
            num.setText(String.valueOf(index + 1));
            num.setTextSize(13);
            num.setTextColor(Color.WHITE);
            num.setBackground(pillBg(C_PRIMARY));
            num.setPadding(dp(this, 8), dp(this, 4), dp(this, 8), dp(this, 4));
            top.addView(num);
            TextView title = titleTv(this, "  " + step.title(), 15);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            title.setLayoutParams(lp);
            top.addView(title);
            card.addView(top);

            TextView sum = bodyTv(this, step.summary(), 13);
            sum.setPadding(dp(this, 4), dp(this, 6), dp(this, 4), dp(this, 6));
            card.addView(sum);

            LinearLayout row = new LinearLayout(this);
            row.addView(miniBtn(this, "↑", new View.OnClickListener() {
                public void onClick(View v) {
                    if (index > 0) {
                        Collections.swap(steps, index, index - 1);
                        rebuildSteps();
                    }
                }
            }));
            row.addView(miniBtn(this, "↓", new View.OnClickListener() {
                public void onClick(View v) {
                    if (index < steps.size() - 1) {
                        Collections.swap(steps, index, index + 1);
                        rebuildSteps();
                    }
                }
            }));
            row.addView(miniBtn(this, "编辑", new View.OnClickListener() {
                public void onClick(View v) {
                    if (step.custom) {
                        StepPicker.showParamForm(me, "自定义", step.args, new StepPicker.OnStepChosen() {
                            public void onStep(Step s) {
                                steps.set(index, s);
                                rebuildSteps();
                            }
                        });
                    } else {
                        StepPicker.showParamForm(me, step.cmd, step.args, new StepPicker.OnStepChosen() {
                            public void onStep(Step s) {
                                steps.set(index, s);
                                rebuildSteps();
                            }
                        });
                    }
                }
            }));
            row.addView(miniBtn(this, "删除", new View.OnClickListener() {
                public void onClick(View v) {
                    steps.remove(index);
                    rebuildSteps();
                }
            }));
            card.addView(row);
            return card;
        }

        /** 原始脚本入口：高级用户直接改文本，保存时解析回步骤列表。 */
        private void showRawScript() {
            final EditActivity me = this;
            final EditText et = new EditText(this);
            et.setText(Step.toScript(steps));
            et.setTypeface(Typeface.MONOSPACE);
            et.setTextSize(14);
            et.setGravity(Gravity.TOP | Gravity.START);
            et.setMinLines(12);
            et.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            et.setHorizontallyScrolling(false);
            et.setPadding(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 8));
            ScrollView sv = new ScrollView(this);
            sv.addView(et);
            new AlertDialog.Builder(this).setTitle("原始脚本（每行一条命令）")
                    .setView(sv)
                    .setPositiveButton("应用到步骤列表", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            List<Step> parsed = Step.parseScript(et.getText().toString());
                            steps = parsed;
                            rebuildSteps();
                            toast("已同步到步骤列表（不认识的行保留为“自定义命令”，不会丢）");
                        }
                    })
                    .setNegativeButton("取消", null).show();
        }

        @Override
        protected void onResume() {
            super.onResume();
            refreshLog();
            refreshHistory();
        }

        private void refreshLog() {
            logTv.setText(task.id == 0 ? "（还没运行过）" : TaskStore.getLog(this, task.id));
        }

        private void refreshHistory() {
            if (task.id == 0) {
                historyTv.setText("（新任务还没有运行历史）");
                return;
            }
            List<String> h = TaskStore.getHistory(this, task.id);
            if (h.isEmpty()) {
                historyTv.setText("（还没有运行历史）");
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (String s : h) sb.append("• ").append(s).append("\n");
            historyTv.setText(sb.toString());
        }

        private void updateTimeBtn() {
            timeBtn.setText("⏰ " + task.timeText() + "   （点击修改）");
        }

        private void collect() {
            String n = nameEt.getText().toString().trim();
            task.name = n.isEmpty() ? "未命名任务" : n;
            task.enabled = enabledCb.isChecked();
            task.stopOnFail = stopOnFailCb.isChecked();
            int d = 0;
            for (int i = 0; i < 7; i++) {
                if (dayCbs[i].isChecked()) d |= (1 << i);
            }
            task.days = d;
            task.script = Step.toScript(steps);
        }

        private boolean save() {
            collect();
            if (task.days == 0) {
                toast("请至少勾选一天");
                return false;
            }
            if (steps.isEmpty()) {
                toast("请至少添加一个步骤");
                return false;
            }
            TaskStore.put(this, task);
            Scheduler.schedule(this, task);
            setTitle("编辑任务");
            if (task.enabled) {
                long w = Scheduler.nextTime(task);
                String when = w > 0 ? new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(w)) : "未排期";
                toast("已保存，下次运行：" + when);
            } else {
                toast("已保存（未启用）");
            }
            return true;
        }

        private void test() {
            if (!save()) return;
            if (AutoService.instance == null) {
                new AlertDialog.Builder(this)
                        .setMessage("无障碍服务没有运行。请回到首页点「① 无障碍」，开启「定时助手」后再测试。")
                        .setPositiveButton("好", null).show();
                return;
            }
            Scheduler.scheduleTest(this, task.id, 10);
            toast("10 秒后开始执行。想测试亮屏和解锁，现在按电源键锁屏即可。");
        }

        private void confirmDelete() {
            if (task.id == 0) {
                finish();
                return;
            }
            final EditActivity me = this;
            new AlertDialog.Builder(this).setMessage("确定删除「" + task.name + "」？")
                    .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            Scheduler.cancel(me, task.id);
                            TaskStore.delete(me, task.id);
                            finish();
                        }
                    })
                    .setNegativeButton("取消", null).show();
        }
    }
}
