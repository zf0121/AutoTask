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
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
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
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 定时助手：全部代码都在这一个文件里 */
public final class App {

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

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("hour", hour);
            o.put("minute", minute);
            o.put("enabled", enabled);
            o.put("days", days);
            o.put("script", script);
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
            return t;
        }

        public String timeText() {
            return String.format(Locale.US, "%02d:%02d", hour, minute);
        }

        public String daysText() {
            if (days == 0x7F) return "每天";
            if (days == 0x1F) return "工作日";
            if (days == 0x60) return "周末";
            String[] n = {"一", "二", "三", "四", "五", "六", "日"};
            StringBuilder sb = new StringBuilder("周");
            for (int i = 0; i < 7; i++) {
                if ((days & (1 << i)) != 0) sb.append(n[i]);
            }
            return sb.toString();
        }
    }

    // =====================================================================
    // 保存任务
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
                    list.add(Task.fromJson(arr.getJSONObject(i)));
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
            sp(c).edit().putString("tasks", arr.toString()).commit();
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
                sp(c).edit().putInt("next_id", next + 1).commit();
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

        public static synchronized void delete(Context c, int id) {
            List<Task> list = load(c);
            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.get(i).id == id) list.remove(i);
            }
            saveAll(c, list);
            sp(c).edit().remove("log_" + id).commit();
        }

        public static void saveLog(Context c, int id, String log) {
            sp(c).edit().putString("log_" + id, log).commit();
        }

        public static String getLog(Context c, int id) {
            return sp(c).getString("log_" + id, "（还没运行过）");
        }
    }

    // =====================================================================
    // 闹钟调度（AlarmClock 级别，休眠也能准时触发）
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
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, t.hour);
            cal.set(Calendar.MINUTE, t.minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            for (int i = 0; i < 9; i++) {
                int dow = cal.get(Calendar.DAY_OF_WEEK); // 周日=1 ... 周六=7
                int bit = (dow + 5) % 7;                 // 周一=0 ... 周日=6
                if (cal.getTimeInMillis() > now && (t.days & (1 << bit)) != 0) {
                    return cal.getTimeInMillis();
                }
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
            return cal.getTimeInMillis();
        }

        public static void schedule(Context c, Task t) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            PendingIntent pi = runIntent(c, t.id, false);
            am.cancel(pi);
            if (!t.enabled || t.days == 0) return;
            long when = nextTime(t);
            PendingIntent show = PendingIntent.getActivity(c, 0,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            try {
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), pi);
            } catch (SecurityException e) {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            }
        }

        public static void cancel(Context c, int id) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            am.cancel(runIntent(c, id, false));
            am.cancel(runIntent(c, id, true));
        }

        public static void scheduleAll(Context c) {
            for (Task t : TaskStore.load(c)) schedule(c, t);
        }

        public static void scheduleTest(Context c, int id, int seconds) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            long when = System.currentTimeMillis() + seconds * 1000L;
            PendingIntent pi = runIntent(c, id, true);
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } catch (SecurityException e) {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            }
        }
    }

    // =====================================================================
    // 到点触发
    // =====================================================================
    public static class AlarmReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            int id = intent.getIntExtra(Scheduler.EXTRA_ID, -1);
            boolean test = intent.getBooleanExtra(Scheduler.EXTRA_TEST, false);
            Task t = TaskStore.get(c, id);
            if (t == null) return;
            if (!test) {
                Scheduler.schedule(c, t); // 先排好下一次
                if (!t.enabled) return;
            }

            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autotask:run");
            wl.acquire(15 * 60 * 1000L);

            AutoService s = AutoService.instance;
            if (s == null) {
                String msg = "无障碍服务没有运行，任务「" + t.name + "」没有执行。\n"
                        + "请打开「定时助手」，点「① 无障碍」重新开启。华为系统有时会自动把它关掉。";
                TaskStore.saveLog(c, t.id, msg);
                Notifier.show(c, "任务未执行：" + t.name, msg);
                wl.release();
                return;
            }
            s.runTask(t, wl);
        }
    }

    /** 开机或更新后重新设置闹钟 */
    public static class BootReceiver extends BroadcastReceiver {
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
    // 无障碍服务：执行点击、滑动、启动应用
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
                            if (wl != null && wl.isHeld()) wl.release();
                        }
                    }
                }
            }, "task-" + t.id).start();
        }
    }

    // =====================================================================
    // 脚本执行器
    // =====================================================================
    public static class ScriptRunner {
        private final AutoService s;
        private final Task t;
        private final StringBuilder out = new StringBuilder();
        private PowerManager.WakeLock screenLock;
        private final int W, H;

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

        public void run() {
            log("开始执行「" + t.name + "」 屏幕 " + W + "x" + H);
            String[] lines = t.script.split("\n");
            int n = 0;
            try {
                for (String raw : lines) {
                    String line = raw.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    n++;
                    try {
                        exec(line.split("\\s+"));
                    } catch (InterruptedException ie) {
                        throw ie;
                    } catch (Exception e) {
                        log("✗ 第" + n + "条「" + line + "」失败：" + e.getMessage());
                    }
                    Thread.sleep(300);
                }
                log("全部执行完毕");
            } catch (InterruptedException e) {
                log("被中断");
            } finally {
                if (screenLock != null && screenLock.isHeld()) screenLock.release();
                TaskStore.saveLog(s, t.id, out.toString());
            }
        }

        private void exec(String[] a) throws Exception {
            String cmd = a[0];
            switch (cmd) {
                case "亮屏":
                case "唤醒":
                    wake();
                    break;
                case "上滑解锁":
                case "解锁":
                    unlock();
                    break;
                case "启动":
                case "打开":
                    launch(rest(a, 1));
                    break;
                case "点击":
                    tap(f(a, 1), f(a, 2), 60);
                    break;
                case "长按":
                    tap(f(a, 1), f(a, 2), dur(a, 3, 800));
                    break;
                case "滑动":
                    swipe(f(a, 1), f(a, 2), f(a, 3), f(a, 4), dur(a, 5, 400));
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
                    clickText(rest(a, 1), 10);
                    break;
                case "等待文字":
                    waitText(rest(a, 1), 30);
                    break;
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
                case "锁屏":
                    if (Build.VERSION.SDK_INT < 28) throw new Exception("系统版本太低，不支持锁屏");
                    global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
                    break;
                case "重复": {
                    int times = (int) f(a, 1);
                    if (a.length < 3) throw new Exception("重复后面要写命令，如：重复 5 上滑");
                    String[] sub = Arrays.copyOfRange(a, 2, a.length);
                    for (int i = 0; i < times; i++) {
                        exec(sub);
                        Thread.sleep(1000);
                    }
                    break;
                }
                default:
                    throw new Exception("不认识的命令「" + cmd + "」");
            }
            log("✓ " + rest(a, 0));
        }

        private static float f(String[] a, int i) throws Exception {
            if (i >= a.length) throw new Exception("缺少参数");
            try {
                return Float.parseFloat(a[i]);
            } catch (NumberFormatException e) {
                throw new Exception("参数「" + a[i] + "」不是数字");
            }
        }

        private static long dur(String[] a, int i, long def) throws Exception {
            return i < a.length ? (long) f(a, i) : def;
        }

        private static String rest(String[] a, int from) throws Exception {
            if (from >= a.length) throw new Exception("缺少参数");
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < a.length; i++) {
                if (i > from) sb.append(' ');
                sb.append(a[i]);
            }
            return sb.toString();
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
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
                    if (name.equals(r.loadLabel(pm).toString())) {
                        it = pm.getLaunchIntentForPackage(r.activityInfo.packageName);
                        break;
                    }
                }
            }
            if (it == null) throw new Exception("找不到应用「" + name + "」");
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

        private void gesture(Path p, long ms) throws Exception {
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
            if (!sent) throw new Exception("手势发送失败");
            latch.await(ms + 3000, TimeUnit.MILLISECONDS);
            if (!ok[0]) throw new Exception("手势被系统取消");
        }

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
                List<AccessibilityNodeInfo> l = r.findAccessibilityNodeInfosByText(txt);
                if (l == null) continue;
                for (AccessibilityNodeInfo n : l) {
                    if (n.isVisibleToUser()) return n;
                }
            }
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

        private void clickText(String txt, int timeoutSec) throws Exception {
            AccessibilityNodeInfo n = waitText(txt, timeoutSec);
            AccessibilityNodeInfo c = n;
            while (c != null && !c.isClickable()) c = c.getParent();
            if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
            Rect b = new Rect();
            n.getBoundsInScreen(b);
            tap(b.centerX(), b.centerY(), 60);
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
                "# 每行一条命令，# 开头是注释（不执行）\n"
                + "亮屏\n"
                + "等待 1\n"
                + "上滑解锁\n"
                + "等待 1\n"
                + "# 点下方「插入应用」可自动填写包名\n"
                + "启动 微信\n"
                + "等待 8\n"
                + "# 点击 540 1200\n"
                + "# 点击文字 发现\n"
                + "# 重复 3 上滑\n"
                + "# 主页\n";

        public static final String COMMANDS =
                "每行一条命令，# 开头为注释。\n\n"
                + "亮屏\n    唤醒屏幕（任务期间保持亮屏）\n\n"
                + "上滑解锁\n    在无密码锁屏上自动上滑\n\n"
                + "启动 应用名或包名\n    例：启动 微信\n    例：启动 com.tencent.mm\n\n"
                + "等待 秒数\n    例：等待 5   （可写 0.5）\n\n"
                + "点击 x y\n    例：点击 540 1200\n\n"
                + "长按 x y [毫秒]\n    默认 800 毫秒\n\n"
                + "滑动 x1 y1 x2 y2 [毫秒]\n    例：滑动 540 1800 540 600 400\n\n"
                + "上滑 / 下滑 / 左滑 / 右滑 [毫秒]\n    在屏幕中间滑动\n\n"
                + "点击文字 文字\n    找到屏幕上的文字并点它（最多等10秒）\n\n"
                + "等待文字 文字\n    等这个文字出现（最多30秒）\n\n"
                + "返回 / 主页 / 最近 / 通知栏 / 锁屏\n\n"
                + "重复 次数 命令\n    例：重复 5 上滑   （每次间隔1秒）\n\n"
                + "【查坐标】设置 → 系统和更新 → 开发人员选项 → 打开「指针位置」，"
                + "手指按住屏幕时顶部会显示 X、Y。\n"
                + "你的屏幕：宽 1080，高 2340，左上角是 0 0。";

        public static final String HUAWEI =
                "华为/荣耀手机必须做的设置：\n\n"
                + "1. 无障碍：设置 → 辅助功能 → 无障碍 → 定时助手 → 开启\n\n"
                + "2. 自启动：设置 → 应用和服务 → 应用启动管理 → 定时助手 → 关闭「自动管理」，"
                + "打开「允许自启动、允许关联启动、允许后台活动」\n\n"
                + "3. 电池优化：首页点「② 电池优化」→ 允许\n\n"
                + "4. 锁定后台：打开最近任务，把「定时助手」卡片往下拉，出现小锁\n\n"
                + "5. 锁屏密码：设置 → 生物识别和密码 → 关闭锁屏密码"
                + "（系统不允许任何软件自动输入密码，这一步无法绕过）\n\n"
                + "6. 如果某天任务没执行：先看首页无障碍状态，华为有时会自动关掉它，重新打开即可。\n\n"
                + "建议：每个任务先点「测试」确认能跑通，再等定时。";

        public static boolean isAccessibilityEnabled(Context c) {
            String s = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(c.getPackageName() + "/");
        }
    }

    // =====================================================================
    // 界面工具
    // =====================================================================
    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static Button btn(Context c, String text, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    // =====================================================================
    // 首页
    // =====================================================================
    public static class MainActivity extends Activity {
        private TextView status;
        private ListView listView;
        private List<Task> tasks = new ArrayList<>();

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            setTitle("定时助手");
            final Activity me = this;

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));

            status = new TextView(this);
            status.setTextSize(16);
            status.setPadding(0, 0, 0, dp(this, 8));
            root.addView(status);

            LinearLayout row1 = new LinearLayout(this);
            row1.addView(btn(this, "① 无障碍", new View.OnClickListener() {
                public void onClick(View v) { openAccessibility(); }
            }), weight());
            row1.addView(btn(this, "② 电池优化", new View.OnClickListener() {
                public void onClick(View v) { openBattery(); }
            }), weight());
            row1.addView(btn(this, "③ 自启动", new View.OnClickListener() {
                public void onClick(View v) { openStartup(); }
            }), weight());
            root.addView(row1);

            LinearLayout row2 = new LinearLayout(this);
            row2.addView(btn(this, "＋ 新建任务", new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(new Intent(me, EditActivity.class));
                }
            }), weight());
            row2.addView(btn(this, "华为设置说明", new View.OnClickListener() {
                public void onClick(View v) { dialog("华为设置说明", Help.HUAWEI); }
            }), weight());
            row2.addView(btn(this, "命令说明", new View.OnClickListener() {
                public void onClick(View v) { dialog("命令说明", Help.COMMANDS); }
            }), weight());
            root.addView(row2);

            TextView empty = new TextView(this);
            empty.setText("\n还没有任务，点「＋ 新建任务」开始。\n\n第一次使用请先完成上面 ①②③ 三项设置。");
            empty.setTextSize(15);
            root.addView(empty);

            listView = new ListView(this);
            listView.setEmptyView(empty);
            listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                    Intent i = new Intent(me, EditActivity.class);
                    i.putExtra("id", tasks.get(pos).id);
                    startActivity(i);
                }
            });
            root.addView(listView, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

            setContentView(root);
        }

        @Override
        protected void onResume() {
            super.onResume();
            if (AutoService.instance != null) {
                status.setText("无障碍服务：✅ 运行中");
                status.setTextColor(0xFF2E7D32);
            } else if (Help.isAccessibilityEnabled(this)) {
                status.setText("无障碍服务：⚠ 已开启但没在运行，请点「① 无障碍」关掉再重新打开");
                status.setTextColor(0xFFE65100);
            } else {
                status.setText("无障碍服务：❌ 未开启（必须开启，任务才能执行）");
                status.setTextColor(0xFFC62828);
            }

            tasks = TaskStore.load(this);
            List<String> items = new ArrayList<>();
            for (Task t : tasks) {
                items.add((t.enabled ? "✅ " : "⏸ ") + t.timeText() + "   " + t.daysText() + "\n" + t.name);
            }
            listView.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items));
            Scheduler.scheduleAll(this);
        }

        private void dialog(String title, String msg) {
            new AlertDialog.Builder(this).setTitle(title).setMessage(msg)
                    .setPositiveButton("知道了", null).show();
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
    // 编辑任务
    // =====================================================================
    public static class EditActivity extends Activity {
        private Task task;
        private EditText nameEt, scriptEt;
        private Button timeBtn;
        private CheckBox enabledCb;
        private final CheckBox[] dayCbs = new CheckBox[7];
        private TextView logTv;
        private static final String[] DAY_NAMES = {"一", "二", "三", "四", "五", "六", "日"};

        private TextView label(String s) {
            TextView tv = new TextView(this);
            tv.setText(s);
            tv.setTextSize(14);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(0, dp(this, 14), 0, dp(this, 4));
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
            setTitle(task.id == 0 ? "新建任务" : "编辑任务");

            ScrollView sv = new ScrollView(this);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(this, 14), dp(this, 6), dp(this, 14), dp(this, 40));
            sv.addView(root);

            root.addView(label("任务名称"));
            nameEt = new EditText(this);
            nameEt.setSingleLine(true);
            nameEt.setText(task.name);
            root.addView(nameEt);

            root.addView(label("执行时间"));
            timeBtn = new Button(this);
            updateTimeBtn();
            timeBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new TimePickerDialog(me, new TimePickerDialog.OnTimeSetListener() {
                        public void onTimeSet(TimePicker tp, int h, int m) {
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

            root.addView(label("重复（勾选星期几执行）"));
            LinearLayout days = new LinearLayout(this);
            for (int i = 0; i < 7; i++) {
                CheckBox cb = new CheckBox(this);
                cb.setText(DAY_NAMES[i]);
                cb.setChecked((task.days & (1 << i)) != 0);
                dayCbs[i] = cb;
                days.addView(cb, weight());
            }
            root.addView(days);

            root.addView(label("操作步骤（每行一条命令）"));
            scriptEt = new EditText(this);
            scriptEt.setText(task.script);
            scriptEt.setTypeface(Typeface.MONOSPACE);
            scriptEt.setTextSize(15);
            scriptEt.setGravity(Gravity.TOP | Gravity.START);
            scriptEt.setMinLines(12);
            scriptEt.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            scriptEt.setHorizontallyScrolling(false);
            root.addView(scriptEt);

            LinearLayout row1 = new LinearLayout(this);
            row1.addView(btn(this, "插入应用", new View.OnClickListener() {
                public void onClick(View v) { pickApp(); }
            }), weight());
            row1.addView(btn(this, "命令说明", new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(me).setTitle("命令说明")
                            .setMessage(Help.COMMANDS).setPositiveButton("知道了", null).show();
                }
            }), weight());
            root.addView(row1);

            LinearLayout row2 = new LinearLayout(this);
            row2.addView(btn(this, "💾 保存", new View.OnClickListener() {
                public void onClick(View v) {
                    if (save()) finish();
                }
            }), weight());
            row2.addView(btn(this, "▶ 测试（10秒后）", new View.OnClickListener() {
                public void onClick(View v) { test(); }
            }), weight());
            root.addView(row2);

            root.addView(btn(this, "🗑 删除任务", new View.OnClickListener() {
                public void onClick(View v) { confirmDelete(); }
            }));

            root.addView(label("上次运行记录（点击刷新）"));
            logTv = new TextView(this);
            logTv.setTypeface(Typeface.MONOSPACE);
            logTv.setTextSize(12);
            logTv.setTextIsSelectable(true);
            logTv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { refreshLog(); }
            });
            root.addView(logTv);

            setContentView(sv);
        }

        @Override
        protected void onResume() {
            super.onResume();
            refreshLog();
        }

        private void refreshLog() {
            logTv.setText(task.id == 0 ? "（还没运行过）" : TaskStore.getLog(this, task.id));
        }

        private void updateTimeBtn() {
            timeBtn.setText("⏰ " + task.timeText() + "   （点击修改）");
        }

        private void collect() {
            String n = nameEt.getText().toString().trim();
            task.name = n.isEmpty() ? "未命名任务" : n;
            task.enabled = enabledCb.isChecked();
            int d = 0;
            for (int i = 0; i < 7; i++) {
                if (dayCbs[i].isChecked()) d |= (1 << i);
            }
            task.days = d;
            task.script = scriptEt.getText().toString();
        }

        private boolean save() {
            collect();
            if (task.days == 0) {
                toast("请至少勾选一天");
                return false;
            }
            TaskStore.put(this, task);
            Scheduler.schedule(this, task);
            setTitle("编辑任务");
            if (task.enabled) {
                String when = new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA)
                        .format(new Date(Scheduler.nextTime(task)));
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

        private void pickApp() {
            PackageManager pm = getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
            final List<String[]> apps = new ArrayList<>();
            for (ResolveInfo r : list) {
                apps.add(new String[]{r.loadLabel(pm).toString(), r.activityInfo.packageName});
            }
            final Collator col = Collator.getInstance(Locale.CHINA);
            Collections.sort(apps, new Comparator<String[]>() {
                public int compare(String[] x, String[] y) { return col.compare(x[0], y[0]); }
            });
            String[] labels = new String[apps.size()];
            for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i)[0];
            new AlertDialog.Builder(this).setTitle("选择要启动的应用")
                    .setItems(labels, new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            String[] a = apps.get(which);
                            insertLine("# " + a[0] + "\n启动 " + a[1]);
                        }
                    }).show();
        }

        private void insertLine(String s) {
            Editable e = scriptEt.getText();
            int pos = scriptEt.getSelectionStart();
            if (pos < 0 || pos > e.length()) pos = e.length();
            String pre = (pos > 0 && e.charAt(pos - 1) != '\n') ? "\n" : "";
            e.insert(pos, pre + s + "\n");
        }
    }
}
