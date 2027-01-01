package com.antigravity.voiceswitcher;

import android.graphics.drawable.Drawable;

public class AssistantItem {
    public final String packageName;
    public final String serviceName;
    public final String componentFlatten;
    public final String title;
    public final String shortName;
    public final String subtitle;
    public final int accentColor;
    public final int accentDarkColor;
    public final int priority;
    public final Drawable icon;
    public final int uid;
    public final boolean isSystemApp;

    public AssistantItem(
            String packageName,
            String serviceName,
            String title,
            String shortName,
            String subtitle,
            int accentColor,
            int accentDarkColor,
            int priority,
            Drawable icon,
            int uid,
            boolean isSystemApp) {
        this(packageName, serviceName, null, title, shortName, subtitle,
                accentColor, accentDarkColor, priority, icon, uid, isSystemApp);
    }

    public AssistantItem(
            String packageName,
            String serviceName,
            String overrideComponentFlatten,
            String title,
            String shortName,
            String subtitle,
            int accentColor,
            int accentDarkColor,
            int priority,
            Drawable icon,
            int uid,
            boolean isSystemApp) {
        this.packageName = packageName;
        this.serviceName = serviceName;
        this.componentFlatten = (overrideComponentFlatten != null && !overrideComponentFlatten.isEmpty())
                ? overrideComponentFlatten
                : (packageName + "/" + serviceName);
        this.title = title;
        this.shortName = shortName;
        this.subtitle = subtitle;
        this.accentColor = accentColor;
        this.accentDarkColor = accentDarkColor;
        this.priority = priority;
        this.icon = icon;
        this.uid = uid;
        this.isSystemApp = isSystemApp;
    }
}
