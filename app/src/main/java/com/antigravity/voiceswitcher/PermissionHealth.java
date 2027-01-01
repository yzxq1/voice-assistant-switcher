package com.antigravity.voiceswitcher;

import java.util.ArrayList;
import java.util.List;

public class PermissionHealth {
    public static final int STATE_UNKNOWN = -1;
    public static final int STATE_DENIED = 0;
    public static final int STATE_ALLOWED = 1;
    public static final int STATE_SYSTEM_EXEMPT = 2;

    public static class PermEntry {
        public final String name;
        public final String reason;
        public final int state;
        public final boolean optional;

        public PermEntry(String name, String reason, int state, boolean optional) {
            this.name = name;
            this.reason = reason;
            this.state = state;
            this.optional = optional;
        }

        public boolean isOk() {
            return state == STATE_ALLOWED || state == STATE_SYSTEM_EXEMPT;
        }
    }

    public final boolean isSystemApp;
    public final boolean isBridgeApp;
    public final boolean micGranted;
    public final int bgPopupState;
    public final int lockShowState;
    public final List<PermEntry> entries;
    public final int requiredTotal;
    public final int requiredGranted;

    public PermissionHealth(
            boolean isSystemApp,
            boolean isBridgeApp,
            boolean micGranted,
            int bgPopupState,
            int lockShowState) {
        this.isSystemApp = isSystemApp;
        this.isBridgeApp = isBridgeApp;
        this.micGranted = micGranted;
        this.bgPopupState = bgPopupState;
        this.lockShowState = lockShowState;

        List<PermEntry> list = new ArrayList<>();
        list.add(new PermEntry(
                "麦克风录音 (RECORD_AUDIO)",
                "用于实时拾取你的语音指令并开展对话",
                micGranted ? STATE_ALLOWED : STATE_DENIED,
                false));

        if (isSystemApp) {
            list.add(new PermEntry(
                    "后台弹出界面",
                    isBridgeApp
                            ? "通过内置透明桥接服务在电源键通道直接唤起小爱"
                            : "系统特权应用默认放行，无需手动开启",
                    STATE_SYSTEM_EXEMPT,
                    false));
        } else {
            list.add(new PermEntry(
                    "后台弹出界面 (MIUIOP 10021)",
                    "澎湃 OS 默认拦截普通应用从后台弹出语音球，必须开启",
                    bgPopupState,
                    false));
            list.add(new PermEntry(
                    "锁屏显示 (MIUIOP 10020)",
                    "允许在锁屏或息屏状态下直接显示语音对话界面",
                    lockShowState,
                    false));
        }

        this.entries = list;
        int total = 0;
        int granted = 0;
        for (PermEntry e : list) {
            if (!e.optional) {
                total++;
                if (e.isOk()) granted++;
            }
        }
        this.requiredTotal = total;
        this.requiredGranted = granted;
    }

    public boolean hasMissingIssue() {
        return requiredGranted < requiredTotal;
    }

    public String getShortSummary() {
        if (!hasMissingIssue()) {
            return "权限 " + requiredGranted + "/" + requiredTotal + " 已就绪";
        }
        List<String> missing = new ArrayList<>();
        if (!micGranted) missing.add("麦克风");
        if (!isSystemApp && bgPopupState == STATE_DENIED) missing.add("后台弹窗");
        if (!isSystemApp && lockShowState == STATE_DENIED) missing.add("锁屏显示");
        String suffix = missing.isEmpty() ? "" : (" · 缺" + join(missing, "/"));
        return "权限 " + requiredGranted + "/" + requiredTotal + suffix;
    }

    private static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(items.get(i));
        }
        return sb.toString();
    }
}
