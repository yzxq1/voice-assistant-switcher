package com.antigravity.voiceswitcher;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.TileService;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Zero-Root-first Assistant Manager.
 * - Permission checks (RECORD_AUDIO, MIUIOP 10020/10021) are 100% Zero-Root via
 *   PackageManager and AppOpsManager.checkOpNoThrow.
 * - Switching AOSP VoiceInteractionService assistants (Gemini/ChatGPT/Perplexity/Meta AI)
 *   works 100% Zero-Root via WRITE_SECURE_SETTINGS.
 * - Reading Settings.System.long_press_power_key is 100% Zero-Root; writing that private
 *   MIUI key on Android 14+ (targetSdk >= 23) is blocked by SettingsProvider unless done
 *   via Xiaomi's WakeupSettingsActivity or an existing Root/shell grant.
 */
public class AssistantManager {
    private static final String PREFS_NAME = "voice_switcher_prefs";
    private static final String KEY_CYCLE_PKGS = "cycle_packages";
    private static final String KEY_DISABLED_PKGS = "disabled_packages";
    private static final String KEY_HIDDEN_PKGS = "hidden_packages";
    private static final String KEY_AUTO_LAUNCH = "auto_launch_on_switch";

    // Xiaomi MIUI / HyperOS custom AppOps codes (readable via checkOpNoThrow without Root)
    public static final int MIUI_OP_SHOW_WHEN_LOCKED = 10020;
    public static final int MIUI_OP_BACKGROUND_START_ACTIVITY = 10021;

    // Xiaomi HyperOS power button long-press values
    public static final String MIUI_POWER_LAUNCH_GOOGLE = "launch_google_search";
    public static final String MIUI_POWER_LAUNCH_XIAOAI = "launch_voice_assistant";

    public static final String PKG_GEMINI = "com.google.android.googlequicksearchbox";
    public static final String PKG_CHATGPT = "com.openai.chatgpt";
    public static final String PKG_XIAOAI = "com.miui.voiceassist";
    public static final String PKG_PERPLEXITY = "ai.perplexity.app.android";
    public static final String PKG_META = "com.facebook.aura";

    public static final String BRIDGE_PKG = "com.antigravity.voiceswitcher";
    public static final String BRIDGE_SVC = "com.antigravity.voiceswitcher.XiaoAiBridgeVoiceService";
    public static final String BRIDGE_COMPONENT = BRIDGE_PKG + "/" + BRIDGE_SVC;

    public static List<AssistantItem> loadInstalledAssistants(Context context) {
        PackageManager pm = context.getPackageManager();
        String selfPkg = context.getPackageName();
        Intent query = new Intent("android.service.voice.VoiceInteractionService");
        List<ResolveInfo> services = pm.queryIntentServices(query, PackageManager.MATCH_ALL);

        Map<String, AssistantItem> byPkg = new HashMap<>();
        if (services != null) {
            for (ResolveInfo ri : services) {
                ServiceInfo si = ri.serviceInfo;
                if (si == null || si.packageName == null || si.name == null) continue;
                if (selfPkg.equals(si.packageName)) continue;
                if (byPkg.containsKey(si.packageName)) continue;

                String pkg = si.packageName;
                // Route Super XiaoAi through our invisible VoiceInteractionService bridge
                // so it shares the exact same AOSP power-button channel as Gemini & ChatGPT.
                String svc = si.name;
                String overrideComponent = PKG_XIAOAI.equals(pkg) ? BRIDGE_COMPONENT : null;
                Drawable icon;
                String rawAppLabel;
                int uid = -1;
                boolean isSys = false;
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                    icon = pm.getApplicationIcon(ai);
                    CharSequence cs = pm.getApplicationLabel(ai);
                    rawAppLabel = cs != null ? cs.toString() : pkg;
                    uid = ai.uid;
                    isSys = ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0)
                            || ((ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0);
                } catch (Exception e) {
                    icon = si.loadIcon(pm);
                    rawAppLabel = pkg;
                }

                AssistantItem item = buildMetadata(pkg, svc, overrideComponent, rawAppLabel, icon, uid, isSys);
                byPkg.put(pkg, item);
            }
        }

        List<AssistantItem> list = new ArrayList<>(byPkg.values());
        Collections.sort(list, new Comparator<AssistantItem>() {
            @Override
            public int compare(AssistantItem a, AssistantItem b) {
                if (a.priority != b.priority) {
                    return Integer.compare(a.priority, b.priority);
                }
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        return list;
    }

    private static AssistantItem buildMetadata(
            String pkg, String svc, String overrideComponent, String fallbackLabel, Drawable icon, int uid, boolean isSys) {
        String effectiveSvc = svc;
        String effectivePkg = pkg;
        switch (pkg) {
            case PKG_GEMINI:
                return new AssistantItem(
                        pkg, svc,
                        "Google Gemini",
                        "Gemini",
                        "Google 系统特权语音 · Gemini Live 实时对话",
                        Color.parseColor("#3B82F6"),
                        Color.parseColor("#1D4ED8"),
                        1, icon, uid, isSys);
            case PKG_CHATGPT:
                return new AssistantItem(
                        pkg, svc,
                        "ChatGPT",
                        "ChatGPT",
                        "OpenAI 悬浮球实时语音 · Advanced Voice",
                        Color.parseColor("#10A37F"),
                        Color.parseColor("#047857"),
                        2, icon, uid, isSys);
            case PKG_XIAOAI:
                return new AssistantItem(
                        pkg, svc, overrideComponent,
                        "超级小爱",
                        "超级小爱",
                        "已接入统一电源键桥接 · 与 Gemini/ChatGPT 无缝互切",
                        Color.parseColor("#F97316"),
                        Color.parseColor("#C2410C"),
                        3, icon, uid, isSys);
            case PKG_PERPLEXITY:
                return new AssistantItem(
                        pkg, svc,
                        "Perplexity",
                        "Perplexity",
                        "Perplexity AI 实时联网语音问答",
                        Color.parseColor("#0891B2"),
                        Color.parseColor("#0E7490"),
                        4, icon, uid, isSys);
            case PKG_META:
                return new AssistantItem(
                        pkg, svc,
                        "Meta AI",
                        "Meta AI",
                        "Meta AI 实时语音助手",
                        Color.parseColor("#2563EB"),
                        Color.parseColor("#1E40AF"),
                        5, icon, uid, isSys);
            default:
                return new AssistantItem(
                        effectivePkg, effectiveSvc,
                        fallbackLabel,
                        fallbackLabel,
                        pkg,
                        Color.parseColor("#6366F1"),
                        Color.parseColor("#4338CA"),
                        50, icon, uid, isSys);
        }
    }

    /**
     * 100% Zero-Root accurate permission check using PackageManager & AppOpsManager.checkOpNoThrow.
     */
    public static PermissionHealth inspectPermissions(Context context, AssistantItem item) {
        PackageManager pm = context.getPackageManager();
        boolean micOk = pm.checkPermission(Manifest.permission.RECORD_AUDIO, item.packageName)
                == PackageManager.PERMISSION_GRANTED;

        boolean isXiaoAi = PKG_XIAOAI.equals(item.packageName);
        if (item.isSystemApp) {
            return new PermissionHealth(
                    true,
                    isXiaoAi,
                    micOk,
                    PermissionHealth.STATE_SYSTEM_EXEMPT,
                    PermissionHealth.STATE_SYSTEM_EXEMPT);
        }

        int bgState = checkMiuiOpNoRoot(context, MIUI_OP_BACKGROUND_START_ACTIVITY, item.uid, item.packageName);
        int lockState = checkMiuiOpNoRoot(context, MIUI_OP_SHOW_WHEN_LOCKED, item.uid, item.packageName);
        return new PermissionHealth(false, false, micOk, bgState, lockState);
    }

    private static int checkMiuiOpNoRoot(Context context, int opCode, int uid, String pkg) {
        if (uid <= 0) return PermissionHealth.STATE_UNKNOWN;
        try {
            AppOpsManager aom = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            if (aom == null) return PermissionHealth.STATE_UNKNOWN;
            Method m = AppOpsManager.class.getMethod("checkOpNoThrow", int.class, int.class, String.class);
            Object res = m.invoke(aom, opCode, uid, pkg);
            if (res instanceof Integer) {
                int mode = (Integer) res;
                return (mode == AppOpsManager.MODE_ALLOWED)
                        ? PermissionHealth.STATE_ALLOWED
                        : PermissionHealth.STATE_DENIED;
            }
        } catch (Throwable ignored) {
        }
        return PermissionHealth.STATE_UNKNOWN;
    }

    public static String getCurrentAssistantComponent(Context context) {
        ContentResolver cr = context.getContentResolver();
        String vis = Settings.Secure.getString(cr, "voice_interaction_service");
        if (vis != null && !vis.trim().isEmpty()) {
            return vis.trim();
        }
        String assist = Settings.Secure.getString(cr, "assistant");
        return assist != null ? assist.trim() : "";
    }

    public static String getMiuiPowerKeyValue(Context context) {
        try {
            String v = Settings.System.getString(context.getContentResolver(), "long_press_power_key");
            return v != null ? v.trim() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static int getGlobalPowerLongPress(Context context) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), "power_button_long_press", 5);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /**
     * Checks whether HyperOS's long_press_power_key setting is on the unified assistant channel.
     * With our XiaoAiBridgeVoiceService, ALL assistants (including Super XiaoAi) use the
     * exact same channel: power_button_long_press=5 & long_press_power_key=launch_google_search.
     */
    public static boolean isPowerKeySynced(Context context, AssistantItem current) {
        if (current == null) return true;
        String miuiPower = getMiuiPowerKeyValue(context);
        int globalPower = getGlobalPowerLongPress(context);
        return MIUI_POWER_LAUNCH_GOOGLE.equals(miuiPower) && globalPower == 5;
    }

    public static String getCurrentAssistantPackage(Context context) {
        String miuiPower = getMiuiPowerKeyValue(context);
        int globalPower = getGlobalPowerLongPress(context);
        if (MIUI_POWER_LAUNCH_XIAOAI.equals(miuiPower) && globalPower == 0) {
            return PKG_XIAOAI;
        }

        String comp = getCurrentAssistantComponent(context);
        String pkg = comp.contains("/") ? comp.substring(0, comp.indexOf('/')) : comp;
        if (BRIDGE_PKG.equals(pkg)) {
            return PKG_XIAOAI;
        }
        return pkg;
    }

    public static AssistantItem findCurrentAssistant(Context context, List<AssistantItem> list) {
        String curPkg = getCurrentAssistantPackage(context);
        for (AssistantItem item : list) {
            if (item.packageName.equals(curPkg)) {
                return item;
            }
        }
        return null;
    }

    public static boolean hasWriteSecureSettings(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasWriteSystemSettings(Context context) {
        return Settings.System.canWrite(context);
    }

    /**
     * Switches ANY assistant (including Super XiaoAi via our invisible bridge) over the
     * exact same unified AOSP power-button channel — 100% Zero-Root, instant hot switch.
     */
    public static SwitchResult switchToAssistant(Context context, AssistantItem target) {
        if (target == null) {
            return new SwitchResult(false, "未找到目标语音助手", false);
        }
        ContentResolver cr = context.getContentResolver();
        try {
            Settings.Secure.putString(cr, "voice_interaction_service", target.componentFlatten);
            Settings.Secure.putString(cr, "assistant", target.componentFlatten);
            Settings.Global.putInt(cr, "power_button_long_press", 5);
        } catch (SecurityException se) {
            return new SwitchResult(false, "缺少 WRITE_SECURE_SETTINGS 权限", false);
        } catch (Throwable t) {
            return new SwitchResult(false, "切换失败: " + t.getMessage(), false);
        }

        boolean powerKeyOk = MIUI_POWER_LAUNCH_GOOGLE.equals(getMiuiPowerKeyValue(context));
        if (!powerKeyOk) {
            try {
                if (Settings.System.canWrite(context)) {
                    Settings.System.putString(cr, "long_press_power_key", MIUI_POWER_LAUNCH_GOOGLE);
                }
            } catch (Throwable ignored) {
            }
            powerKeyOk = MIUI_POWER_LAUNCH_GOOGLE.equals(getMiuiPowerKeyValue(context));
        }

        requestTileRefresh(context);

        if (!powerKeyOk) {
            return new SwitchResult(
                    true,
                    "已切到 " + target.title + "（请先关闭一次小爱「电源键唤醒」以切回统一通道）",
                    true);
        }
        return new SwitchResult(true, "长按电源键已切换为：" + target.title, false);
    }

    /**
     * Launches Super XiaoAi voice capsule directly via its exported VoiceService (Zero Root).
     */
    public static boolean launchXiaoAiVoiceDirectly(Context context) {
        try {
            Intent intent = new Intent(Intent.ACTION_ASSIST);
            intent.setClassName(PKG_XIAOAI, "com.xiaomi.voiceassistant.VoiceService");
            intent.putExtra("voice_assist_start_from_key", "home_search");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void openXiaoAiPowerKeySettings(Context context) {
        try {
            Intent intent = new Intent();
            intent.setClassName(PKG_XIAOAI, "com.xiaomi.voiceassistant.settings.WakeupSettingsActivity");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent intent = new Intent();
            intent.setClassName(PKG_XIAOAI, "com.xiaomi.voiceassistant.settings.MiuiVoiceSettingActivity");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    public static boolean resetCurrentSession(Context context) {
        ContentResolver cr = context.getContentResolver();
        String curComp = getCurrentAssistantComponent(context);
        if (curComp.isEmpty()) return false;
        try {
            Settings.Secure.putString(cr, "voice_interaction_service", "");
            try {
                Thread.sleep(220);
            } catch (InterruptedException ignored) {
            }
            Settings.Secure.putString(cr, "voice_interaction_service", curComp);
            Settings.Secure.putString(cr, "assistant", curComp);
            Settings.Global.putInt(cr, "power_button_long_press", 5);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void openMiuiPermissionEditor(Context context, String packageName) {
        try {
            Intent miuiIntent = new Intent("miui.intent.action.APP_PERM_EDITOR");
            miuiIntent.putExtra("extra_pkgname", packageName);
            miuiIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(miuiIntent);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent detail = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            detail.setData(Uri.fromParts("package", packageName, null));
            detail.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(detail);
        } catch (Throwable ignored) {
        }
    }

    public static AssistantItem cycleNextAssistant(Context context) {
        List<AssistantItem> all = loadInstalledAssistants(context);
        if (all.isEmpty()) return null;

        Set<String> hidden = getHiddenPackages(context);
        Set<String> disabled = getDisabledPackages(context);
        List<AssistantItem> enabled = new ArrayList<>();
        for (AssistantItem item : all) {
            if (!hidden.contains(item.packageName) && !disabled.contains(item.packageName)) {
                enabled.add(item);
            }
        }
        if (enabled.isEmpty()) {
            for (AssistantItem item : all) {
                if (!hidden.contains(item.packageName)) {
                    enabled.add(item);
                }
            }
        }
        if (enabled.isEmpty()) {
            enabled = all;
        }

        String curPkg = getCurrentAssistantPackage(context);
        int idx = -1;
        for (int i = 0; i < enabled.size(); i++) {
            if (enabled.get(i).packageName.equals(curPkg)) {
                idx = i;
                break;
            }
        }
        AssistantItem next = enabled.get((idx + 1) % enabled.size());
        SwitchResult res = switchToAssistant(context, next);
        return res.success ? next : null;
    }

    public static Set<String> getDisabledPackages(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> saved = sp.getStringSet(KEY_DISABLED_PKGS, null);
        return saved != null ? new HashSet<>(saved) : new HashSet<String>();
    }

    public static boolean isPackageDisabled(Context context, String pkg) {
        return getDisabledPackages(context).contains(pkg);
    }

    public static void setPackageDisabled(Context context, String pkg, boolean disabled) {
        Set<String> cur = getDisabledPackages(context);
        if (disabled) {
            cur.add(pkg);
        } else {
            cur.remove(pkg);
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_DISABLED_PKGS, cur)
                .apply();
    }

    public static Set<String> getHiddenPackages(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> saved = sp.getStringSet(KEY_HIDDEN_PKGS, null);
        return saved != null ? new HashSet<>(saved) : new HashSet<String>();
    }

    public static boolean isPackageHidden(Context context, String pkg) {
        return getHiddenPackages(context).contains(pkg);
    }

    public static void setPackageHidden(Context context, String pkg, boolean hidden) {
        Set<String> cur = getHiddenPackages(context);
        if (hidden) {
            cur.add(pkg);
        } else {
            cur.remove(pkg);
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_HIDDEN_PKGS, cur)
                .apply();
        if (hidden) {
            // Also remove from QS tile cycle set so it won't be cycled into
            SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            Set<String> savedCycle = sp.getStringSet(KEY_CYCLE_PKGS, null);
            if (savedCycle != null && savedCycle.contains(pkg)) {
                Set<String> nextCycle = new HashSet<>(savedCycle);
                nextCycle.remove(pkg);
                sp.edit().putStringSet(KEY_CYCLE_PKGS, nextCycle).apply();
            }
        }
    }

    public static Set<String> getCyclePackages(Context context, List<AssistantItem> installed) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> saved = sp.getStringSet(KEY_CYCLE_PKGS, null);
        if (saved != null && !saved.isEmpty()) {
            return new HashSet<>(saved);
        }
        Set<String> defaults = new HashSet<>();
        for (AssistantItem item : installed) {
            if (PKG_GEMINI.equals(item.packageName) || PKG_CHATGPT.equals(item.packageName)) {
                defaults.add(item.packageName);
            }
        }
        if (defaults.size() < 2) {
            for (int i = 0; i < Math.min(2, installed.size()); i++) {
                defaults.add(installed.get(i).packageName);
            }
        }
        return defaults;
    }

    public static void toggleCyclePackage(Context context, String pkg, List<AssistantItem> installed) {
        Set<String> cur = getCyclePackages(context, installed);
        if (cur.contains(pkg)) {
            if (cur.size() > 1) {
                cur.remove(pkg);
            }
        } else {
            cur.add(pkg);
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_CYCLE_PKGS, cur)
                .apply();
    }

    public static boolean isAutoLaunchEnabled(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_AUTO_LAUNCH, false);
    }

    public static void setAutoLaunchEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTO_LAUNCH, enabled)
                .apply();
    }

    public static void requestTileRefresh(Context context) {
        try {
            TileService.requestListeningState(
                    context,
                    new ComponentName(context, AssistantTileService.class));
        } catch (Throwable ignored) {
        }
    }

    public static class SwitchResult {
        public final boolean success;
        public final String message;
        public final boolean needsPowerKeyToggle;

        public SwitchResult(boolean success, String message, boolean needsPowerKeyToggle) {
            this.success = success;
            this.message = message;
            this.needsPowerKeyToggle = needsPowerKeyToggle;
        }
    }
}
