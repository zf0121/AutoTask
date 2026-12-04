package com.diy.autotask;

import android.Manifest;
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
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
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
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 定时助手 3.0：全部代码仍在这一个文件里（无第三方依赖）。
 * 3.0 重点：首次设置向导（自动检测）、模板新建、屏幕取点/取文字、
 * 运行时悬浮进度条 + 停止按钮、每一步的运行结果和排错提示。
 */
public final class App {

    // =====================================================================
    // 视觉：颜色 + 小工具
    // =====================================================================
    static final int C_PRIMARY = 0xFF2563EB;
    static final int C_PRIMARY_SOFT = 0xFFE8EFFE;
    static final int C_BG = 0xFFF4F6FA;
    static final int C_CARD = 0xFFFFFFFF;
    static final int C_TEXT = 0xFF111827;
    static final int C_MUTED = 0xFF6B7280;
    static final int C_LINE = 0xFFE5E7EB;
    static final int C_GREEN = 0xFF16A34A;
    static final int C_GREEN_SOFT = 0xFFE7F6EC;
    static final int C_ORANGE = 0xFFEA580C;
    static final int C_ORANGE_SOFT = 0xFFFFF1E6;
    static final int C_RED = 0xFFDC2626;
    static final int C_RED_SOFT = 0xFFFDECEC;
    static final int C_DARK = 0xEE111827;

    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static GradientDrawable outline(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable d = round(c, fill, radiusDp);
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    /** 带按压水波纹的背景 */
    static Drawable ripple(Drawable bg) {
        return new RippleDrawable(ColorStateList.valueOf(0x1F000000), bg, null);
    }

    static TextView tv(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static final int B_PRIMARY = 0, B_SOFT = 1, B_GHOST = 2, B_DANGER = 3, B_SMALL = 4;

    /** 统一按钮：主按钮 / 浅色 / 描边 / 危险 / 小按钮 */
    static TextView btn(Context c, String text, int style, View.OnClickListener l) {
        TextView b = tv(c, text, style == B_SMALL ? 13 : 15, C_TEXT, style == B_PRIMARY);
        b.setGravity(Gravity.CENTER);
        int ph = style == B_SMALL ? 12 : 16, pv = style == B_SMALL ? 7 : 12;
        b.setPadding(dp(c, ph), dp(c, pv), dp(c, ph), dp(c, pv));
        Drawable bg;
        switch (style) {
            case B_PRIMARY:
                b.setTextColor(Color.WHITE);
                bg = round(c, C_PRIMARY, 12);
                break;
            case B_SOFT:
                b.setTextColor(C_PRIMARY);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                bg = round(c, C_PRIMARY_SOFT, 12);
                break;
            case B_DANGER:
                b.setTextColor(C_RED);
                bg = round(c, C_RED_SOFT, 12);
                break;
            case B_SMALL:
                bg = round(c, 0xFFF1F3F7, 10);
                break;
            default:
                bg = outline(c, C_CARD, C_LINE, 12);
        }
        b.setBackground(ripple(bg));
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    static TextView pill(Context c, String text, int fg, int bg) {
        TextView t = tv(c, text, 12, fg, true);
        t.setBackground(round(c, bg, 20));
        t.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(outline(c, C_CARD, C_LINE, 16));
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lpTop(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(c, topDp);
        return p;
    }

    static LinearLayout.LayoutParams lpWeight(Context c, int sideDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
        p.leftMargin = dp(c, sideDp);
        p.rightMargin = dp(c, sideDp);
        return p;
    }

    static LinearLayout.LayoutParams lpLeft(Context c, int leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.leftMargin = dp(c, leftDp);
        return p;
    }

    static EditText field(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setTextSize(15);
        e.setTextColor(C_TEXT);
        e.setHintTextColor(0xFFA0A7B4);
        e.setBackground(outline(c, 0xFFF9FAFB, C_LINE, 10));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return e;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_LONG).show();
    }

    /** 去掉系统标题栏、状态栏改浅色，统一所有页面外观 */
    static void prepWindow(Activity a) {
        a.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = a.getWindow();
        w.setStatusBarColor(C_BG);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    static int[] screenSize(Context c) {
        DisplayMetrics dm = new DisplayMetrics();
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        return new int[]{dm.widthPixels, dm.heightPixels};
    }

    /** 今天 08:00 / 明天 08:00 / 周三 08:00 / 12月9日 08:00 */
    static String fmtWhen(long when) {
        Calendar now = Calendar.getInstance();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(when);
        String hm = new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(when));
        int dayDiff = (int) ((startOfDay(c) - startOfDay(now)) / 86400000L);
        if (dayDiff == 0) return "今天 " + hm;
        if (dayDiff == -1) return "昨天 " + hm;
        if (dayDiff == 1) return "明天 " + hm;
        if (dayDiff == 2) return "后天 " + hm;
        if (dayDiff > 0 && dayDiff < 7) {
            String[] n = {"日", "一", "二", "三", "四", "五", "六"};
            return "周" + n[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + hm;
        }
        return new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(when));
    }

    private static long startOfDay(Calendar src) {
        Calendar c = (Calendar) src.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** 还有 2 小时 15 分 */
    static String fmtLeft(long when) {
        long min = Math.max(0, (when - System.currentTimeMillis()) / 60000L);
        if (min < 1) return "马上";
        if (min < 60) return "还有 " + min + " 分钟";
        long h = min / 60, m = min % 60;
        if (h < 24) return "还有 " + h + " 小时" + (m > 0 ? " " + m + " 分" : "");
        return "还有 " + (h / 24) + " 天";
    }

    static void jput(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (JSONException ignored) {
        }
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
        /** 某一步失败后是否停止整个任务 */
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
            return daysText(days);
        }

        public static String daysText(int days) {
            if (days == 0x7F) return "每天";
            if (days == 0x1F) return "工作日";
            if (days == 0x60) return "周末";
            if (days == 0) return "未选日期";
            String[] n = {"一", "二", "三", "四", "五", "六", "日"};
            StringBuilder sb = new StringBuilder("周");
            for (int i = 0; i < 7; i++) {
                if ((days & (1 << i)) != 0) sb.append(n[i]);
            }
            return sb.toString();
        }
    }

    // =====================================================================
    // 步骤：一行脚本 = 一个步骤
    // =====================================================================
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

        public Step copy() {
            Step s = new Step(cmd, args);
            s.custom = custom;
            return s;
        }

        public String toLine() {
            if (custom) return args;
            return args.isEmpty() ? cmd : cmd + " " + args;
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

        /** 旧写法统一成主命令 */
        public static String norm(String c) {
            switch (c) {
                case "唤醒":
                    return "亮屏";
                case "解锁":
                    return "上滑解锁";
                case "打开":
                    return "启动";
                case "桌面":
                    return "主页";
                default:
                    return c;
            }
        }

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

        public String icon() {
            if (custom) return "✏️";
            switch (norm(cmd)) {
                case "亮屏":
                case "上滑解锁":
                case "锁屏":
                case "亮度":
                    return "💡";
                case "启动":
                case "打开链接":
                case "打开设置":
                case "停止应用":
                    return "🚀";
                case "点击":
                case "双击":
                case "长按":
                case "滑动":
                case "上滑":
                case "下滑":
                case "左滑":
                case "右滑":
                    return "👆";
                case "等待":
                    return "⏱";
                case "重复":
                case "如果文字":
                    return "🔁";
                case "点击文字":
                case "长按文字":
                case "等待文字":
                case "等待文字消失":
                case "滚动到文字":
                case "输入文字":
                case "清空输入":
                case "粘贴":
                    return "🔤";
                default:
                    return "⚙️";
            }
        }

        /** 用大白话描述这一步，界面上显示这个而不是命令原文 */
        public String describe(Context c) {
            if (custom) return "自定义：" + args;
            String a = args;
            String[] p = a.isEmpty() ? new String[0] : a.split("\\s+");
            switch (norm(cmd)) {
                case "亮屏":
                    return "点亮屏幕";
                case "上滑解锁":
                    return "上滑解锁（需无锁屏密码）";
                case "锁屏":
                    return "锁上屏幕";
                case "亮度":
                    return "把亮度调到 " + a + "%";
                case "启动":
                    return "打开应用「" + appLabel(c, a) + "」";
                case "打开链接":
                    return "打开网页 " + a;
                case "打开设置":
                    return "打开系统设置：" + a;
                case "停止应用":
                    return "打开「" + appLabel(c, a) + "」详情页（手动强停）";
                case "结束任务":
                    return "回到桌面，结束";
                case "点击":
                    return "点击屏幕 " + pt(p, 0);
                case "双击":
                    return "双击屏幕 " + pt(p, 0);
                case "长按":
                    return "长按屏幕 " + pt(p, 0) + (p.length > 2 ? "，" + p[2] + " 毫秒" : "");
                case "滑动":
                    return "从 " + pt(p, 0) + " 滑到 " + pt(p, 2);
                case "上滑":
                    return "向上滑一下（翻下一页）";
                case "下滑":
                    return "向下滑一下（回上一页）";
                case "左滑":
                    return "向左滑一下";
                case "右滑":
                    return "向右滑一下";
                case "等待":
                    return "等 " + a + " 秒";
                case "点击文字":
                    return "点击写着「" + a + "」的地方";
                case "长按文字":
                    return "长按写着「" + a + "」的地方";
                case "等待文字":
                    return "等到屏幕上出现「" + a + "」";
                case "等待文字消失":
                    return "等到「" + a + "」消失";
                case "滚动到文字":
                    return "往下翻，直到看到「" + a + "」";
                case "输入文字":
                    return "在输入框里填「" + a + "」";
                case "清空输入":
                    return "清空输入框";
                case "粘贴":
                    return "把剪贴板内容填进输入框";
                case "返回":
                    return "按返回键";
                case "主页":
                    return "回到桌面";
                case "最近":
                    return "打开最近任务";
                case "通知栏":
                    return "拉下通知栏";
                case "音量+":
                    return "音量调大一格";
                case "音量-":
                    return "音量调小一格";
                case "静音":
                    return "静音";
                case "震动":
                    return "震动 " + (a.isEmpty() ? "200" : a) + " 毫秒";
                case "通知":
                    return "发通知「" + (p.length > 0 ? p[0] : "") + "」";
                case "重复": {
                    Step sub = p.length > 1 ? parse(a.substring(a.indexOf(' ') + 1)) : null;
                    return "重复 " + (p.length > 0 ? p[0] : "?") + " 次：" + (sub == null ? "?" : sub.describe(c));
                }
                case "如果文字": {
                    Step sub = p.length > 1 ? parse(a.substring(a.indexOf(' ') + 1)) : null;
                    return "如果屏幕上有「" + (p.length > 0 ? p[0] : "?") + "」，就"
                            + (sub == null ? "?" : sub.describe(c));
                }
                default:
                    return toLine();
            }
        }

        private static String pt(String[] p, int i) {
            String x = i < p.length ? p[i] : "?", y = i + 1 < p.length ? p[i + 1] : "?";
            return "(" + x + ", " + y + ")";
        }

        /** 包名转成应用名显示；找不到就原样显示 */
        static String appLabel(Context c, String nameOrPkg) {
            if (c == null || nameOrPkg == null || !nameOrPkg.contains(".")) return nameOrPkg;
            try {
                PackageManager pm = c.getPackageManager();
                return pm.getApplicationLabel(pm.getApplicationInfo(nameOrPkg, 0)).toString();
            } catch (Exception e) {
                return nameOrPkg;
            }
        }
    }

    // =====================================================================
    // 保存：任务、运行历史、每一步的上次结果、设置标记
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
            Task copy = Task.fromJson(safeJson(src));
            copy.id = 0;
            copy.name = src.name + " 副本";
            copy.enabled = false;
            put(c, copy);
            return copy;
        }

        private static JSONObject safeJson(Task t) {
            try {
                return t.toJson();
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        public static synchronized void delete(Context c, int id) {
            List<Task> list = load(c);
            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.get(i).id == id) list.remove(i);
            }
            saveAll(c, list);
            sp(c).edit().remove("log_" + id).remove("log_history_" + id).remove("lastrun_" + id).apply();
        }

        public static void saveLog(Context c, int id, String log) {
            sp(c).edit().putString("log_" + id, log).apply();
        }

        public static String getLog(Context c, int id) {
            return sp(c).getString("log_" + id, "（还没运行过）");
        }

        /** 上次运行：每一步的成功/失败、原因、提示 */
        public static void saveLastRun(Context c, int id, JSONObject run) {
            sp(c).edit().putString("lastrun_" + id, run.toString()).apply();
        }

        public static JSONObject getLastRun(Context c, int id) {
            String s = sp(c).getString("lastrun_" + id, null);
            if (s == null) return null;
            try {
                return new JSONObject(s);
            } catch (Exception e) {
                return null;
            }
        }

        public static synchronized void addHistory(Context c, int id, String summary) {
            try {
                List<String> old = getHistory(c, id);
                old.add(0, new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date()) + "  " + summary);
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
            sp(c).edit().remove("log_history_" + id).remove("log_" + id).remove("lastrun_" + id).apply();
        }

        public static boolean flag(Context c, String key) {
            return sp(c).getBoolean("flag_" + key, false);
        }

        public static void setFlag(Context c, String key, boolean v) {
            sp(c).edit().putBoolean("flag_" + key, v).apply();
        }

        public static String exportJson(Context c) {
            JSONArray arr = new JSONArray();
            for (Task t : load(c)) arr.put(safeJson(t));
            return arr.toString();
        }

        /** @return 成功导入的条数；失败抛 Exception，message 是给用户看的说明 */
        public static int importJson(Context c, String json) throws Exception {
            if (json == null || json.trim().isEmpty()) throw new Exception("内容是空的，没有可导入的任务");
            JSONArray arr;
            try {
                arr = new JSONArray(json.trim());
            } catch (Exception e) {
                throw new Exception("这不是导出的任务内容（格式不对）");
            }
            int n = 0;
            for (int i = 0; i < arr.length(); i++) {
                try {
                    Task t = Task.fromJson(arr.getJSONObject(i));
                    t.id = 0;
                    put(c, t);
                    n++;
                } catch (Exception ignored) {
                }
            }
            if (n == 0) throw new Exception("没有一条任务能导入");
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
                int bit = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7; // 周一=0 ... 周日=6
                if (cal.getTimeInMillis() > now && (t.days & (1 << bit)) != 0) return cal.getTimeInMillis();
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
            return -1;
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
            if (am == null || t == null) return;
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
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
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

        /** N 秒后用闹钟触发一次（可以先锁屏，测试亮屏和解锁） */
        public static void scheduleTest(Context c, int id, int seconds) {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            long when = System.currentTimeMillis() + seconds * 1000L;
            PendingIntent pi = runIntent(c, id, true);
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            }
        }

        /**
         * 马上运行（不等定时）。from/to 是步骤序号（从 0 开始，to=-1 表示到最后），
         * delaySec 秒倒计时后开始，倒计时显示在悬浮条上。
         */
        public static boolean runNow(Context c, int id, int from, int to, int delaySec) {
            Task t = TaskStore.get(c, id);
            AutoService s = AutoService.instance;
            if (t == null || s == null) return false;
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autotask:run-now");
            wl.acquire(15 * 60 * 1000L);
            s.startRun(t, from, to, delaySec, wl);
            return true;
        }
    }

    // =====================================================================
    // 到点触发 / 开机恢复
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
                String msg = "无障碍服务没有运行，「" + t.name + "」没有执行。打开定时助手，按首页提示重新开启即可。";
                TaskStore.saveLog(c, t.id, msg);
                TaskStore.addHistory(c, t.id, "❌ 没执行：无障碍服务未运行");
                Notifier.show(c, "任务没执行：" + t.name, msg);
                try {
                    wl.release();
                } catch (Exception ignored) {
                }
                return;
            }
            s.startRun(t, 0, -1, 0, wl);
        }
    }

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
            try {
                nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
            } catch (Exception ignored) {
                // 没有通知权限时静默跳过
            }
        }
    }

    // =====================================================================
    // 无障碍服务：执行操作 + 悬浮进度条 + 屏幕取点
    // =====================================================================
    public static class AutoService extends AccessibilityService {
        public static volatile AutoService instance;
        /** 正在运行的任务 id，0 表示空闲（界面用来刷新状态） */
        public static volatile int runningTaskId = 0;
        private static final Object LOCK = new Object();

        public static final int PICK_POINT = 1, PICK_SWIPE = 2, PICK_TEXT = 3;

        public interface PickCallback {
            /** pts 和 text 都为 null 表示用户取消 */
            void done(float[] pts, String text);
        }

        final Handler ui = new Handler(Looper.getMainLooper());
        private volatile Thread runner;
        private volatile boolean stopFlag;
        private View progressView;
        private TextView progressTv;
        private WindowManager.LayoutParams progressLp;
        private View pickView;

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
            cleanup();
            return super.onUnbind(intent);
        }

        @Override
        public void onDestroy() {
            cleanup();
            super.onDestroy();
        }

        private void cleanup() {
            instance = null;
            stopRun();
            removeViewQuietly(progressView);
            removeViewQuietly(pickView);
            progressView = null;
            pickView = null;
        }

        private WindowManager wm() {
            return (WindowManager) getSystemService(WINDOW_SERVICE);
        }

        private void removeViewQuietly(View v) {
            if (v == null) return;
            try {
                wm().removeView(v);
            } catch (Exception ignored) {
            }
        }

        private WindowManager.LayoutParams overlayLp(int w, int h, int flags) {
            return new WindowManager.LayoutParams(w, h,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        }

        public boolean isBusy() {
            return runner != null;
        }

        public boolean stopRequested() {
            return stopFlag;
        }

        public void stopRun() {
            stopFlag = true;
            Thread r = runner;
            if (r != null) r.interrupt();
        }

        // ---------------- 运行任务 ----------------
        public void startRun(final Task t, final int from, final int to, final int delaySec,
                             final PowerManager.WakeLock wl) {
            final AutoService self = this;
            new Thread(() -> {
                synchronized (LOCK) {
                    stopFlag = false;
                    runner = Thread.currentThread();
                    runningTaskId = t.id;
                    try {
                        for (int i = delaySec; i > 0 && !stopFlag; i--) {
                            showProgress("「" + t.name + "」" + i + " 秒后开始…请切到要操作的页面");
                            Thread.sleep(1000);
                        }
                        if (!stopFlag) new ScriptRunner(self, t, from, to).run();
                    } catch (InterruptedException ignored) {
                    } finally {
                        runner = null;
                        runningTaskId = 0;
                        hideProgress();
                        if (wl != null && wl.isHeld()) {
                            try {
                                wl.release();
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            }, "task-" + t.id).start();
        }

        // ---------------- 悬浮进度条（带停止按钮） ----------------
        public void showProgress(final String text) {
            ui.post(() -> {
                try {
                    if (progressView == null) {
                        FrameLayout frame = new FrameLayout(this);
                        frame.setPadding(dp(this, 12), 0, dp(this, 12), 0);
                        LinearLayout bar = row(this);
                        bar.setBackground(round(this, C_DARK, 22));
                        bar.setPadding(dp(this, 16), dp(this, 10), dp(this, 8), dp(this, 10));
                        progressTv = tv(this, "", 13, Color.WHITE, false);
                        progressTv.setMaxLines(2);
                        bar.addView(progressTv, new LinearLayout.LayoutParams(0, WRAP, 1f));
                        TextView stop = tv(this, "■ 停止", 13, Color.WHITE, true);
                        stop.setBackground(ripple(round(this, C_RED, 16)));
                        stop.setPadding(dp(this, 12), dp(this, 6), dp(this, 12), dp(this, 6));
                        stop.setOnClickListener(v -> {
                            stopRun();
                            if (progressTv != null) progressTv.setText("正在停止…");
                        });
                        bar.addView(stop, lpLeft(this, 8));
                        frame.addView(bar, new FrameLayout.LayoutParams(MATCH, WRAP));
                        progressLp = overlayLp(MATCH, WRAP,
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
                        progressLp.gravity = Gravity.TOP;
                        progressLp.y = dp(this, 34);
                        wm().addView(frame, progressLp);
                        progressView = frame;
                    }
                    progressTv.setText(text);
                } catch (Exception ignored) {
                }
            });
        }

        public void hideProgress() {
            ui.post(() -> {
                removeViewQuietly(progressView);
                progressView = null;
                progressTv = null;
            });
        }

        /** 执行手势时让进度条“透明可穿透”，避免挡住要点的位置 */
        public void setProgressTouchable(final boolean touchable) {
            final CountDownLatch latch = new CountDownLatch(1);
            ui.post(() -> {
                try {
                    if (progressView != null && progressLp != null) {
                        if (touchable) progressLp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                        else progressLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                        progressView.setAlpha(touchable ? 1f : 0.35f);
                        wm().updateViewLayout(progressView, progressLp);
                    }
                } catch (Exception ignored) {
                }
                latch.countDown();
            });
            try {
                latch.await(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // ---------------- 屏幕取点 / 取文字 ----------------
        public void beginPick(final int mode, final PickCallback cb) {
            ui.post(() -> showPickBar(mode, cb));
        }

        /** 第一步：底部小提示条。用户先切到目标页面，再点「开始」 */
        private void showPickBar(final int mode, final PickCallback cb) {
            removeViewQuietly(pickView);
            FrameLayout frame = new FrameLayout(this);
            frame.setPadding(dp(this, 12), 0, dp(this, 12), 0);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(round(this, C_DARK, 18));
            box.setPadding(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
            String what = mode == PICK_SWIPE ? "按住划一下" : mode == PICK_TEXT ? "点一下要识别的文字" : "点一下要点击的位置";
            box.addView(tv(this, "📍 屏幕取" + (mode == PICK_TEXT ? "文字" : "位置"), 15, Color.WHITE, true));
            TextView hint = tv(this, "① 先打开要操作的 App 和页面\n② 点「开始」，然后在屏幕上" + what, 13, 0xFFD1D5DB, false);
            hint.setPadding(0, dp(this, 6), 0, dp(this, 10));
            box.addView(hint);
            LinearLayout r = row(this);
            r.addView(btn(this, "开始", B_PRIMARY, v -> showCaptureLayer(mode, cb)), lpWeight(this, 0));
            r.addView(btn(this, "取消", B_GHOST, v -> {
                removeViewQuietly(pickView);
                pickView = null;
                finishPick(cb, null, null);
            }), lpLeft(this, 10));
            box.addView(r);
            frame.addView(box, new FrameLayout.LayoutParams(MATCH, WRAP));
            WindowManager.LayoutParams lp = overlayLp(MATCH, WRAP,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
            lp.gravity = Gravity.BOTTOM;
            lp.y = dp(this, 40);
            try {
                wm().addView(frame, lp);
                pickView = frame;
            } catch (Exception e) {
                finishPick(cb, null, null);
            }
        }

        /** 第二步：全屏半透明层，捕获一次点击或滑动 */
        private void showCaptureLayer(final int mode, final PickCallback cb) {
            removeViewQuietly(pickView);
            FrameLayout layer = new FrameLayout(this);
            layer.setBackgroundColor(0x33000000);
            String tip = mode == PICK_SWIPE ? "从起点按住，划到终点再松手"
                    : mode == PICK_TEXT ? "点一下要识别的文字" : "在要点击的位置点一下";
            TextView hint = tv(this, tip, 15, Color.WHITE, true);
            hint.setBackground(round(this, C_DARK, 18));
            hint.setPadding(dp(this, 16), dp(this, 10), dp(this, 16), dp(this, 10));
            FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(WRAP, WRAP,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            hp.topMargin = dp(this, 90);
            layer.addView(hint, hp);
            final float[] down = new float[2];
            layer.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    down[0] = e.getRawX();
                    down[1] = e.getRawY();
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    final float ux = e.getRawX(), uy = e.getRawY();
                    removeViewQuietly(pickView);
                    pickView = null;
                    if (mode == PICK_TEXT) {
                        ui.postDelayed(() -> finishPick(cb, null, textAt((int) ux, (int) uy)), 300);
                    } else if (mode == PICK_SWIPE) {
                        finishPick(cb, new float[]{down[0], down[1], ux, uy}, null);
                    } else {
                        finishPick(cb, new float[]{ux, uy}, null);
                    }
                }
                return true;
            });
            WindowManager.LayoutParams lp = overlayLp(MATCH, MATCH,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            try {
                wm().addView(layer, lp);
                pickView = layer;
            } catch (Exception e) {
                finishPick(cb, null, null);
            }
        }

        /** 取完后回到编辑页，再把结果交给表单 */
        private void finishPick(final PickCallback cb, final float[] pts, final String text) {
            try {
                Intent i = new Intent(this, EditActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            } catch (Exception ignored) {
            }
            ui.postDelayed(() -> cb.done(pts, text), 350);
        }

        /** 找到坐标所在位置、面积最小的带文字控件 */
        private String textAt(int x, int y) {
            String best = null;
            long bestArea = Long.MAX_VALUE;
            List<AccessibilityNodeInfo> roots = new ArrayList<>();
            try {
                for (AccessibilityWindowInfo w : getWindows()) {
                    if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null) roots.add(r);
                }
            } catch (Exception ignored) {
            }
            if (roots.isEmpty()) {
                AccessibilityNodeInfo r = getRootInActiveWindow();
                if (r != null) roots.add(r);
            }
            List<AccessibilityNodeInfo> stack = new ArrayList<>(roots);
            Rect b = new Rect();
            int guard = 0;
            while (!stack.isEmpty() && guard++ < 5000) {
                AccessibilityNodeInfo n = stack.remove(stack.size() - 1);
                if (n == null) continue;
                n.getBoundsInScreen(b);
                if (b.contains(x, y) && n.isVisibleToUser()) {
                    CharSequence t = n.getText();
                    if (t == null || t.toString().trim().isEmpty()) t = n.getContentDescription();
                    if (t != null && !t.toString().trim().isEmpty()) {
                        long area = (long) b.width() * b.height();
                        if (area < bestArea) {
                            bestArea = area;
                            best = t.toString().trim();
                        }
                    }
                }
                for (int i = 0; i < n.getChildCount(); i++) stack.add(n.getChild(i));
            }
            if (best != null && best.length() > 30) best = best.substring(0, 30);
            return best == null ? "" : best;
        }
    }

    // =====================================================================
    // 脚本执行器：逐步执行，记录每一步结果 + 排错提示
    // =====================================================================
    public static class ScriptRunner {
        private final AutoService s;
        private final Task t;
        private final int from, to;
        private final StringBuilder out = new StringBuilder();
        private PowerManager.WakeLock screenLock;
        private final int W, H;

        public ScriptRunner(AutoService s, Task t, int from, int to) {
            this.s = s;
            this.t = t;
            this.from = from;
            this.to = to;
            int[] wh = screenSize(s);
            W = wh[0];
            H = wh[1];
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
            List<Step> steps = Step.parseScript(t.script);
            int start = Math.max(0, from);
            int end = (to < 0 || to >= steps.size()) ? steps.size() - 1 : to;
            boolean partial = start > 0 || end < steps.size() - 1;
            log("开始执行「" + t.name + "」" + (partial ? "（第 " + (start + 1) + "~" + (end + 1) + " 步）" : "")
                    + "  屏幕 " + W + "x" + H);
            JSONArray results = new JSONArray();
            int ok = 0, fail = 0;
            boolean stopped = false;
            try {
                for (int i = start; i <= end; i++) {
                    if (s.stopRequested()) {
                        stopped = true;
                        log("已手动停止");
                        break;
                    }
                    Step step = steps.get(i);
                    s.showProgress("「" + t.name + "」第 " + (i + 1) + "/" + steps.size() + " 步 · " + step.describe(s));
                    long t0 = System.currentTimeMillis();
                    JSONObject r = new JSONObject();
                    jput(r, "i", i);
                    jput(r, "line", step.toLine());
                    try {
                        exec(step);
                        ok++;
                        jput(r, "ok", true);
                        log("✓ 第" + (i + 1) + "步 " + step.toLine());
                    } catch (InterruptedException ie) {
                        throw ie;
                    } catch (Exception e) {
                        fail++;
                        String m = e.getMessage() == null ? e.toString() : e.getMessage();
                        jput(r, "ok", false);
                        jput(r, "msg", m);
                        jput(r, "hint", Help.hintFor(m));
                        log("✗ 第" + (i + 1) + "步「" + step.toLine() + "」失败：" + m);
                        if (t.stopOnFail) {
                            jput(r, "ms", System.currentTimeMillis() - t0);
                            results.put(r);
                            log("按设置：失败后停止");
                            stopped = true;
                            break;
                        }
                    }
                    jput(r, "ms", System.currentTimeMillis() - t0);
                    results.put(r);
                    Thread.sleep(300);
                }
                if (!stopped) log("全部执行完毕");
            } catch (InterruptedException e) {
                stopped = true;
                log("已停止");
            } finally {
                releaseScreenLock();
                TaskStore.saveLog(s, t.id, out.toString());
                JSONObject run = new JSONObject();
                jput(run, "time", System.currentTimeMillis());
                jput(run, "ok", ok);
                jput(run, "fail", fail);
                jput(run, "stopped", stopped);
                jput(run, "partial", partial);
                jput(run, "results", results);
                TaskStore.saveLastRun(s, t.id, run);
                String sum = (fail == 0 && !stopped ? "✅ 成功 " : "⚠ 成功 ") + ok + " 步"
                        + (fail > 0 ? " / 失败 " + fail + " 步" : "") + (stopped ? "（中途停止）" : "")
                        + (partial ? "（部分测试）" : "");
                TaskStore.addHistory(s, t.id, sum);
                if (fail > 0 && !partial) {
                    Notifier.show(s, "「" + t.name + "」有 " + fail + " 步失败", "打开定时助手 → 编辑任务，失败的步骤会标红并给出建议。");
                }
            }
        }

        private void exec(Step step) throws Exception {
            String line = step.toLine();
            String[] a = line.trim().split("\\s+");
            String c0 = step.custom ? a[0] : step.cmd;
            String args = step.custom ? (a.length > 1 ? line.trim().substring(a[0].length()).trim() : "") : step.args;
            switch (Step.norm(c0)) {
                case "亮屏":
                    wake();
                    break;
                case "上滑解锁":
                    unlock();
                    break;
                case "锁屏":
                    if (Build.VERSION.SDK_INT < 28) throw new Exception("系统版本太低，不支持锁屏");
                    global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
                    break;
                case "启动":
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
                    Intent it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + rest(a, 1)));
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    s.startActivity(it);
                    log("已打开应用详情页，请手动点「强行停止」（系统不允许自动强停其他应用）");
                    break;
                }
                case "结束任务":
                case "主页":
                    global(AccessibilityService.GLOBAL_ACTION_HOME);
                    break;
                case "点击":
                    need(a, 3, "点击要写 x 和 y，如：点击 540 1200");
                    tap(coord(a[1], W), coord(a[2], H), 60);
                    break;
                case "双击": {
                    need(a, 3, "双击要写 x 和 y");
                    float x = coord(a[1], W), y = coord(a[2], H);
                    tap(x, y, 60);
                    Thread.sleep(120);
                    tap(x, y, 60);
                    break;
                }
                case "长按":
                    need(a, 3, "长按要写 x 和 y");
                    tap(coord(a[1], W), coord(a[2], H), dur(a, 3, 800));
                    break;
                case "滑动":
                    need(a, 5, "滑动要写起点和终点：滑动 x1 y1 x2 y2");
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
                    clickText(needText(args), 10);
                    break;
                case "长按文字": {
                    String[] p = needText(args).split("\\s+");
                    long ms = 800;
                    String txt = args;
                    if (p.length > 1 && p[p.length - 1].matches("\\d+")) {
                        ms = Long.parseLong(p[p.length - 1]);
                        txt = args.substring(0, args.lastIndexOf(p[p.length - 1])).trim();
                    }
                    AccessibilityNodeInfo n = waitText(txt, 10);
                    try {
                        Rect b = new Rect();
                        n.getBoundsInScreen(b);
                        tap(b.centerX(), b.centerY(), ms);
                    } finally {
                        recycleQuietly(n);
                    }
                    break;
                }
                case "等待文字":
                    recycleQuietly(waitText(needText(args), 30));
                    break;
                case "等待文字消失": {
                    String[] p = needText(args).split("\\s+");
                    int timeout = 30;
                    String txt = args;
                    if (p.length > 1 && p[p.length - 1].matches("\\d+")) {
                        timeout = Integer.parseInt(p[p.length - 1]);
                        txt = args.substring(0, args.lastIndexOf(p[p.length - 1])).trim();
                    }
                    waitTextGone(txt, timeout);
                    break;
                }
                case "滚动到文字":
                    scrollToText(needText(args), 10);
                    break;
                case "输入文字":
                    setFocusedText(needText(args));
                    break;
                case "清空输入":
                    setFocusedText("");
                    break;
                case "粘贴": {
                    ClipboardManager cm = (ClipboardManager) s.getSystemService(Context.CLIPBOARD_SERVICE);
                    ClipData clip = cm == null ? null : cm.getPrimaryClip();
                    CharSequence cs = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(s);
                    if (cs == null || cs.length() == 0) throw new Exception("剪贴板是空的，没东西可粘贴");
                    setFocusedText(cs.toString());
                    break;
                }
                case "返回":
                    global(AccessibilityService.GLOBAL_ACTION_BACK);
                    break;
                case "最近":
                    global(AccessibilityService.GLOBAL_ACTION_RECENTS);
                    break;
                case "通知栏":
                    global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS);
                    break;
                case "音量+":
                    audio().adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
                    break;
                case "音量-":
                    audio().adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
                    break;
                case "静音":
                    audio().adjustVolume(AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI);
                    break;
                case "亮度": {
                    int v = (int) f(a, 1);
                    if (v < 0 || v > 100) throw new Exception("亮度要在 0~100 之间，当前是 " + v);
                    if (!Settings.System.canWrite(s)) throw new Exception("没有“修改系统设置”权限");
                    Settings.System.putInt(s.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, v * 255 / 100);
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
                    need(a, 2, "通知要写标题，如：通知 签到完成 今天已签到");
                    Notifier.show(s, a[1], a.length > 2 ? join(a, 2) : a[1]);
                    break;
                }
                case "重复": {
                    int times = (int) f(a, 1);
                    need(a, 3, "重复后面要写命令，如：重复 5 上滑");
                    Step sub = Step.parse(join(a, 2));
                    if (sub == null) throw new Exception("重复的子命令写错了");
                    for (int i = 0; i < times; i++) {
                        if (s.stopRequested()) throw new InterruptedException();
                        exec(sub);
                        Thread.sleep(1000);
                    }
                    break;
                }
                case "如果文字": {
                    need(a, 3, "格式：如果文字 签到 点击文字 签到");
                    AccessibilityNodeInfo found = findText(a[1]);
                    boolean exists = found != null;
                    recycleQuietly(found);
                    if (exists) {
                        Step sub = Step.parse(join(a, 2));
                        if (sub == null) throw new Exception("如果文字的子命令写错了");
                        exec(sub);
                    } else {
                        log("（屏幕上没有「" + a[1] + "」，跳过）");
                    }
                    break;
                }
                default:
                    throw new Exception("不认识的命令「" + c0 + "」");
            }
        }

        private AudioManager audio() {
            return (AudioManager) s.getSystemService(Context.AUDIO_SERVICE);
        }

        private static void need(String[] a, int n, String msg) throws Exception {
            if (a.length < n) throw new Exception(msg);
        }

        private static String needText(String s) throws Exception {
            if (s == null || s.trim().isEmpty()) throw new Exception("缺少要找的文字");
            return s.trim();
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

        /** 坐标：像素（540）或百分比（50%） */
        private static float coord(String s, int total) throws Exception {
            s = s.trim();
            try {
                if (s.endsWith("%")) return Float.parseFloat(s.substring(0, s.length() - 1)) * total / 100f;
                return Float.parseFloat(s);
            } catch (NumberFormatException e) {
                throw new Exception("坐标「" + s + "」不是数字");
            }
        }

        private static long dur(String[] a, int i, long def) throws Exception {
            return i < a.length ? (long) f(a, i) : def;
        }

        private static String rest(String[] a, int from) throws Exception {
            if (from >= a.length) throw new Exception("缺少参数");
            return join(a, from);
        }

        private void openSetting(String n) throws Exception {
            Intent it;
            String pkg = s.getPackageName();
            if (n.equals("无障碍") || n.equals("辅助功能")) {
                it = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            } else if (n.startsWith("电池")) {
                it = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            } else if (n.startsWith("应用详情") || n.equals("应用信息")) {
                String p = n.length() > 4 ? n.substring(4).trim() : pkg;
                it = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + p));
            } else if (n.equals("通知")) {
                it = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
            } else if (n.contains("闹钟")) {
                if (Build.VERSION.SDK_INT < 31) throw new Exception("Android 12 以下不需要精确闹钟权限");
                it = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg));
            } else {
                throw new Exception("不认识的设置页「" + n + "」");
            }
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            s.startActivity(it);
        }

        @SuppressWarnings("deprecation")
        private void wake() throws Exception {
            PowerManager pm = (PowerManager) s.getSystemService(Context.POWER_SERVICE);
            if (screenLock == null) {
                screenLock = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                        | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "autotask:screen");
                screenLock.acquire(15 * 60 * 1000L);
            }
            Thread.sleep(800);
            if (!pm.isInteractive()) throw new Exception("屏幕没有亮起");
        }

        private void unlock() throws Exception {
            KeyguardManager km = (KeyguardManager) s.getSystemService(Context.KEYGUARD_SERVICE);
            if (!km.isKeyguardLocked()) {
                log("（当前没有锁屏，跳过）");
                return;
            }
            for (int i = 0; i < 3 && km.isKeyguardLocked(); i++) {
                swipe(W / 2f, H * 0.85f, W / 2f, H * 0.25f, 300);
                Thread.sleep(1200);
            }
            if (km.isKeyguardLocked()) {
                throw new Exception(km.isKeyguardSecure() ? "锁屏有密码，无法自动解锁" : "上滑后仍在锁屏界面");
            }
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

        /** 发手势（失败重试 1 次）；期间悬浮条可穿透 */
        private void gesture(Path p, long ms) throws Exception {
            s.setProgressTouchable(false);
            try {
                Exception last = null;
                for (int attempt = 0; attempt < 2; attempt++) {
                    GestureDescription g = new GestureDescription.Builder()
                            .addStroke(new GestureDescription.StrokeDescription(p, 0, Math.max(1, ms))).build();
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
                        last = new Exception("手势发送失败");
                        continue;
                    }
                    latch.await(ms + 3000, TimeUnit.MILLISECONDS);
                    if (ok[0]) return;
                    last = new Exception("手势被系统取消");
                }
                throw last;
            } finally {
                s.setProgressTouchable(true);
            }
        }

        private static void recycleQuietly(AccessibilityNodeInfo n) {
            if (n == null) return;
            try {
                n.recycle();
            } catch (Exception ignored) {
            }
        }

        /** 找文字（跳过本 App 的悬浮条）。返回的节点由调用方回收。 */
        private AccessibilityNodeInfo findText(String txt) {
            List<AccessibilityNodeInfo> roots = new ArrayList<>();
            try {
                for (AccessibilityWindowInfo w : s.getWindows()) {
                    if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null) roots.add(r);
                }
            } catch (Exception ignored) {
            }
            if (roots.isEmpty()) {
                AccessibilityNodeInfo r = s.getRootInActiveWindow();
                if (r != null) roots.add(r);
            }
            AccessibilityNodeInfo hit = null;
            for (AccessibilityNodeInfo r : roots) {
                if (hit == null) {
                    List<AccessibilityNodeInfo> found = null;
                    try {
                        found = r.findAccessibilityNodeInfosByText(txt);
                    } catch (Exception ignored) {
                    }
                    if (found != null) {
                        for (AccessibilityNodeInfo n : found) {
                            if (hit == null && n.isVisibleToUser()) hit = n;
                            else recycleQuietly(n);
                        }
                    }
                }
                if (r != hit) recycleQuietly(r);
            }
            return hit;
        }

        private AccessibilityNodeInfo waitText(String txt, int timeoutSec) throws Exception {
            long end = System.currentTimeMillis() + timeoutSec * 1000L;
            while (true) {
                AccessibilityNodeInfo n = findText(txt);
                if (n != null) return n;
                if (System.currentTimeMillis() > end) throw new Exception(timeoutSec + " 秒内没找到文字「" + txt + "」");
                if (s.stopRequested()) throw new InterruptedException();
                Thread.sleep(500);
            }
        }

        private void waitTextGone(String txt, int timeoutSec) throws Exception {
            long end = System.currentTimeMillis() + timeoutSec * 1000L;
            while (true) {
                AccessibilityNodeInfo n = findText(txt);
                if (n == null) return;
                recycleQuietly(n);
                if (System.currentTimeMillis() > end) throw new Exception(timeoutSec + " 秒后「" + txt + "」还在屏幕上");
                Thread.sleep(500);
            }
        }

        private void scrollToText(String txt, int maxSwipes) throws Exception {
            for (int i = 0; i <= maxSwipes; i++) {
                AccessibilityNodeInfo n = findText(txt);
                if (n != null) {
                    recycleQuietly(n);
                    return;
                }
                if (i < maxSwipes) {
                    swipe(W / 2f, H * 0.75f, W / 2f, H * 0.35f, 350);
                    Thread.sleep(700);
                }
            }
            throw new Exception("翻了 " + maxSwipes + " 页还是没找到文字「" + txt + "」");
        }

        /** 点击文字：找到能点的父控件点它；不行就点文字中心。失败重试 2 次。 */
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
                } catch (InterruptedException ie) {
                    throw ie;
                } catch (Exception e) {
                    last = e;
                    if (attempt < 2) Thread.sleep(1000);
                    timeoutSec = 3; // 重试时不再等满 10 秒
                } finally {
                    recycleQuietly(n);
                }
            }
            throw last;
        }

        private AccessibilityNodeInfo findFocusedInput() {
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root == null) return null;
            AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (f != null && f.isEditable()) {
                recycleQuietly(root);
                return f;
            }
            recycleQuietly(f);
            AccessibilityNodeInfo found = findEditable(root);
            if (found != root) recycleQuietly(root);
            return found;
        }

        private AccessibilityNodeInfo findEditable(AccessibilityNodeInfo node) {
            if (node == null) return null;
            if (node.isEditable() && node.isFocused()) return node;
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                AccessibilityNodeInfo found = findEditable(child);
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
            if (input == null) throw new Exception("没找到输入框（先点一下输入框）");
            try {
                Bundle b = new Bundle();
                b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                if (!input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) {
                    throw new Exception("这个输入框不支持自动输入");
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
    // 说明文字 + 排错提示
    // =====================================================================
    public static class Help {
        public static final String COMMANDS =
                "一般不用记命令：编辑页点「＋ 添加步骤」选就行。下面是给「文本模式」用的速查。\n\n"
                        + "【屏幕】亮屏 / 上滑解锁 / 锁屏 / 亮度 80\n"
                        + "【打开】启动 微信 / 打开链接 https://… / 打开设置 无障碍 / 停止应用 包名 / 结束任务\n"
                        + "【点击】点击 540 1200（也可写 50% 30%）/ 双击 x y / 长按 x y [毫秒] / 滑动 x1 y1 x2 y2 [毫秒] / 上滑 / 下滑 / 左滑 / 右滑\n"
                        + "【文字】点击文字 签到 / 长按文字 签到 / 等待文字 签到 / 等待文字消失 加载中 / 滚动到文字 设置 / 输入文字 你好 / 清空输入 / 粘贴\n"
                        + "【流程】等待 5 / 重复 5 上滑 / 如果文字 签到 点击文字 签到\n"
                        + "【系统】返回 / 主页 / 最近 / 通知栏 / 音量+ / 音量- / 静音 / 震动 200 / 通知 标题 内容\n\n"
                        + "# 开头的行是注释，不执行。";

        public static final String BRANDS =
                "不同手机都要允许定时助手在后台运行，否则到点可能不执行：\n\n"
                        + "华为 / 荣耀：设置 → 应用和服务 → 应用启动管理 → 定时助手 → 关闭「自动管理」，打开三个开关\n\n"
                        + "小米 / 红米：设置 → 应用设置 → 应用管理 → 定时助手 → 自启动 打开；省电策略 选「无限制」\n\n"
                        + "OPPO / 一加 / realme：设置 → 应用 → 应用管理 → 定时助手 → 耗电管理 → 允许自启动、允许后台运行\n\n"
                        + "vivo / iQOO：设置 → 应用与权限 → 权限管理 → 自启动 → 定时助手 打开；电池 → 后台耗电管理 → 允许\n\n"
                        + "所有手机：在最近任务里把定时助手卡片下拉（或长按）加锁，防止一键清理时被关掉。\n\n"
                        + "锁屏密码：系统不允许任何软件自动输入密码。需要自动解锁的任务，请关闭锁屏密码。";

        /** 根据失败原因给出下一步建议 */
        public static String hintFor(String msg) {
            if (msg == null) return "";
            if (msg.contains("输入框")) return "先加一步「点击」点一下输入框，再输入文字。";
            if (msg.contains("没找到文字") || msg.contains("没找到")) {
                return "文字要和屏幕上一字不差；页面加载慢就在前面加一步「等待」，或用「屏幕取文字」直接选。";
            }
            if (msg.contains("找不到应用")) return "在步骤里点「从已安装应用里选」，用列表选应用最稳。";
            if (msg.contains("手势")) return "屏幕可能没亮或还在锁屏：在最前面加「亮屏」和「上滑解锁」。";
            if (msg.contains("锁屏") || msg.contains("解锁")) return "关闭锁屏密码后再试；系统不允许软件自动输入密码。";
            if (msg.contains("屏幕没有亮")) return "到「首次设置」里允许忽略电池优化，再试一次。";
            if (msg.contains("修改系统设置")) return "到 设置 → 应用 → 定时助手 → 修改系统设置，打开开关。";
            if (msg.contains("坐标") || msg.contains("不是数字") || msg.contains("缺少")) return "点这一步的「编辑」重新填写参数。";
            if (msg.contains("不认识的命令")) return "这一行写错了，删掉后用「＋ 添加步骤」重新选。";
            return "可以点这一步的「⋯ → 只测这一步」单独试一下。";
        }

        public static boolean isAccessibilityEnabled(Context c) {
            String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(c.getPackageName() + "/");
        }

        public static void showText(Activity a, String title, String msg) {
            TextView t = tv(a, msg, 14, C_TEXT, false);
            t.setLineSpacing(0, 1.25f);
            t.setTextIsSelectable(true);
            t.setPadding(dp(a, 22), dp(a, 10), dp(a, 22), dp(a, 10));
            ScrollView sv = new ScrollView(a);
            sv.addView(t);
            new AlertDialog.Builder(a).setTitle(title).setView(sv).setPositiveButton("知道了", null).show();
        }
    }

    // =====================================================================
    // 首次设置：每一项自动检测是否完成
    // =====================================================================
    public static class Setup {
        public static final String[] NAMES = {"开启无障碍服务", "允许后台运行（电池优化）", "允许精确闹钟", "允许发通知", "允许自启动 / 锁定后台"};
        public static final String[] WHY = {
                "自动点击、滑动全靠它，必须开",
                "防止系统在后台把定时助手关掉",
                "保证到点准时触发",
                "任务失败时能提醒你",
                "华为/小米等手机需手动允许，设置好后点「我已设置」"};
        public static final int COUNT = 5;

        public static boolean done(Context c, int i) {
            switch (i) {
                case 0:
                    return AutoService.instance != null;
                case 1: {
                    PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                    return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
                }
                case 2:
                    return Scheduler.canExactAlarm(c);
                case 3:
                    return Build.VERSION.SDK_INT < 33
                            || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
                default:
                    return TaskStore.flag(c, "autostart_ok");
            }
        }

        public static int doneCount(Context c) {
            int n = 0;
            for (int i = 0; i < COUNT; i++) if (done(c, i)) n++;
            return n;
        }

        public static boolean lockScreenSecure(Context c) {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        }

        public static void open(Activity a, int i) {
            String pkg = a.getPackageName();
            try {
                switch (i) {
                    case 0:
                        toast(a, Help.isAccessibilityEnabled(a)
                                ? "已开启但没在运行：找到「定时助手」，先关掉再重新打开"
                                : "找到「定时助手」（可能在「已下载的应用」里）并开启");
                        a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                        return;
                    case 1:
                        try {
                            a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:" + pkg)));
                        } catch (Exception e) {
                            a.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                        }
                        return;
                    case 2:
                        if (Build.VERSION.SDK_INT >= 31) {
                            a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg)));
                        }
                        return;
                    case 3:
                        if (Build.VERSION.SDK_INT >= 33) {
                            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
                        } else {
                            a.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, pkg));
                        }
                        return;
                    default:
                        openStartup(a);
                }
            } catch (Exception e) {
                openAppDetails(a);
            }
        }

        private static void openStartup(Activity a) {
            String[][] comps = {
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"},
                    {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
                    {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                    {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                    {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            };
            for (String[] c : comps) {
                try {
                    Intent i = new Intent();
                    i.setComponent(new ComponentName(c[0], c[1]));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(i);
                    toast(a, "找到「定时助手」，允许自启动和后台运行");
                    return;
                } catch (Exception ignored) {
                }
            }
            toast(a, "没找到自启动页面，已打开应用详情；具体路径见「各品牌设置说明」");
            openAppDetails(a);
        }

        static void openAppDetails(Activity a) {
            try {
                a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (Exception ignored) {
            }
        }
    }

    // =====================================================================
    // 模板：几步问答就生成一个能用的任务
    // =====================================================================
    public static class Templates {
        public static final String[] TITLES = {"打开 App，点一个按钮", "定时打开网页", "自动刷视频 / 翻页", "空白任务"};
        public static final String[] DESCS = {"例：每天 8 点打开某 App 点「签到」", "例：每天打开打卡网页",
                "打开 App 后自动往上滑 N 次", "自己一步一步添加"};
        public static final String[] ICONS = {"📋", "🌐", "📱", "✏️"};

        static final String HEAD = "亮屏\n等待 1\n上滑解锁\n等待 1\n";

        public interface OnReady {
            void ready(String name, String script);
        }

        public static void choose(final Activity a, final OnReady cb) {
            LinearLayout list = new LinearLayout(a);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(a, 16), dp(a, 8), dp(a, 16), dp(a, 8));
            final AlertDialog[] dlg = new AlertDialog[1];
            for (int i = 0; i < TITLES.length; i++) {
                final int idx = i;
                list.addView(optionRow(a, ICONS[i], TITLES[i], DESCS[i], v -> {
                    dlg[0].dismiss();
                    ask(a, idx, cb);
                }), lpTop(a, i == 0 ? 0 : 8));
            }
            dlg[0] = new AlertDialog.Builder(a).setTitle("新建任务：从哪种开始？").setView(list)
                    .setNegativeButton("取消", null).show();
        }

        private static void ask(final Activity a, final int idx, final OnReady cb) {
            if (idx == 3) {
                cb.ready("新任务", HEAD);
                return;
            }
            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(a, 20), dp(a, 8), dp(a, 20), 0);
            final EditText app = field(a, "应用名，如：微信", InputType.TYPE_CLASS_TEXT);
            final EditText second = field(a, idx == 0 ? "要点的按钮上的文字，如：签到" : idx == 1 ? "网址，如：https://example.com" : "滑几次，如：30",
                    idx == 2 ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT);
            if (idx != 1) {
                box.addView(tv(a, "要打开哪个 App？", 14, C_TEXT, true));
                box.addView(app, lpTop(a, 6));
                box.addView(btn(a, "从已安装应用里选", B_SOFT, v -> StepPicker.pickApp(a, app)), lpTop(a, 8));
            }
            box.addView(tv(a, idx == 0 ? "要点哪个按钮？" : idx == 1 ? "打开哪个网页？" : "往上滑几次？", 14, C_TEXT, true), lpTop(a, idx == 1 ? 0 : 14));
            box.addView(second, lpTop(a, 6));
            if (idx == 0) box.addView(tv(a, "不确定文字？先随便填，建好后在步骤里用「屏幕取文字」改。", 12, C_MUTED, false), lpTop(a, 6));
            final AlertDialog d = new AlertDialog.Builder(a).setTitle(TITLES[idx]).setView(box)
                    .setPositiveButton("生成任务", null).setNegativeButton("取消", null).show();
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String ap = app.getText().toString().trim(), s2 = second.getText().toString().trim();
                if ((idx != 1 && ap.isEmpty()) || s2.isEmpty()) {
                    toast(a, "还有没填的");
                    return;
                }
                d.dismiss();
                String name = Step.appLabel(a, ap);
                if (idx == 0) {
                    cb.ready(name + " · " + s2, HEAD + "启动 " + ap + "\n等待 8\n点击文字 " + s2 + "\n等待 2\n主页\n");
                } else if (idx == 1) {
                    cb.ready("打开网页", HEAD + "打开链接 " + s2 + "\n");
                } else {
                    cb.ready(name + " · 自动滑", HEAD + "启动 " + ap + "\n等待 8\n重复 " + s2 + " 上滑\n主页\n");
                }
            });
        }
    }

    /** 带图标、标题、说明的一行（模板/分类列表用） */
    static View optionRow(Context c, String icon, String title, String desc, View.OnClickListener l) {
        LinearLayout r = row(c);
        r.setBackground(ripple(outline(c, C_CARD, C_LINE, 14)));
        r.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        r.setClickable(true);
        r.setOnClickListener(l);
        TextView ic = tv(c, icon, 22, C_TEXT, false);
        r.addView(ic);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(tv(c, title, 15, C_TEXT, true));
        col.addView(tv(c, desc, 12, C_MUTED, false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
        p.leftMargin = dp(c, 12);
        r.addView(col, p);
        r.addView(tv(c, "›", 20, C_MUTED, false));
        return r;
    }

    // =====================================================================
    // 步骤选择器：先选分类 → 再选命令 → 填参数（可以直接到屏幕上取）
    // =====================================================================
    public static class StepPicker {
        public interface OnStepChosen {
            void onStep(Step step);
        }

        /** {图标, 分类, 说明, 命令...} */
        static final String[][] GROUPS = {
                {"👆", "点击 / 滑动", "按屏幕位置点、长按、滑动", "点击", "双击", "长按", "滑动", "上滑", "下滑", "左滑", "右滑"},
                {"🔤", "按文字操作", "找到写着某些字的按钮再点", "点击文字", "等待文字", "滚动到文字", "长按文字", "等待文字消失", "输入文字", "清空输入", "粘贴"},
                {"🚀", "打开", "打开应用、网页、系统设置", "启动", "打开链接", "打开设置", "停止应用"},
                {"⏱", "等待 / 流程", "等几秒、重复、如果…就…", "等待", "重复", "如果文字"},
                {"💡", "屏幕", "亮屏、解锁、锁屏、亮度", "亮屏", "上滑解锁", "锁屏", "亮度"},
                {"⚙️", "系统按键", "返回、桌面、音量、通知", "返回", "主页", "最近", "通知栏", "音量+", "音量-", "静音", "震动", "通知", "结束任务"},
                {"✏️", "自定义", "直接写一行命令（高级）", "自定义"},
        };

        static String cmdDesc(String c) {
            switch (c) {
                case "点击": return "点屏幕上某个位置";
                case "双击": return "在某个位置快速点两下";
                case "长按": return "在某个位置按住不放";
                case "滑动": return "从一点滑到另一点";
                case "上滑": return "从下往上滑（看下一条）";
                case "下滑": return "从上往下滑";
                case "左滑": return "从右往左滑";
                case "右滑": return "从左往右滑";
                case "点击文字": return "找到这几个字并点它（最常用）";
                case "等待文字": return "等某个字出现再继续";
                case "滚动到文字": return "一直往下翻，直到看到某个字";
                case "长按文字": return "找到这几个字并长按";
                case "等待文字消失": return "等“加载中”之类的字消失";
                case "输入文字": return "往当前输入框里填字";
                case "清空输入": return "清空当前输入框";
                case "粘贴": return "把剪贴板内容填进输入框";
                case "启动": return "打开一个已安装的应用";
                case "打开链接": return "用浏览器打开网址";
                case "打开设置": return "打开某个系统设置页";
                case "停止应用": return "打开应用详情页，手动强停";
                case "等待": return "停几秒，等页面加载";
                case "重复": return "把一个动作做很多次";
                case "如果文字": return "屏幕上有某个字才做某件事";
                case "亮屏": return "点亮屏幕";
                case "上滑解锁": return "在无密码锁屏上滑开";
                case "锁屏": return "锁屏（安卓 9 以上）";
                case "亮度": return "调屏幕亮度";
                case "返回": return "按返回键";
                case "主页": return "回到桌面";
                case "最近": return "打开最近任务";
                case "通知栏": return "拉下通知栏";
                case "震动": return "震一下提醒自己";
                case "通知": return "发一条通知";
                case "结束任务": return "回桌面并结束";
                case "自定义": return "按命令格式手写一行";
                default: return "";
            }
        }

        static final Set<String> NO_PARAM = new HashSet<>(Arrays.asList("亮屏", "上滑解锁", "锁屏", "结束任务",
                "返回", "主页", "最近", "通知栏", "音量+", "音量-", "静音", "清空输入", "粘贴"));

        public static void showPicker(final Activity act, final OnStepChosen cb) {
            LinearLayout list = new LinearLayout(act);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), dp(act, 8));
            final AlertDialog[] dlg = new AlertDialog[1];
            for (int i = 0; i < GROUPS.length; i++) {
                final String[] g = GROUPS[i];
                list.addView(optionRow(act, g[0], g[1], g[2], v -> {
                    dlg[0].dismiss();
                    if (g.length == 4) showParamForm(act, g[3], "", cb);
                    else showCommands(act, g, cb);
                }), lpTop(act, i == 0 ? 0 : 8));
            }
            ScrollView sv = new ScrollView(act);
            sv.addView(list);
            dlg[0] = new AlertDialog.Builder(act).setTitle("添加步骤：要做什么？").setView(sv)
                    .setNegativeButton("取消", null).show();
        }

        private static void showCommands(final Activity act, final String[] g, final OnStepChosen cb) {
            LinearLayout list = new LinearLayout(act);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), dp(act, 8));
            final AlertDialog[] dlg = new AlertDialog[1];
            for (int i = 3; i < g.length; i++) {
                final String cmd = g[i];
                list.addView(optionRow(act, new Step(cmd, "").icon(), cmd, cmdDesc(cmd), v -> {
                    dlg[0].dismiss();
                    showParamForm(act, cmd, "", cb);
                }), lpTop(act, i == 3 ? 0 : 8));
            }
            ScrollView sv = new ScrollView(act);
            sv.addView(list);
            dlg[0] = new AlertDialog.Builder(act).setTitle(g[0] + " " + g[1]).setView(sv)
                    .setNegativeButton("返回", (d, w) -> showPicker(act, cb)).show();
        }

        /** 到屏幕上取点/取文字：先把编辑页退到后台，取完自动回来 */
        static void startPick(final Activity act, int mode, final AutoService.PickCallback cb) {
            AutoService s = AutoService.instance;
            if (s == null) {
                toast(act, "要先开启无障碍服务，才能到屏幕上选");
                return;
            }
            if (s.isBusy()) {
                toast(act, "有任务正在运行，等它结束再选");
                return;
            }
            s.beginPick(mode, cb);
            act.moveTaskToBack(true);
        }

        static String fmtCoord(float v, int total, boolean pct) {
            if (pct) return String.format(Locale.US, "%.1f%%", v * 100f / total);
            return String.valueOf(Math.round(v));
        }

        private static TextView label(Activity a, String s) {
            TextView t = tv(a, s, 13, C_MUTED, true);
            t.setPadding(0, dp(a, 12), 0, dp(a, 4));
            return t;
        }

        /** 按命令弹参数表单；无参数的命令直接添加。参数不全时弹窗不关，方便改。 */
        public static void showParamForm(final Activity act, String cmdIn, String preset, final OnStepChosen cb) {
            final String cmd = Step.norm(cmdIn);
            if (NO_PARAM.contains(cmd)) {
                cb.onStep(new Step(cmd, ""));
                return;
            }
            if (cmd.equals("打开设置")) {
                final String[] items = {"无障碍", "电池", "应用详情", "通知", "精确闹钟"};
                new AlertDialog.Builder(act).setTitle("打开哪个设置页？")
                        .setItems(items, (d, w) -> cb.onStep(new Step("打开设置", items[w])))
                        .setNegativeButton("取消", null).show();
                return;
            }
            final String pre = preset == null ? "" : preset.trim();
            final String[] pp = pre.isEmpty() ? new String[0] : pre.split("\\s+");
            final int[] wh = screenSize(act);
            LinearLayout root = new LinearLayout(act);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(act, 20), dp(act, 4), dp(act, 20), dp(act, 8));
            TextView desc = tv(act, cmdDesc(cmd), 13, C_MUTED, false);
            root.addView(desc);
            final List<EditText> f = new ArrayList<>();
            final int TXT = InputType.TYPE_CLASS_TEXT;
            final int NUM = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;

            switch (cmd) {
                case "点击":
                case "双击":
                case "长按": {
                    final EditText x = field(act, "X，如 540 或 50%", TXT), y = field(act, "Y，如 1200 或 30%", TXT);
                    if (pp.length > 0) x.setText(pp[0]);
                    if (pp.length > 1) y.setText(pp[1]);
                    final CheckBox pct = new CheckBox(act);
                    pct.setText("按屏幕比例保存（换手机也能用）");
                    pct.setChecked(true);
                    root.addView(btn(act, "📍 到屏幕上点一下，自动填位置", B_SOFT, v -> startPick(act, AutoService.PICK_POINT, (pts, t) -> {
                        if (pts == null) return;
                        x.setText(fmtCoord(pts[0], wh[0], pct.isChecked()));
                        y.setText(fmtCoord(pts[1], wh[1], pct.isChecked()));
                        toast(act, "已取到位置");
                    })), lpTop(act, 10));
                    root.addView(pct);
                    LinearLayout r = row(act);
                    r.addView(x, lpWeight(act, 0));
                    r.addView(y, lpWeight(act, 4));
                    root.addView(label(act, "或手动填写坐标（你的屏幕 " + wh[0] + "×" + wh[1] + "）"));
                    root.addView(r);
                    f.add(x);
                    f.add(y);
                    if (cmd.equals("长按")) {
                        EditText ms = field(act, "按住多少毫秒（默认 800）", NUM);
                        if (pp.length > 2) ms.setText(pp[2]);
                        root.addView(ms, lpTop(act, 8));
                        f.add(ms);
                    }
                    break;
                }
                case "滑动": {
                    final EditText[] e = {field(act, "起点 X", TXT), field(act, "起点 Y", TXT),
                            field(act, "终点 X", TXT), field(act, "终点 Y", TXT), field(act, "用时毫秒（默认 400）", NUM)};
                    for (int i = 0; i < e.length && i < pp.length; i++) e[i].setText(pp[i]);
                    final CheckBox pct = new CheckBox(act);
                    pct.setText("按屏幕比例保存（换手机也能用）");
                    pct.setChecked(true);
                    root.addView(btn(act, "📍 到屏幕上划一下，自动填起点终点", B_SOFT, v -> startPick(act, AutoService.PICK_SWIPE, (pts, t) -> {
                        if (pts == null) return;
                        for (int i = 0; i < 4; i++) e[i].setText(fmtCoord(pts[i], wh[i % 2], pct.isChecked()));
                        toast(act, "已取到滑动轨迹");
                    })), lpTop(act, 10));
                    root.addView(pct);
                    root.addView(label(act, "或手动填写"));
                    LinearLayout r1 = row(act), r2 = row(act);
                    r1.addView(e[0], lpWeight(act, 0));
                    r1.addView(e[1], lpWeight(act, 4));
                    r2.addView(e[2], lpWeight(act, 0));
                    r2.addView(e[3], lpWeight(act, 4));
                    root.addView(r1);
                    root.addView(r2, lpTop(act, 8));
                    root.addView(e[4], lpTop(act, 8));
                    f.addAll(Arrays.asList(e));
                    break;
                }
                case "上滑":
                case "下滑":
                case "左滑":
                case "右滑": {
                    EditText ms = field(act, "用时毫秒（可不填）", NUM);
                    if (pp.length > 0) ms.setText(pp[0]);
                    root.addView(ms, lpTop(act, 10));
                    f.add(ms);
                    break;
                }
                case "等待": {
                    final EditText sec = field(act, "等几秒，如 5（可写 0.5）", NUM);
                    if (pp.length > 0) sec.setText(pp[0]);
                    root.addView(sec, lpTop(act, 10));
                    LinearLayout chips = row(act);
                    for (final String s : new String[]{"1", "3", "5", "10", "30"}) {
                        chips.addView(btn(act, s + " 秒", B_SMALL, v -> sec.setText(s)), lpLeft(act, s.equals("1") ? 0 : 6));
                    }
                    root.addView(chips, lpTop(act, 8));
                    f.add(sec);
                    break;
                }
                case "点击文字":
                case "等待文字":
                case "滚动到文字":
                case "长按文字":
                case "等待文字消失": {
                    final EditText txt = field(act, "屏幕上的文字，如：签到", TXT);
                    EditText extra = null;
                    String body = pre;
                    if (cmd.equals("长按文字") || cmd.equals("等待文字消失")) {
                        extra = field(act, cmd.equals("长按文字") ? "按住毫秒（默认 800）" : "最多等几秒（默认 30）", NUM);
                        if (pp.length > 1 && pp[pp.length - 1].matches("\\d+")) {
                            extra.setText(pp[pp.length - 1]);
                            body = pre.substring(0, pre.lastIndexOf(pp[pp.length - 1])).trim();
                        }
                    }
                    txt.setText(body);
                    root.addView(btn(act, "📍 到屏幕上点一下文字，自动识别", B_SOFT, v -> startPick(act, AutoService.PICK_TEXT, (pts, t) -> {
                        if (t == null) return;
                        if (t.isEmpty()) toast(act, "那个位置没识别到文字，可以换个位置或手动填写");
                        else {
                            txt.setText(t);
                            toast(act, "识别到：" + t);
                        }
                    })), lpTop(act, 10));
                    root.addView(label(act, "或手动填写（要和屏幕上一字不差）"));
                    root.addView(txt);
                    f.add(txt);
                    if (extra != null) {
                        root.addView(extra, lpTop(act, 8));
                        f.add(extra);
                    }
                    break;
                }
                case "输入文字": {
                    EditText txt = field(act, "要填进去的文字", TXT);
                    txt.setText(pre);
                    root.addView(txt, lpTop(act, 10));
                    root.addView(tv(act, "提示：前面要先有一步点中输入框。", 12, C_MUTED, false), lpTop(act, 6));
                    f.add(txt);
                    break;
                }
                case "启动": {
                    final EditText app = field(act, "应用名或包名，如：微信", TXT);
                    app.setText(pre);
                    root.addView(btn(act, "从已安装应用里选", B_SOFT, v -> pickApp(act, app)), lpTop(act, 10));
                    root.addView(label(act, "或手动填写"));
                    root.addView(app);
                    f.add(app);
                    break;
                }
                case "停止应用": {
                    final EditText app = field(act, "应用包名", TXT);
                    app.setText(pre);
                    root.addView(btn(act, "从已安装应用里选", B_SOFT, v -> pickApp(act, app)), lpTop(act, 10));
                    root.addView(app, lpTop(act, 8));
                    f.add(app);
                    break;
                }
                case "打开链接": {
                    EditText url = field(act, "https://example.com", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                    url.setText(pre);
                    root.addView(url, lpTop(act, 10));
                    f.add(url);
                    break;
                }
                case "亮度":
                case "震动": {
                    EditText v = field(act, cmd.equals("亮度") ? "0~100，如 80" : "震动毫秒，如 200", NUM);
                    if (pp.length > 0) v.setText(pp[0]);
                    root.addView(v, lpTop(act, 10));
                    f.add(v);
                    break;
                }
                case "通知": {
                    EditText t = field(act, "标题，如：签到完成（不要有空格）", TXT), c = field(act, "内容（可不填）", TXT);
                    if (pp.length > 0) t.setText(pp[0]);
                    if (pp.length > 1) c.setText(pre.substring(pre.indexOf(' ') + 1));
                    root.addView(t, lpTop(act, 10));
                    root.addView(c, lpTop(act, 8));
                    f.add(t);
                    f.add(c);
                    break;
                }
                case "重复":
                case "如果文字": {
                    boolean rep = cmd.equals("重复");
                    final EditText first = field(act, rep ? "做几次，如 5" : "屏幕上的文字（不要有空格）", rep ? NUM : TXT);
                    final EditText sub = field(act, "要做的动作", TXT);
                    if (pp.length > 0) first.setText(pp[0]);
                    if (pp.length > 1) sub.setText(pre.substring(pre.indexOf(' ') + 1));
                    root.addView(label(act, rep ? "重复几次" : "如果屏幕上有"));
                    root.addView(first);
                    if (!rep) {
                        root.addView(btn(act, "📍 到屏幕上点选文字", B_SMALL, v -> startPick(act, AutoService.PICK_TEXT, (pts, t) -> {
                            if (t != null && !t.isEmpty()) first.setText(t.split("\\s+")[0]);
                        })), lpTop(act, 6));
                    }
                    root.addView(label(act, "就做这个动作"));
                    root.addView(sub);
                    root.addView(btn(act, "选一个动作", B_SOFT, v -> showSubPicker(act, sub)), lpTop(act, 8));
                    f.add(first);
                    f.add(sub);
                    break;
                }
                default: {
                    EditText raw = field(act, "整行命令，如：点击 540 1200", TXT);
                    raw.setText(pre);
                    root.addView(raw, lpTop(act, 10));
                    root.addView(btn(act, "命令速查", B_SMALL, v -> Help.showText(act, "命令速查", Help.COMMANDS)), lpTop(act, 8));
                    f.add(raw);
                }
            }

            ScrollView sv = new ScrollView(act);
            sv.addView(root);
            final AlertDialog d = new AlertDialog.Builder(act).setTitle(new Step(cmd, "").icon() + " " + cmd)
                    .setView(sv).setPositiveButton("确定", null).setNegativeButton("取消", null).show();
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String err = validate(cmd, f);
                if (err != null) {
                    toast(act, err);
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (EditText e : f) {
                    String s = e.getText().toString().trim();
                    if (s.isEmpty()) continue;
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(s);
                }
                d.dismiss();
                if (cmd.equals("自定义")) {
                    Step parsed = Step.parse(sb.toString());
                    cb.onStep(parsed != null ? parsed : Step.customLine(sb.toString()));
                } else {
                    cb.onStep(new Step(cmd, sb.toString()));
                }
            });
        }

        private static String val(List<EditText> f, int i) {
            return i < f.size() ? f.get(i).getText().toString().trim() : "";
        }

        /** 返回 null 表示没问题；否则返回提示 */
        private static String validate(String cmd, List<EditText> f) {
            switch (cmd) {
                case "点击":
                case "双击":
                case "长按":
                    if (val(f, 0).isEmpty() || val(f, 1).isEmpty()) return "请先取位置，或填好 X 和 Y";
                    return null;
                case "滑动":
                    for (int i = 0; i < 4; i++) if (val(f, i).isEmpty()) return "起点和终点都要有";
                    return null;
                case "上滑":
                case "下滑":
                case "左滑":
                case "右滑":
                    return null;
                case "重复":
                    if (val(f, 0).isEmpty()) return "要填重复几次";
                    if (val(f, 1).isEmpty()) return "要选一个动作";
                    return null;
                case "如果文字":
                    if (val(f, 0).isEmpty()) return "要填文字";
                    if (val(f, 0).contains(" ")) return "这里的文字不能有空格";
                    if (val(f, 1).isEmpty()) return "要选一个动作";
                    return null;
                case "通知":
                    if (val(f, 0).isEmpty()) return "要填标题";
                    if (val(f, 0).contains(" ")) return "标题不能有空格";
                    return null;
                default:
                    if (val(f, 0).isEmpty()) return "还有没填的";
                    return null;
            }
        }

        /** “重复 / 如果文字”里的子动作：选命令后弹出它自己的表单 */
        static void showSubPicker(final Activity act, final EditText target) {
            final List<String> cmds = new ArrayList<>();
            final List<String> labels = new ArrayList<>();
            for (String[] g : GROUPS) {
                for (int i = 3; i < g.length; i++) {
                    String c = g[i];
                    if (c.equals("重复") || c.equals("如果文字") || c.equals("自定义")) continue;
                    cmds.add(c);
                    labels.add(c + " — " + cmdDesc(c));
                }
            }
            new AlertDialog.Builder(act).setTitle("选一个动作")
                    .setItems(labels.toArray(new String[0]), (d, w) ->
                            showParamForm(act, cmds.get(w), "", s -> target.setText(s.toLine())))
                    .setNegativeButton("取消", null).show();
        }

        /** 应用选择器：按名字排序、去重 */
        public static void pickApp(final Activity act, final EditText target) {
            PackageManager pm = act.getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            final List<String[]> apps = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
                if (seen.add(r.activityInfo.packageName)) {
                    apps.add(new String[]{r.loadLabel(pm).toString(), r.activityInfo.packageName});
                }
            }
            final Collator col = Collator.getInstance(Locale.CHINA);
            Collections.sort(apps, (x, y) -> col.compare(x[0], y[0]));
            String[] labels = new String[apps.size()];
            for (int i = 0; i < apps.size(); i++) labels[i] = apps.get(i)[0];
            new AlertDialog.Builder(act).setTitle("选择应用")
                    .setItems(labels, (d, w) -> target.setText(apps.get(w)[1]))
                    .setNegativeButton("取消", null).show();
        }
    }

    // =====================================================================
    // 首页
    // =====================================================================
    public static class MainActivity extends Activity {
        private LinearLayout content;
        private boolean setupExpanded = false;
        private final Handler h = new Handler(Looper.getMainLooper());
        private int lastRunning = -1;
        private long lastFull = 0;
        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                // 运行状态变化时马上刷新，否则每 30 秒刷新一次倒计时
                int now = AutoService.runningTaskId;
                if (now != lastRunning || System.currentTimeMillis() - lastFull > 30000) refresh();
                h.postDelayed(this, 2000);
            }
        };

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            prepWindow(this);
            ScrollView sv = new ScrollView(this);
            sv.setBackgroundColor(C_BG);
            content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(this, 16), dp(this, 18), dp(this, 16), dp(this, 40));
            sv.addView(content);
            setContentView(sv);
        }

        @Override
        protected void onResume() {
            super.onResume();
            Scheduler.scheduleAll(this);
            refresh();
            h.postDelayed(tick, 2000);
        }

        @Override
        protected void onPause() {
            super.onPause();
            h.removeCallbacks(tick);
        }

        @Override
        public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            refresh();
        }

        private void refresh() {
            lastRunning = AutoService.runningTaskId;
            lastFull = System.currentTimeMillis();
            content.removeAllViews();
            List<Task> tasks = TaskStore.load(this);
            Collections.sort(tasks, (a, b) -> a.hour != b.hour ? a.hour - b.hour : a.minute - b.minute);

            // ---- 标题 ----
            LinearLayout head = row(this);
            LinearLayout tcol = new LinearLayout(this);
            tcol.setOrientation(LinearLayout.VERTICAL);
            tcol.addView(tv(this, "定时助手", 26, C_TEXT, true));
            tcol.addView(tv(this, "到点自动帮你操作手机", 13, C_MUTED, false));
            head.addView(tcol, new LinearLayout.LayoutParams(0, WRAP, 1f));
            head.addView(btn(this, "⋯ 更多", B_GHOST, v -> moreMenu()));
            content.addView(head);

            // ---- 状态卡 ----
            content.addView(heroCard(tasks), lpTop(this, 16));

            // ---- 首次设置 ----
            int done = Setup.doneCount(this);
            if (done < Setup.COUNT || setupExpanded) content.addView(setupCard(done), lpTop(this, 12));

            // ---- 任务 ----
            LinearLayout th = row(this);
            th.addView(tv(this, "我的任务" + (tasks.isEmpty() ? "" : "（" + tasks.size() + "）"), 18, C_TEXT, true),
                    new LinearLayout.LayoutParams(0, WRAP, 1f));
            if (!tasks.isEmpty()) th.addView(btn(this, "＋ 新建", B_PRIMARY, v -> newTask()));
            content.addView(th, lpTop(this, 22));

            if (tasks.isEmpty()) {
                LinearLayout e = card(this);
                e.setGravity(Gravity.CENTER_HORIZONTAL);
                e.setPadding(dp(this, 20), dp(this, 28), dp(this, 20), dp(this, 24));
                e.addView(tv(this, "🕗", 40, C_TEXT, false));
                TextView t1 = tv(this, "还没有任务", 17, C_TEXT, true);
                t1.setPadding(0, dp(this, 8), 0, 0);
                e.addView(t1);
                TextView t2 = tv(this, "选一个模板，十几秒就能建好", 13, C_MUTED, false);
                t2.setPadding(0, dp(this, 4), 0, dp(this, 16));
                e.addView(t2);
                e.addView(btn(this, "＋ 新建第一个任务", B_PRIMARY, v -> newTask()));
                content.addView(e, lpTop(this, 10));
            } else {
                for (Task t : tasks) content.addView(taskCard(t), lpTop(this, 10));
            }
        }

        private View heroCard(List<Task> tasks) {
            boolean accOk = Setup.done(this, 0);
            int done = Setup.doneCount(this);
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(this, 18), dp(this, 16), dp(this, 18), dp(this, 16));
            int bg = !accOk ? C_RED_SOFT : done < Setup.COUNT ? C_ORANGE_SOFT : C_GREEN_SOFT;
            int fg = !accOk ? C_RED : done < Setup.COUNT ? C_ORANGE : C_GREEN;
            c.setBackground(round(this, bg, 18));
            String title = !accOk ? "⚠ 无障碍服务没开，任务不会执行"
                    : done < Setup.COUNT ? "还差 " + (Setup.COUNT - done) + " 项设置，到点可能不执行" : "✅ 一切就绪";
            c.addView(tv(this, title, 17, fg, true));

            String line;
            Task running = null;
            for (Task t : tasks) if (t.id == AutoService.runningTaskId) running = t;
            if (running != null) {
                line = "▶ 正在运行「" + running.name + "」，屏幕顶部有进度条，可随时停止";
            } else {
                Task next = null;
                long nextWhen = Long.MAX_VALUE;
                for (Task t : tasks) {
                    if (!t.enabled) continue;
                    long w = Scheduler.nextTime(t);
                    if (w > 0 && w < nextWhen) {
                        nextWhen = w;
                        next = t;
                    }
                }
                line = next == null ? "还没有启用的定时任务"
                        : "下一个：「" + next.name + "」 " + fmtWhen(nextWhen) + "（" + fmtLeft(nextWhen) + "）";
            }
            TextView l2 = tv(this, line, 14, C_TEXT, false);
            l2.setPadding(0, dp(this, 6), 0, 0);
            c.addView(l2);

            if (!accOk) {
                c.addView(btn(this, "去开启无障碍服务", B_PRIMARY, v -> Setup.open(this, 0)), lpTop(this, 12));
            } else if (done == Setup.COUNT && !setupExpanded) {
                TextView more = tv(this, "查看设置项 ›", 13, C_GREEN, true);
                more.setPadding(0, dp(this, 8), 0, 0);
                more.setOnClickListener(v -> {
                    setupExpanded = true;
                    refresh();
                });
                c.addView(more);
            }
            return c;
        }

        private View setupCard(int done) {
            LinearLayout c = card(this);
            LinearLayout hr = row(this);
            hr.addView(tv(this, "首次设置", 16, C_TEXT, true));
            hr.addView(pill(this, done + "/" + Setup.COUNT, done == Setup.COUNT ? C_GREEN : C_PRIMARY,
                    done == Setup.COUNT ? C_GREEN_SOFT : C_PRIMARY_SOFT), lpLeft(this, 8));
            View sp = new View(this);
            hr.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
            if (done == Setup.COUNT) {
                hr.addView(btn(this, "收起", B_SMALL, v -> {
                    setupExpanded = false;
                    refresh();
                }));
            }
            c.addView(hr);

            // 进度条
            LinearLayout bar = new LinearLayout(this);
            bar.setBackground(round(this, C_LINE, 3));
            View fill = new View(this);
            fill.setBackground(round(this, done == Setup.COUNT ? C_GREEN : C_PRIMARY, 3));
            bar.addView(fill, new LinearLayout.LayoutParams(0, dp(this, 6), done));
            View rest = new View(this);
            bar.addView(rest, new LinearLayout.LayoutParams(0, dp(this, 6), Setup.COUNT - done));
            c.addView(bar, lpTop(this, 10));

            for (int i = 0; i < Setup.COUNT; i++) {
                final int idx = i;
                boolean ok = Setup.done(this, i);
                LinearLayout r = row(this);
                r.setPadding(0, dp(this, 12), 0, 0);
                r.addView(tv(this, ok ? "✅" : "⭕", 16, C_TEXT, false));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(tv(this, (i + 1) + ". " + Setup.NAMES[i], 15, ok ? C_MUTED : C_TEXT, true));
                col.addView(tv(this, Setup.WHY[i], 12, C_MUTED, false));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
                p.leftMargin = dp(this, 10);
                r.addView(col, p);
                if (ok) {
                    r.addView(pill(this, "已完成", C_GREEN, C_GREEN_SOFT));
                } else if (i == 4) {
                    LinearLayout two = new LinearLayout(this);
                    two.setOrientation(LinearLayout.VERTICAL);
                    two.addView(btn(this, "去设置", B_SOFT, v -> Setup.open(this, 4)));
                    two.addView(btn(this, "我已设置", B_SMALL, v -> {
                        TaskStore.setFlag(this, "autostart_ok", true);
                        refresh();
                    }), lpTop(this, 6));
                    r.addView(two);
                } else {
                    r.addView(btn(this, "去开启", B_SOFT, v -> Setup.open(this, idx)));
                }
                c.addView(r);
            }
            if (Setup.lockScreenSecure(this)) {
                TextView w = tv(this, "🔒 检测到锁屏密码：「上滑解锁」会失败。需要在锁屏时自动操作的任务，请关闭锁屏密码。", 13, C_ORANGE, false);
                w.setBackground(round(this, C_ORANGE_SOFT, 10));
                w.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
                c.addView(w, lpTop(this, 14));
            }
            c.addView(btn(this, "各品牌手机设置说明", B_SMALL, v -> Help.showText(this, "各品牌手机设置说明", Help.BRANDS)), lpTop(this, 12));
            return c;
        }

        private View taskCard(final Task t) {
            LinearLayout c = card(this);
            c.setBackground(ripple(outline(this, C_CARD, C_LINE, 16)));
            c.setClickable(true);
            c.setOnClickListener(v -> openEdit(t.id));
            boolean on = t.enabled;

            LinearLayout top = row(this);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(tv(this, t.timeText(), 30, on ? C_TEXT : C_MUTED, true));
            left.addView(tv(this, t.daysText(), 12, C_MUTED, false));
            top.addView(left);

            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            TextView name = tv(this, t.name, 16, on ? C_TEXT : C_MUTED, true);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(name);
            long w = Scheduler.nextTime(t);
            String meta = Step.parseScript(t.script).size() + " 个步骤 · "
                    + (on ? (w > 0 ? "下次 " + fmtWhen(w) : "没选日期") : "已暂停");
            mid.addView(tv(this, meta, 12, C_MUTED, false));
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            mp.leftMargin = dp(this, 16);
            top.addView(mid, mp);

            Switch sw = new Switch(this);
            sw.setChecked(on);
            sw.setOnCheckedChangeListener((b, checked) -> {
                t.enabled = checked;
                TaskStore.put(this, t);
                Scheduler.schedule(this, t);
                refresh();
                Toast.makeText(this, checked ? "已开启「" + t.name + "」" : "已暂停「" + t.name + "」", Toast.LENGTH_SHORT).show();
            });
            top.addView(sw);
            c.addView(top);

            LinearLayout bottom = row(this);
            if (AutoService.runningTaskId == t.id) {
                bottom.addView(pill(this, "▶ 运行中", C_PRIMARY, C_PRIMARY_SOFT));
            } else {
                JSONObject last = TaskStore.getLastRun(this, t.id);
                if (last == null) {
                    bottom.addView(pill(this, "还没运行过", C_MUTED, 0xFFF1F3F7));
                } else {
                    int fail = last.optInt("fail");
                    boolean stopped = last.optBoolean("stopped");
                    String when = fmtWhen(last.optLong("time"));
                    if (fail == 0 && !stopped) bottom.addView(pill(this, "✅ " + when + " 成功", C_GREEN, C_GREEN_SOFT));
                    else if (fail > 0) bottom.addView(pill(this, "⚠ " + when + " 有 " + fail + " 步失败", C_RED, C_RED_SOFT));
                    else bottom.addView(pill(this, "⏹ " + when + " 中途停止", C_ORANGE, C_ORANGE_SOFT));
                }
            }
            View gap = new View(this);
            bottom.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));
            bottom.addView(btn(this, "▶ 运行", B_SMALL, v -> runTask(t)));
            bottom.addView(btn(this, "⋯", B_SMALL, v -> taskMenu(t)), lpLeft(this, 6));
            c.addView(bottom, lpTop(this, 12));
            return c;
        }

        private void openEdit(int id) {
            Intent i = new Intent(this, EditActivity.class);
            i.putExtra("id", id);
            startActivity(i);
        }

        private void newTask() {
            Templates.choose(this, (name, script) -> {
                Intent i = new Intent(this, EditActivity.class);
                i.putExtra("name", name);
                i.putExtra("script", script);
                startActivity(i);
            });
        }

        static boolean ensureService(final Activity a) {
            if (AutoService.instance != null) return true;
            new AlertDialog.Builder(a).setTitle("无障碍服务没开")
                    .setMessage("任务要靠无障碍服务来点击和滑动。开启后再回来运行。")
                    .setPositiveButton("去开启", (d, w) -> Setup.open(a, 0))
                    .setNegativeButton("取消", null).show();
            return false;
        }

        private void runTask(Task t) {
            if (!ensureService(this)) return;
            if (AutoService.instance.isBusy()) {
                toast(this, "已有任务在运行，请等它结束或点顶部的「停止」");
                return;
            }
            Scheduler.runNow(this, t.id, 0, -1, 3);
            toast(this, "3 秒后开始。屏幕顶部会显示进度，可随时停止");
            moveTaskToBack(true);
        }

        private void taskMenu(final Task t) {
            String[] items = {"✎ 编辑", "🔒 10 秒后运行（可先锁屏，测亮屏和解锁）", "⧉ 复制一份", "🗑 删除"};
            new AlertDialog.Builder(this).setTitle(t.name).setItems(items, (d, w) -> {
                if (w == 0) openEdit(t.id);
                else if (w == 1) {
                    if (!ensureService(this)) return;
                    Scheduler.scheduleTest(this, t.id, 10);
                    toast(this, "10 秒后开始。现在可以按电源键锁屏");
                } else if (w == 2) {
                    Task copy = TaskStore.duplicate(this, t.id);
                    refresh();
                    if (copy != null) toast(this, "已复制为「" + copy.name + "」（默认暂停）");
                } else {
                    new AlertDialog.Builder(this).setMessage("确定删除「" + t.name + "」？")
                            .setPositiveButton("删除", (d2, w2) -> {
                                Scheduler.cancel(this, t.id);
                                TaskStore.delete(this, t.id);
                                refresh();
                            }).setNegativeButton("取消", null).show();
                }
            }).show();
        }

        private void moreMenu() {
            String[] items = {"导出全部任务（复制到剪贴板）", "导入任务", "命令速查", "各品牌手机设置说明", "查看首次设置"};
            new AlertDialog.Builder(this).setItems(items, (d, w) -> {
                if (w == 0) exportTasks();
                else if (w == 1) importTasks();
                else if (w == 2) Help.showText(this, "命令速查", Help.COMMANDS);
                else if (w == 3) Help.showText(this, "各品牌手机设置说明", Help.BRANDS);
                else {
                    setupExpanded = true;
                    refresh();
                }
            }).show();
        }

        private void exportTasks() {
            String json = TaskStore.exportJson(this);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("autotask-tasks", json));
            toast(this, "已复制 " + TaskStore.load(this).size() + " 个任务，粘贴到备忘录或发给自己保存即可");
        }

        private void importTasks() {
            final EditText et = field(this, "粘贴之前导出的内容", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            et.setMinLines(5);
            et.setGravity(Gravity.TOP | Gravity.START);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = cm == null ? null : cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                if (cs != null && cs.toString().trim().startsWith("[")) et.setText(cs);
            }
            FrameLayout box = new FrameLayout(this);
            box.setPadding(dp(this, 20), dp(this, 8), dp(this, 20), 0);
            box.addView(et);
            new AlertDialog.Builder(this).setTitle("导入任务（不会覆盖现有任务）").setView(box)
                    .setPositiveButton("导入", (d, w) -> {
                        try {
                            int n = TaskStore.importJson(this, et.getText().toString());
                            Scheduler.scheduleAll(this);
                            refresh();
                            toast(this, "成功导入 " + n + " 个任务");
                        } catch (Exception e) {
                            Help.showText(this, "导入失败", e.getMessage());
                        }
                    }).setNegativeButton("取消", null).show();
        }
    }

    // =====================================================================
    // 编辑任务
    // =====================================================================
    public static class EditActivity extends Activity {
        private Task task;
        private List<Step> steps = new ArrayList<>();
        private EditText nameEt;
        private TextView timeTv, titleTv, stepsCount;
        private final TextView[] dayChips = new TextView[7];
        private int curDays;
        private Switch enabledSw, stopSw;
        private LinearLayout stepsBox, runBox;
        private String original = "";
        private boolean wasRunning = false;
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Runnable poll = new Runnable() {
            @Override
            public void run() {
                boolean running = task.id != 0 && AutoService.runningTaskId == task.id;
                if (running && !wasRunning) {
                    wasRunning = true;
                    refreshRun();
                } else if (!running && wasRunning) {
                    wasRunning = false;
                    rebuildSteps();
                    refreshRun();
                }
                h.postDelayed(this, 1500);
            }
        };
        private static final String[] DAY_NAMES = {"一", "二", "三", "四", "五", "六", "日"};

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            prepWindow(this);
            int id = getIntent().getIntExtra("id", 0);
            task = id == 0 ? null : TaskStore.get(this, id);
            if (task == null) {
                task = new Task();
                String n = getIntent().getStringExtra("name");
                String s = getIntent().getStringExtra("script");
                if (n != null) task.name = n;
                task.script = s != null ? s : Templates.HEAD;
            }
            steps = Step.parseScript(task.script);
            curDays = task.days;

            LinearLayout outer = new LinearLayout(this);
            outer.setOrientation(LinearLayout.VERTICAL);
            outer.setBackgroundColor(C_BG);

            // ---- 顶栏 ----
            LinearLayout bar = row(this);
            bar.setPadding(dp(this, 8), dp(this, 10), dp(this, 12), dp(this, 10));
            TextView back = tv(this, "‹ 返回", 16, C_PRIMARY, false);
            back.setPadding(dp(this, 8), dp(this, 6), dp(this, 8), dp(this, 6));
            back.setOnClickListener(v -> onBackPressed());
            bar.addView(back);
            titleTv = tv(this, task.id == 0 ? "新建任务" : "编辑任务", 17, C_TEXT, true);
            titleTv.setGravity(Gravity.CENTER);
            bar.addView(titleTv, new LinearLayout.LayoutParams(0, WRAP, 1f));
            bar.addView(btn(this, "保存", B_PRIMARY, v -> {
                if (save()) finish();
            }));
            outer.addView(bar);

            ScrollView sv = new ScrollView(this);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(this, 16), dp(this, 4), dp(this, 16), dp(this, 48));
            sv.addView(root);
            outer.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1f));

            // ---- 基本信息 ----
            LinearLayout basic = card(this);
            basic.addView(tv(this, "名称", 13, C_MUTED, true));
            nameEt = field(this, "给任务起个名字", InputType.TYPE_CLASS_TEXT);
            nameEt.setSingleLine(true);
            nameEt.setText(task.name);
            basic.addView(nameEt, lpTop(this, 6));

            basic.addView(tv(this, "几点执行", 13, C_MUTED, true), lpTop(this, 16));
            LinearLayout tr = row(this);
            timeTv = tv(this, task.timeText(), 40, C_PRIMARY, true);
            tr.addView(timeTv);
            tr.addView(tv(this, "  点击修改 ›", 13, C_MUTED, false));
            tr.setClickable(true);
            tr.setOnClickListener(v -> new TimePickerDialog(this, (tp, hh, mm) -> {
                task.hour = hh;
                task.minute = mm;
                timeTv.setText(task.timeText());
            }, task.hour, task.minute, true).show());
            basic.addView(tr);

            basic.addView(tv(this, "哪几天", 13, C_MUTED, true), lpTop(this, 14));
            LinearLayout chips = row(this);
            for (int i = 0; i < 7; i++) {
                final int bit = 1 << i;
                TextView ch = tv(this, DAY_NAMES[i], 15, C_TEXT, true);
                ch.setGravity(Gravity.CENTER);
                ch.setPadding(0, dp(this, 9), 0, dp(this, 9));
                ch.setOnClickListener(v -> {
                    curDays ^= bit;
                    updateChips();
                });
                dayChips[i] = ch;
                chips.addView(ch, lpWeight(this, 3));
            }
            basic.addView(chips, lpTop(this, 8));
            LinearLayout quick = row(this);
            quick.addView(btn(this, "每天", B_SMALL, v -> setDays(0x7F)));
            quick.addView(btn(this, "工作日", B_SMALL, v -> setDays(0x1F)), lpLeft(this, 6));
            quick.addView(btn(this, "周末", B_SMALL, v -> setDays(0x60)), lpLeft(this, 6));
            basic.addView(quick, lpTop(this, 8));
            updateChips();

            enabledSw = switchRow(basic, "到点自动执行", "关掉后任务保留，只是不定时运行", task.enabled);
            stopSw = switchRow(basic, "某一步失败就停下", "不开的话会跳过失败的步骤继续往下", task.stopOnFail);
            root.addView(basic, lpTop(this, 4));

            // ---- 步骤 ----
            LinearLayout sc = card(this);
            LinearLayout sh = row(this);
            sh.addView(tv(this, "操作步骤", 16, C_TEXT, true));
            stepsCount = pill(this, "", C_PRIMARY, C_PRIMARY_SOFT);
            sh.addView(stepsCount, lpLeft(this, 8));
            sc.addView(sh);
            sc.addView(tv(this, "从上往下依次执行。点步骤可修改，点「⋯」可单独测试。", 12, C_MUTED, false), lpTop(this, 4));
            stepsBox = new LinearLayout(this);
            stepsBox.setOrientation(LinearLayout.VERTICAL);
            sc.addView(stepsBox, lpTop(this, 6));
            sc.addView(btn(this, "＋ 添加步骤", B_SOFT, v -> StepPicker.showPicker(this, s -> {
                steps.add(s);
                rebuildSteps();
            })), lpTop(this, 12));
            LinearLayout tools = row(this);
            tools.addView(btn(this, "</> 文本模式", B_GHOST, v -> showRawScript()), lpWeight(this, 0));
            tools.addView(btn(this, "命令速查", B_GHOST, v -> Help.showText(this, "命令速查", Help.COMMANDS)), lpWeight(this, 4));
            sc.addView(tools, lpTop(this, 8));
            root.addView(sc, lpTop(this, 12));

            // ---- 测试 ----
            LinearLayout tc = card(this);
            tc.addView(tv(this, "测试运行", 16, C_TEXT, true));
            tc.addView(tv(this, "保存后跑一遍。屏幕顶部会显示进度，可以随时停止；失败的步骤会在上面标红并给出建议。", 12, C_MUTED, false), lpTop(this, 4));
            tc.addView(btn(this, "▶ 保存并立即运行", B_PRIMARY, v -> runFrom(0, -1, 3)), lpTop(this, 12));
            tc.addView(btn(this, "🔒 保存并 10 秒后运行（可先锁屏）", B_GHOST, v -> {
                if (!save() || !MainActivity.ensureService(this)) return;
                Scheduler.scheduleTest(this, task.id, 10);
                toast(this, "10 秒后开始。现在可以按电源键锁屏，测试亮屏和解锁");
            }), lpTop(this, 8));
            runBox = new LinearLayout(this);
            runBox.setOrientation(LinearLayout.VERTICAL);
            tc.addView(runBox, lpTop(this, 12));
            root.addView(tc, lpTop(this, 12));

            if (task.id != 0) {
                root.addView(btn(this, "删除这个任务", B_DANGER, v -> confirmDelete()), lpTop(this, 16));
            }

            setContentView(outer);
            rebuildSteps();
            refreshRun();
            original = task.id == 0 ? "" : state();
        }

        private Switch switchRow(LinearLayout parent, String title, String sub, boolean checked) {
            LinearLayout r = row(this);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(tv(this, title, 15, C_TEXT, true));
            col.addView(tv(this, sub, 12, C_MUTED, false));
            r.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
            Switch sw = new Switch(this);
            sw.setChecked(checked);
            r.addView(sw);
            parent.addView(r, lpTop(this, 16));
            return sw;
        }

        private void setDays(int d) {
            curDays = d;
            updateChips();
        }

        private void updateChips() {
            for (int i = 0; i < 7; i++) {
                boolean on = (curDays & (1 << i)) != 0;
                dayChips[i].setBackground(ripple(round(this, on ? C_PRIMARY : 0xFFF1F3F7, 10)));
                dayChips[i].setTextColor(on ? Color.WHITE : C_MUTED);
            }
        }

        @Override
        protected void onResume() {
            super.onResume();
            rebuildSteps();
            refreshRun();
            h.postDelayed(poll, 1500);
        }

        @Override
        protected void onPause() {
            super.onPause();
            h.removeCallbacks(poll);
        }

        @Override
        protected void onNewIntent(Intent intent) {
            super.onNewIntent(intent); // 从屏幕取点回来：保持当前编辑状态
        }

        // ---------------- 步骤列表 ----------------
        private void rebuildSteps() {
            if (stepsBox == null) return;
            stepsBox.removeAllViews();
            stepsCount.setText(steps.size() + " 步");
            if (steps.isEmpty()) {
                TextView e = tv(this, "还没有步骤。点下面「＋ 添加步骤」开始。", 14, C_MUTED, false);
                e.setPadding(0, dp(this, 12), 0, dp(this, 4));
                stepsBox.addView(e);
                return;
            }
            // 上次运行结果：只在这一步内容没改过时显示
            JSONObject[] res = new JSONObject[steps.size()];
            JSONObject last = task.id == 0 ? null : TaskStore.getLastRun(this, task.id);
            if (last != null) {
                JSONArray arr = last.optJSONArray("results");
                for (int k = 0; arr != null && k < arr.length(); k++) {
                    JSONObject r = arr.optJSONObject(k);
                    if (r == null) continue;
                    int i = r.optInt("i", -1);
                    if (i >= 0 && i < steps.size() && steps.get(i).toLine().equals(r.optString("line"))) res[i] = r;
                }
            }
            for (int i = 0; i < steps.size(); i++) stepsBox.addView(stepCard(i, steps.get(i), res[i]), lpTop(this, 8));
        }

        private View stepCard(final int i, final Step step, JSONObject r) {
            boolean failed = r != null && !r.optBoolean("ok");
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setBackground(ripple(outline(this, failed ? 0xFFFFFBFB : 0xFFFAFBFC, failed ? 0xFFF5B5B5 : C_LINE, 12)));
            c.setPadding(dp(this, 12), dp(this, 10), dp(this, 8), dp(this, 10));
            c.setClickable(true);
            c.setOnClickListener(v -> editStep(i));

            LinearLayout top = row(this);
            TextView num = tv(this, String.valueOf(i + 1), 12, Color.WHITE, true);
            num.setGravity(Gravity.CENTER);
            num.setMinWidth(dp(this, 24));
            num.setBackground(round(this, failed ? C_RED : C_PRIMARY, 12));
            num.setPadding(dp(this, 6), dp(this, 3), dp(this, 6), dp(this, 3));
            top.addView(num);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(tv(this, step.icon() + " " + step.describe(this), 15, C_TEXT, true));
            TextView raw = tv(this, step.toLine(), 11, 0xFF9CA3AF, false);
            raw.setTypeface(Typeface.MONOSPACE);
            raw.setSingleLine(true);
            raw.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(raw);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
            p.leftMargin = dp(this, 10);
            top.addView(col, p);
            top.addView(btn(this, "↑", B_SMALL, v -> move(i, -1)), lpLeft(this, 4));
            top.addView(btn(this, "↓", B_SMALL, v -> move(i, 1)), lpLeft(this, 4));
            top.addView(btn(this, "⋯", B_SMALL, v -> stepMenu(i)), lpLeft(this, 4));
            c.addView(top);

            if (r != null) {
                if (!failed) {
                    String sec = String.format(Locale.US, "%.1f", r.optLong("ms") / 1000f);
                    TextView okTv = tv(this, "✅ 上次成功 · 用时 " + sec + " 秒", 12, C_GREEN, false);
                    okTv.setPadding(dp(this, 34), dp(this, 6), 0, 0);
                    c.addView(okTv);
                } else {
                    TextView err = tv(this, "❌ " + r.optString("msg") + "\n💡 " + r.optString("hint"), 12, C_RED, false);
                    err.setLineSpacing(0, 1.2f);
                    err.setBackground(round(this, C_RED_SOFT, 8));
                    err.setPadding(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
                    LinearLayout.LayoutParams ep = lpTop(this, 8);
                    ep.leftMargin = dp(this, 34);
                    ep.rightMargin = dp(this, 4);
                    c.addView(err, ep);
                }
            }
            return c;
        }

        private void move(int i, int dir) {
            int j = i + dir;
            if (j < 0 || j >= steps.size()) return;
            Collections.swap(steps, i, j);
            rebuildSteps();
        }

        private void editStep(final int i) {
            Step s = steps.get(i);
            StepPicker.showParamForm(this, s.custom ? "自定义" : s.cmd, s.args, ns -> {
                steps.set(i, ns);
                rebuildSteps();
            });
        }

        private void stepMenu(final int i) {
            String[] items = {"✎ 修改", "▶ 从这一步开始测试", "▶ 只测这一步", "⧉ 复制这一步", "＋ 在下面插入一步", "🗑 删除"};
            new AlertDialog.Builder(this).setTitle("第 " + (i + 1) + " 步").setItems(items, (d, w) -> {
                switch (w) {
                    case 0:
                        editStep(i);
                        break;
                    case 1:
                        runFrom(i, -1, 5);
                        break;
                    case 2:
                        runFrom(i, i, 5);
                        break;
                    case 3:
                        steps.add(i + 1, steps.get(i).copy());
                        rebuildSteps();
                        break;
                    case 4:
                        StepPicker.showPicker(this, s -> {
                            steps.add(i + 1, s);
                            rebuildSteps();
                        });
                        break;
                    default:
                        steps.remove(i);
                        rebuildSteps();
                }
            }).show();
        }

        /** 保存后运行第 from~to 步；delay 秒倒计时，期间切到目标页面 */
        private void runFrom(int from, int to, int delay) {
            if (!save()) return;
            if (!MainActivity.ensureService(this)) return;
            if (AutoService.instance.isBusy()) {
                toast(this, "已有任务在运行，请等它结束或点顶部的「停止」");
                return;
            }
            Scheduler.runNow(this, task.id, from, to, delay);
            toast(this, from == 0 && to < 0 ? delay + " 秒后开始运行" : delay + " 秒后开始，请切到要操作的页面");
            moveTaskToBack(true);
        }

        // ---------------- 运行结果 ----------------
        private void refreshRun() {
            if (runBox == null) return;
            runBox.removeAllViews();
            if (task.id == 0) {
                runBox.addView(tv(this, "保存后就可以测试。", 13, C_MUTED, false));
                return;
            }
            if (AutoService.runningTaskId == task.id) {
                runBox.addView(pill(this, "▶ 正在运行…", C_PRIMARY, C_PRIMARY_SOFT));
                return;
            }
            JSONObject last = TaskStore.getLastRun(this, task.id);
            if (last == null) {
                runBox.addView(tv(this, "还没运行过。", 13, C_MUTED, false));
            } else {
                int ok = last.optInt("ok"), fail = last.optInt("fail");
                boolean stopped = last.optBoolean("stopped");
                String s = "上次 " + fmtWhen(last.optLong("time")) + (last.optBoolean("partial") ? "（部分测试）" : "")
                        + "：成功 " + ok + " 步" + (fail > 0 ? "，失败 " + fail + " 步" : "") + (stopped ? "，中途停止" : "");
                int fg = fail > 0 ? C_RED : stopped ? C_ORANGE : C_GREEN;
                int bg = fail > 0 ? C_RED_SOFT : stopped ? C_ORANGE_SOFT : C_GREEN_SOFT;
                TextView t = tv(this, (fail > 0 ? "⚠ " : stopped ? "⏹ " : "✅ ") + s, 13, fg, true);
                t.setBackground(round(this, bg, 10));
                t.setPadding(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
                runBox.addView(t);
            }
            LinearLayout r = row(this);
            r.addView(btn(this, "详细日志", B_SMALL, v -> Help.showText(this, "上次运行日志", TaskStore.getLog(this, task.id))));
            r.addView(btn(this, "运行历史", B_SMALL, v -> {
                List<String> hs = TaskStore.getHistory(this, task.id);
                StringBuilder sb = new StringBuilder();
                for (String x : hs) sb.append(x).append("\n\n");
                Help.showText(this, "最近 20 次运行", hs.isEmpty() ? "还没有记录" : sb.toString());
            }), lpLeft(this, 6));
            r.addView(btn(this, "清空记录", B_SMALL, v -> {
                TaskStore.clearHistory(this, task.id);
                rebuildSteps();
                refreshRun();
            }), lpLeft(this, 6));
            runBox.addView(r, lpTop(this, 8));
        }

        // ---------------- 文本模式 ----------------
        private void showRawScript() {
            final EditText et = field(this, "每行一条命令", InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            et.setText(Step.toScript(steps));
            et.setTypeface(Typeface.MONOSPACE);
            et.setTextSize(14);
            et.setGravity(Gravity.TOP | Gravity.START);
            et.setMinLines(10);
            et.setHorizontallyScrolling(false);
            FrameLayout box = new FrameLayout(this);
            box.setPadding(dp(this, 20), dp(this, 8), dp(this, 20), 0);
            box.addView(et);
            ScrollView sv = new ScrollView(this);
            sv.addView(box);
            new AlertDialog.Builder(this).setTitle("文本模式（每行一条命令）").setView(sv)
                    .setPositiveButton("应用", (d, w) -> {
                        steps = Step.parseScript(et.getText().toString());
                        rebuildSteps();
                        toast(this, "已更新步骤；不认识的行会保留为「自定义」");
                    })
                    .setNegativeButton("取消", null).show();
        }

        // ---------------- 保存 / 返回 ----------------
        private String state() {
            return nameEt.getText().toString().trim() + "|" + task.hour + ":" + task.minute + "|" + curDays
                    + "|" + enabledSw.isChecked() + "|" + stopSw.isChecked() + "|" + Step.toScript(steps);
        }

        private boolean save() {
            if (curDays == 0) {
                toast(this, "请至少选一天");
                return false;
            }
            if (steps.isEmpty()) {
                toast(this, "请至少添加一个步骤");
                return false;
            }
            String n = nameEt.getText().toString().trim();
            task.name = n.isEmpty() ? "未命名任务" : n;
            task.days = curDays;
            task.enabled = enabledSw.isChecked();
            task.stopOnFail = stopSw.isChecked();
            task.script = Step.toScript(steps);
            TaskStore.put(this, task);
            Scheduler.schedule(this, task);
            titleTv.setText("编辑任务");
            original = state();
            long w = Scheduler.nextTime(task);
            toast(this, task.enabled && w > 0 ? "已保存 · 下次 " + fmtWhen(w) : "已保存（未开启定时）");
            return true;
        }

        @Override
        public void onBackPressed() {
            if (state().equals(original)) {
                super.onBackPressed();
                return;
            }
            new AlertDialog.Builder(this).setMessage("有修改还没保存，要保存吗？")
                    .setPositiveButton("保存", (d, w) -> {
                        if (save()) finish();
                    })
                    .setNegativeButton("不保存", (d, w) -> finish())
                    .setNeutralButton("继续编辑", null).show();
        }

        private void confirmDelete() {
            new AlertDialog.Builder(this).setMessage("确定删除「" + task.name + "」？")
                    .setPositiveButton("删除", (d, w) -> {
                        Scheduler.cancel(this, task.id);
                        TaskStore.delete(this, task.id);
                        finish();
                    })
                    .setNegativeButton("取消", null).show();
        }
    }
}
