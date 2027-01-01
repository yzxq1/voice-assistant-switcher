package com.antigravity.voiceswitcher;

import android.app.ActionBar;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    // Unified Google Blue design accent
    private static final int GOOGLE_BLUE = Color.parseColor("#3B82F6");
    private static final int GOOGLE_BLUE_DARK = Color.parseColor("#1D4ED8");

    private LinearLayout rootContent;
    private boolean isDark;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ContentObserver settingsObserver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActionBar ab = getActionBar();
        if (ab != null) {
            ab.hide();
        }
        applySystemBars();

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setBackgroundColor(bgColor());

        rootContent = new LinearLayout(this);
        rootContent.setOrientation(LinearLayout.VERTICAL);
        rootContent.setPadding(dp(16), dp(18), dp(16), dp(28));
        scrollView.addView(rootContent, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(scrollView);

        settingsObserver = new ContentObserver(mainHandler) {
            @Override
            public void onChange(boolean selfChange) {
                renderUi();
                AssistantManager.requestTileRefresh(MainActivity.this);
            }
        };
        getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("voice_interaction_service"),
                false,
                settingsObserver);
        getContentResolver().registerContentObserver(
                Settings.Global.getUriFor("power_button_long_press"),
                false,
                settingsObserver);
        getContentResolver().registerContentObserver(
                Settings.System.getUriFor("long_press_power_key"),
                false,
                settingsObserver);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applySystemBars();
        renderUi();
        AssistantManager.requestTileRefresh(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (settingsObserver != null) {
            getContentResolver().unregisterContentObserver(settingsObserver);
        }
    }

    private void applySystemBars() {
        int uiMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDark = (uiMode == Configuration.UI_MODE_NIGHT_YES);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(bgColor());
        w.setNavigationBarColor(bgColor());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (!isDark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void renderUi() {
        rootContent.removeAllViews();
        ((View) rootContent.getParent()).setBackgroundColor(bgColor());

        final List<AssistantItem> allAssistants = AssistantManager.loadInstalledAssistants(this);
        final Set<String> hiddenSet = AssistantManager.getHiddenPackages(this);
        final Set<String> disabledSet = AssistantManager.getDisabledPackages(this);
        final AssistantItem current = AssistantManager.findCurrentAssistant(this, allAssistants);

        List<AssistantItem> visibleAssistants = new ArrayList<>();
        int hiddenCount = 0;
        int enabledCount = 0;
        int disabledCount = 0;
        for (AssistantItem item : allAssistants) {
            boolean isActive = (current != null && current.packageName.equals(item.packageName));
            if (hiddenSet.contains(item.packageName) && !isActive) {
                hiddenCount++;
            } else {
                visibleAssistants.add(item);
                if (!isActive && disabledSet.contains(item.packageName)) {
                    disabledCount++;
                } else {
                    enabledCount++;
                }
            }
        }

        // 1. Minimal Header + Manage Pill
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(dp(4), dp(4), dp(2), dp(14));

        TextView titleTv = new TextView(this);
        titleTv.setText("AI 语音切换");
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleTv.setTextColor(textPrimary());
        headerRow.addView(titleTv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView manageBtn = new TextView(this);
        manageBtn.setText(hiddenCount > 0 ? ("⚙ 管理 · 隐藏" + hiddenCount) : "⚙ 管理");
        manageBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        manageBtn.setTypeface(Typeface.DEFAULT_BOLD);
        manageBtn.setTextColor(textPrimary());
        manageBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
        GradientDrawable mBg = new GradientDrawable();
        mBg.setColor(cardColor());
        mBg.setCornerRadius(dp(99));
        mBg.setStroke(dp(1), borderColor());
        manageBtn.setBackground(mBg);
        manageBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                showManageDialog(allAssistants, current);
            }
        });
        headerRow.addView(manageBtn);
        rootContent.addView(headerRow);

        // 2. Hero Active Card (Vivid brand gradient)
        rootContent.addView(buildCompactHeroCard(current));

        // 3. Compact 1-line Self Permission Summary Pill (click for full breakdown)
        rootContent.addView(buildSelfPermissionStrip(visibleAssistants, current));

        // 4. List Header with crystal clear interaction hints
        LinearLayout listHeader = new LinearLayout(this);
        listHeader.setOrientation(LinearLayout.HORIZONTAL);
        listHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lhLp.topMargin = dp(18);
        lhLp.bottomMargin = dp(10);

        String countText = "语音助手  开启 " + enabledCount
                + (disabledCount > 0 ? (" · 关闭 " + disabledCount) : "");
        TextView lhTitle = new TextView(this);
        lhTitle.setText(countText);
        lhTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.2f);
        lhTitle.setTypeface(Typeface.DEFAULT_BOLD);
        lhTitle.setTextColor(textSecondary());
        LinearLayout.LayoutParams lhtLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lhtLp.leftMargin = dp(4);
        listHeader.addView(lhTitle, lhtLp);

        TextView lhHint = new TextView(this);
        lhHint.setText("开关停用留灰 · 长按隐藏");
        lhHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.4f);
        lhHint.setTextColor(textMuted());
        listHeader.addView(lhHint);
        rootContent.addView(listHeader, lhLp);

        // 5. Individual High-Contrast Assistant Cards
        for (AssistantItem item : visibleAssistants) {
            boolean isActive = (current != null && current.packageName.equals(item.packageName));
            boolean isDisabled = (!isActive && disabledSet.contains(item.packageName));
            PermissionHealth health = AssistantManager.inspectPermissions(this, item);
            rootContent.addView(buildAssistantRowCard(item, isActive, isDisabled, health, allAssistants));
        }

        // 6. Subtle Hidden Restore Footer
        if (hiddenCount > 0) {
            TextView hiddenLink = new TextView(this);
            hiddenLink.setText("已长按隐藏 " + hiddenCount + " 个 AI · 点此管理恢复");
            hiddenLink.setGravity(Gravity.CENTER);
            hiddenLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            hiddenLink.setTextColor(textSecondary());
            hiddenLink.setPadding(dp(12), dp(10), dp(12), dp(6));
            hiddenLink.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showManageDialog(allAssistants, current);
                }
            });
            rootContent.addView(hiddenLink);
        }
    }

    private View buildCompactHeroCard(final AssistantItem current) {
        int c1 = GOOGLE_BLUE;
        int c2 = GOOGLE_BLUE_DARK;

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(16), dp(16), dp(16), dp(16));

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        bg.setCornerRadius(dp(22));
        hero.setBackground(bg);
        hero.setElevation(dp(4));

        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);

        if (current != null && current.icon != null) {
            ImageView iconIv = new ImageView(this);
            iconIv.setImageDrawable(current.icon);
            GradientDrawable iconFrame = new GradientDrawable();
            iconFrame.setColor(Color.WHITE);
            iconFrame.setCornerRadius(dp(14));
            iconIv.setBackground(iconFrame);
            iconIv.setPadding(dp(4), dp(4), dp(4), dp(4));
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            ivLp.rightMargin = dp(12);
            mainRow.addView(iconIv, ivLp);
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(this);
        label.setText("⚡ 当前长按电源键绑定");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(Color.argb(230, 255, 255, 255));
        col.addView(label);

        TextView name = new TextView(this);
        name.setText(current != null ? current.title : "未绑定");
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Color.WHITE);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(name);

        mainRow.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView launchBtn = new TextView(this);
        launchBtn.setText("唤起对话");
        launchBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        launchBtn.setTypeface(Typeface.DEFAULT_BOLD);
        launchBtn.setTextColor(c2);
        launchBtn.setPadding(dp(14), dp(9), dp(14), dp(9));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.WHITE);
        btnBg.setCornerRadius(dp(12));
        launchBtn.setBackground(btnBg);
        launchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                triggerVoiceSession();
            }
        });
        mainRow.addView(launchBtn);
        hero.addView(mainRow);

        if (current != null && !AssistantManager.isPowerKeySynced(this, current)) {
            LinearLayout warnRow = new LinearLayout(this);
            warnRow.setOrientation(LinearLayout.HORIZONTAL);
            warnRow.setGravity(Gravity.CENTER_VERTICAL);
            warnRow.setPadding(dp(10), dp(7), dp(8), dp(7));
            GradientDrawable warnBg = new GradientDrawable();
            warnBg.setColor(Color.argb(65, 255, 255, 255));
            warnBg.setCornerRadius(dp(10));
            warnRow.setBackground(warnBg);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wLp.topMargin = dp(12);

            TextView wTv = new TextView(this);
            wTv.setText("⚠ 物理电源键未对齐统一通道");
            wTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            wTv.setTypeface(Typeface.DEFAULT_BOLD);
            wTv.setTextColor(Color.WHITE);
            warnRow.addView(wTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView goBtn = new TextView(this);
            goBtn.setText("去设置 ›");
            goBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            goBtn.setTypeface(Typeface.DEFAULT_BOLD);
            goBtn.setTextColor(c2);
            goBtn.setPadding(dp(9), dp(3), dp(9), dp(3));
            GradientDrawable goBg = new GradientDrawable();
            goBg.setColor(Color.WHITE);
            goBg.setCornerRadius(dp(7));
            goBtn.setBackground(goBg);
            goBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    AssistantManager.openXiaoAiPowerKeySettings(MainActivity.this);
                }
            });
            warnRow.addView(goBtn);
            hero.addView(warnRow, wLp);
        }

        return hero;
    }

    private View buildSelfPermissionStrip(
            final List<AssistantItem> visibleList,
            final AssistantItem current) {
        boolean secureOk = AssistantManager.hasWriteSecureSettings(this);
        boolean sysOk = AssistantManager.hasWriteSystemSettings(this);
        int selfGranted = (secureOk ? 1 : 0) + (sysOk ? 1 : 0);

        int missingAssistants = 0;
        for (AssistantItem item : visibleList) {
            if (AssistantManager.inspectPermissions(this, item).hasMissingIssue()) {
                missingAssistants++;
            }
        }

        boolean hasWarn = (selfGranted < 2) || (missingAssistants > 0);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(dp(13), dp(9), dp(12), dp(9));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        if (hasWarn) {
            bg.setColor(isDark ? Color.argb(48, 245, 158, 11) : Color.parseColor("#FFF7ED"));
            bg.setStroke(dp(1), Color.parseColor("#F59E0B"));
        } else {
            bg.setColor(isDark ? Color.argb(38, 59, 130, 246) : Color.parseColor("#EFF6FF"));
            bg.setStroke(dp(1), isDark ? Color.argb(95, 59, 130, 246) : Color.parseColor("#BFDBFE"));
        }
        strip.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        strip.setLayoutParams(lp);

        TextView msg = new TextView(this);
        String text = "本软件权限 " + selfGranted + "/2"
                + (missingAssistants > 0 ? ("  ·  " + missingAssistants + " 个助手待补权限") : "  ·  全部助手权限完备");
        msg.setText(text);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        msg.setTypeface(Typeface.DEFAULT_BOLD);
        msg.setTextColor(hasWarn
                ? (isDark ? Color.parseColor("#FDBA74") : Color.parseColor("#C2410C"))
                : (isDark ? Color.parseColor("#93C5FD") : GOOGLE_BLUE_DARK));
        strip.addView(msg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView link = new TextView(this);
        link.setText("权限清单 ›");
        link.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.6f);
        link.setTypeface(Typeface.DEFAULT_BOLD);
        link.setTextColor(hasWarn
                ? (isDark ? Color.parseColor("#FDBA74") : Color.parseColor("#C2410C"))
                : (isDark ? Color.parseColor("#93C5FD") : GOOGLE_BLUE_DARK));
        strip.addView(link);

        strip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                showSelfAndOverviewPermissionDialog(visibleList);
            }
        });

        return strip;
    }

    /**
     * Three unmistakable visual tiers:
     * 1. Active (currently bound to power button): vibrant tinted card + 2dp bright accent border
     *    + 4dp left indicator bar + solid active badge + glowing bright pill toggle.
     * 2. Enabled (active in rotation, not current): crisp card + full-color icon + bright green pill toggle.
     * 3. Disabled (toggled OFF, stays visible in place): soft pale grey card + desaturated dimmed icon
     *    + muted grey text + very light grey pill toggle.
     */
    private View buildAssistantRowCard(
            final AssistantItem item,
            final boolean isActive,
            final boolean isDisabled,
            final PermissionHealth health,
            final List<AssistantItem> allList) {

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        outer.setClipChildren(false);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dp(18));

        if (isActive) {
            int alpha = isDark ? 68 : 30;
            int tint = Color.argb(alpha,
                    Color.red(GOOGLE_BLUE),
                    Color.green(GOOGLE_BLUE),
                    Color.blue(GOOGLE_BLUE));
            cardBg.setColor(blendColors(cardColor(), tint));
            cardBg.setStroke(dp(2), GOOGLE_BLUE);
            outer.setElevation(dp(4));
        } else if (isDisabled) {
            cardBg.setColor(disabledCardColor());
            cardBg.setStroke(dp(1), disabledBorderColor());
            outer.setElevation(0);
        } else {
            cardBg.setColor(cardColor());
            cardBg.setStroke(dp(1), health.hasMissingIssue() ? Color.parseColor("#F59E0B") : borderColor());
            outer.setElevation(dp(1));
        }
        outer.setBackground(cardBg);

        LinearLayout.LayoutParams outerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outerLp.bottomMargin = dp(10);
        outer.setLayoutParams(outerLp);

        // Bold left accent bar strictly for the currently selected assistant (unified Google Blue)
        if (isActive) {
            View bar = new View(this);
            GradientDrawable barBg = new GradientDrawable();
            barBg.setColor(GOOGLE_BLUE);
            barBg.setCornerRadius(dp(99));
            bar.setBackground(barBg);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(5), dp(42));
            barLp.leftMargin = dp(8);
            barLp.rightMargin = dp(2);
            outer.addView(bar, barLp);
        }

        // Main inner content row
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(isActive ? dp(10) : dp(14), dp(13), dp(12), dp(13));
        outer.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Icon (desaturated & dimmed when disabled)
        ImageView iconIv = new ImageView(this);
        if (item.icon != null) {
            iconIv.setImageDrawable(item.icon.mutate());
        }
        if (isDisabled) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0.08f);
            iconIv.setColorFilter(new ColorMatrixColorFilter(cm));
            iconIv.setAlpha(0.42f);
        } else {
            iconIv.clearColorFilter();
            iconIv.setAlpha(1.0f);
        }
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        ivLp.rightMargin = dp(12);
        row.addView(iconIv, ivLp);

        // Middle Column: Title + Badge + Clickable Permission Count Pill
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameTv = new TextView(this);
        nameTv.setText(item.title);
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isActive ? 16.5f : 15.6f);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        if (isActive) {
            nameTv.setTextColor(isDark ? Color.WHITE : GOOGLE_BLUE_DARK);
        } else if (isDisabled) {
            nameTv.setTextColor(disabledTextColor());
        } else {
            nameTv.setTextColor(textPrimary());
        }
        titleLine.addView(nameTv);

        if (isActive) {
            TextView pill = new TextView(this);
            pill.setText("当前使用");
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setTextColor(Color.WHITE);
            pill.setPadding(dp(7), dp(2), dp(7), dp(2));
            GradientDrawable pBg = new GradientDrawable();
            pBg.setColor(GOOGLE_BLUE);
            pBg.setCornerRadius(dp(99));
            pill.setBackground(pBg);
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pLp.leftMargin = dp(8);
            titleLine.addView(pill, pLp);
        } else if (isDisabled) {
            TextView offPill = new TextView(this);
            offPill.setText("已停用");
            offPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            offPill.setTypeface(Typeface.DEFAULT_BOLD);
            offPill.setTextColor(disabledTextColor());
            offPill.setPadding(dp(6), dp(1), dp(6), dp(1));
            GradientDrawable opBg = new GradientDrawable();
            opBg.setColor(isDark ? Color.parseColor("#243044") : Color.parseColor("#E2E8F0"));
            opBg.setCornerRadius(dp(99));
            offPill.setBackground(opBg);
            LinearLayout.LayoutParams opLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            opLp.leftMargin = dp(7);
            titleLine.addView(offPill, opLp);
        }
        col.addView(titleLine);

        // Clickable Permission Count Pill (e.g., "权限 3/3 ›" or "权限 2/3 · 缺麦克风 ›")
        LinearLayout permBadgeRow = new LinearLayout(this);
        permBadgeRow.setOrientation(LinearLayout.HORIZONTAL);
        permBadgeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(4);

        TextView permPill = new TextView(this);
        permPill.setText(health.getShortSummary() + "  ›");
        permPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        permPill.setTypeface(Typeface.DEFAULT_BOLD);
        permPill.setPadding(dp(7), dp(2), dp(7), dp(2));
        GradientDrawable ppBg = new GradientDrawable();
        ppBg.setCornerRadius(dp(6));

        if (isDisabled) {
            permPill.setTextColor(disabledTextColor());
            ppBg.setColor(isDark ? Color.parseColor("#1E293B") : Color.parseColor("#E5E9F0"));
        } else if (health.hasMissingIssue()) {
            permPill.setTextColor(isDark ? Color.parseColor("#FDBA74") : Color.parseColor("#C2410C"));
            ppBg.setColor(isDark ? Color.argb(58, 249, 115, 22) : Color.parseColor("#FFEDD5"));
        } else if (isActive) {
            permPill.setTextColor(isDark ? Color.parseColor("#DBEAFE") : GOOGLE_BLUE_DARK);
            ppBg.setColor(Color.argb(isDark ? 90 : 38,
                    Color.red(GOOGLE_BLUE),
                    Color.green(GOOGLE_BLUE),
                    Color.blue(GOOGLE_BLUE)));
        } else {
            permPill.setTextColor(isDark ? Color.parseColor("#93C5FD") : GOOGLE_BLUE_DARK);
            ppBg.setColor(isDark ? Color.argb(38, 59, 130, 246) : Color.parseColor("#EFF6FF"));
        }
        permPill.setBackground(ppBg);
        permPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                showAssistantPermissionDetailDialog(item, health);
            }
        });
        permBadgeRow.addView(permPill);
        col.addView(permBadgeRow, pbLp);

        row.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // High-contrast custom capsule toggle: Unified Google Blue ON vs very pale grey OFF
        View toggle = buildHighContrastToggle(!isDisabled, GOOGLE_BLUE);
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (isActive) {
                    Toast.makeText(MainActivity.this, "当前正在使用，请先切换到其他助手再关闭", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean nextDisabled = !isDisabled;
                AssistantManager.setPackageDisabled(MainActivity.this, item.packageName, nextDisabled);
                renderUi();
                Toast.makeText(
                        MainActivity.this,
                        nextDisabled
                                ? (item.title + " 已停用（已置灰并移出磁贴循环）")
                                : (item.title + " 已启用"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(50), dp(28));
        tLp.leftMargin = dp(8);
        row.addView(toggle, tLp);

        // Tap card -> switch to this assistant (auto re-enables if currently disabled)
        outer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (isDisabled) {
                    AssistantManager.setPackageDisabled(MainActivity.this, item.packageName, false);
                }
                AssistantManager.SwitchResult res = AssistantManager.switchToAssistant(MainActivity.this, item);
                Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_SHORT).show();
                renderUi();
                if (res.success && AssistantManager.isAutoLaunchEnabled(MainActivity.this)) {
                    mainHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            triggerVoiceSession();
                        }
                    }, 300);
                }
            }
        });

        // Long-press card -> Hide / Permissions / Toggle menu
        outer.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                showRowOptionsDialog(item, isActive, isDisabled, health, allList);
                return true;
            }
        });

        return outer;
    }

    /**
     * Custom crisp capsule switch:
     * - ON: vivid bright track + pure white thumb pushed right with subtle elevation
     * - OFF: very light soft grey track + pale grey-white thumb pushed left
     */
    private View buildHighContrastToggle(boolean checked, int vividOnColor) {
        FrameLayout track = new FrameLayout(this);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(dp(99));
        if (checked) {
            trackBg.setColor(vividOnColor);
        } else {
            trackBg.setColor(isDark ? Color.parseColor("#2A3548") : Color.parseColor("#E5E7EB"));
            trackBg.setStroke(dp(1), isDark ? Color.parseColor("#3B485F") : Color.parseColor("#D1D5DB"));
        }
        track.setBackground(trackBg);

        View thumb = new View(this);
        GradientDrawable thumbBg = new GradientDrawable();
        thumbBg.setShape(GradientDrawable.OVAL);
        if (checked) {
            thumbBg.setColor(Color.WHITE);
            thumb.setElevation(dp(2));
        } else {
            thumbBg.setColor(isDark ? Color.parseColor("#94A3B8") : Color.parseColor("#FFFFFF"));
            thumb.setElevation(dp(1));
        }
        thumb.setBackground(thumbBg);

        FrameLayout.LayoutParams thLp = new FrameLayout.LayoutParams(dp(22), dp(22));
        thLp.gravity = (checked ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL;
        thLp.leftMargin = dp(3);
        thLp.rightMargin = dp(3);
        track.addView(thumb, thLp);
        return track;
    }

    private void showAssistantPermissionDetailDialog(final AssistantItem item, final PermissionHealth health) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));

        TextView intro = new TextView(this);
        String roleDesc = item.isSystemApp
                ? (AssistantManager.PKG_XIAOAI.equals(item.packageName)
                    ? "系统特权应用（已接入内置电源键桥接）· 共需 " + health.requiredTotal + " 项权限"
                    : "系统特权应用 · 共需 " + health.requiredTotal + " 项权限")
                : "普通第三方应用 · 共需 " + health.requiredTotal + " 项权限";
        intro.setText(roleDesc);
        intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        intro.setTextColor(textSecondary());
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.bottomMargin = dp(12);
        box.addView(intro, introLp);

        for (PermissionHealth.PermEntry e : health.entries) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable cb = new GradientDrawable();
            cb.setCornerRadius(dp(12));
            cb.setColor(e.isOk()
                    ? (isDark ? Color.argb(30, 34, 197, 94) : Color.parseColor("#F0FDF4"))
                    : (isDark ? Color.argb(45, 249, 115, 22) : Color.parseColor("#FFF7ED")));
            cb.setStroke(dp(1), e.isOk()
                    ? (isDark ? Color.argb(80, 34, 197, 94) : Color.parseColor("#BBF7D0"))
                    : Color.parseColor("#F59E0B"));
            card.setBackground(cb);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(8);
            card.setLayoutParams(cLp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView pn = new TextView(this);
            pn.setText(e.name);
            pn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            pn.setTypeface(Typeface.DEFAULT_BOLD);
            pn.setTextColor(textPrimary());
            top.addView(pn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView st = new TextView(this);
            if (e.state == PermissionHealth.STATE_SYSTEM_EXEMPT) {
                st.setText("✓ 系统免检");
                st.setTextColor(Color.parseColor("#16A34A"));
            } else if (e.state == PermissionHealth.STATE_ALLOWED) {
                st.setText("✓ 已开启");
                st.setTextColor(Color.parseColor("#16A34A"));
            } else {
                st.setText("✕ 未开启");
                st.setTextColor(Color.parseColor("#EA580C"));
            }
            st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            top.addView(st);
            card.addView(top);

            TextView rs = new TextView(this);
            rs.setText(e.reason);
            rs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.6f);
            rs.setTextColor(textSecondary());
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = dp(3);
            card.addView(rs, rLp);

            box.addView(card);
        }

        new AlertDialog.Builder(this)
                .setTitle(item.title + " · 权限详情 (" + health.requiredGranted + "/" + health.requiredTotal + ")")
                .setView(box)
                .setNegativeButton("关闭", null)
                .setPositiveButton("打开权限页", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AssistantManager.openMiuiPermissionEditor(MainActivity.this, item.packageName);
                    }
                })
                .show();
    }

    private void showSelfAndOverviewPermissionDialog(final List<AssistantItem> visibleList) {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(10));
        sv.addView(box);

        boolean secureOk = AssistantManager.hasWriteSecureSettings(this);
        boolean sysOk = AssistantManager.hasWriteSystemSettings(this);

        TextView h1 = new TextView(this);
        h1.setText("一、本应用「AI 语音切换」所需权限 (2 项 · 无需 Root)");
        h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.2f);
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        h1.setTextColor(textPrimary());
        box.addView(h1);

        box.addView(buildSimplePermLine(
                "修改安全设置 (WRITE_SECURE_SETTINGS)",
                "用于切换系统默认数字助理 (voice_interaction_service / assistant)",
                secureOk));
        box.addView(buildSimplePermLine(
                "修改系统设置 (WRITE_SETTINGS)",
                "用于读取与配合维护电源键唤醒参数（无需 Root）",
                sysOk));

        TextView h2 = new TextView(this);
        h2.setText("二、各语音助手所需权限统计");
        h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.2f);
        h2.setTypeface(Typeface.DEFAULT_BOLD);
        h2.setTextColor(textPrimary());
        LinearLayout.LayoutParams h2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        h2Lp.topMargin = dp(12);
        h2Lp.bottomMargin = dp(6);
        box.addView(h2, h2Lp);

        TextView ruleNote = new TextView(this);
        ruleNote.setText("• 系统特权应用（Gemini / 超级小爱）：需 2 项（麦克风 + 系统特权放行后台弹窗）\n"
                + "• 普通第三方 AI（ChatGPT / Perplexity / Meta AI 等）：需 3 项（麦克风 + 后台弹出界面 + 锁屏显示）");
        ruleNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.6f);
        ruleNote.setTextColor(textSecondary());
        ruleNote.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams rnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rnLp.bottomMargin = dp(8);
        box.addView(ruleNote, rnLp);

        for (AssistantItem item : visibleList) {
            PermissionHealth h = AssistantManager.inspectPermissions(this, item);
            box.addView(buildSimplePermLine(
                    item.title + " (" + h.requiredGranted + "/" + h.requiredTotal + ")",
                    h.hasMissingIssue() ? h.getShortSummary() : "所需权限已全部就绪",
                    !h.hasMissingIssue()));
        }

        new AlertDialog.Builder(this)
                .setTitle("权限清单与说明")
                .setView(sv)
                .setPositiveButton("知道了", null)
                .show();
    }

    private View buildSimplePermLine(String title, String sub, boolean ok) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.VERTICAL);
        line.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(isDark ? Color.parseColor("#1E293B") : Color.parseColor("#F8FAFC"));
        bg.setStroke(dp(1), ok
                ? (isDark ? Color.argb(60, 34, 197, 94) : Color.parseColor("#D1FAE5"))
                : Color.parseColor("#F59E0B"));
        line.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        line.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.6f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(textPrimary());
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tag = new TextView(this);
        tag.setText(ok ? "✓ 就绪" : "✕ 缺失");
        tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        tag.setTextColor(ok ? Color.parseColor("#16A34A") : Color.parseColor("#EA580C"));
        top.addView(tag);
        line.addView(top);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        s.setTextColor(textSecondary());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(2);
        line.addView(s, slp);
        return line;
    }

    private void showRowOptionsDialog(
            final AssistantItem item,
            final boolean isActive,
            final boolean isDisabled,
            final PermissionHealth health,
            final List<AssistantItem> allList) {
        final List<String> opts = new ArrayList<>();
        opts.add("查看权限详情 (" + health.requiredGranted + "/" + health.requiredTotal + ")");
        opts.add("打开小米权限设置页");
        if (!isActive) {
            opts.add(isDisabled ? "重新启用此 AI" : "停用此 AI（保留在列表置灰）");
            opts.add("从主页隐藏此 AI（可在管理中恢复）");
        }

        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(opts.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String picked = opts.get(which);
                        if (picked.startsWith("查看权限")) {
                            showAssistantPermissionDetailDialog(item, health);
                        } else if (picked.startsWith("打开小米")) {
                            AssistantManager.openMiuiPermissionEditor(MainActivity.this, item.packageName);
                        } else if (picked.startsWith("重新启用")) {
                            AssistantManager.setPackageDisabled(MainActivity.this, item.packageName, false);
                            renderUi();
                        } else if (picked.startsWith("停用此")) {
                            AssistantManager.setPackageDisabled(MainActivity.this, item.packageName, true);
                            renderUi();
                        } else if (picked.startsWith("从主页隐藏")) {
                            AssistantManager.setPackageHidden(MainActivity.this, item.packageName, true);
                            Toast.makeText(MainActivity.this, "已隐藏 " + item.title + "（可在「⚙ 管理」中恢复）", Toast.LENGTH_SHORT).show();
                            renderUi();
                        }
                    }
                })
                .show();
    }

    private void showManageDialog(final List<AssistantItem> allAssistants, final AssistantItem current) {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        sv.addView(box);

        TextView s1 = new TextView(this);
        s1.setText("主页可见性管理（恢复已长按隐藏的 AI）");
        s1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        s1.setTextColor(textSecondary());
        LinearLayout.LayoutParams s1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        s1Lp.bottomMargin = dp(8);
        box.addView(s1, s1Lp);

        for (final AssistantItem item : allAssistants) {
            final boolean isActive = (current != null && current.packageName.equals(item.packageName));
            final boolean isHidden = AssistantManager.isPackageHidden(this, item.packageName) && !isActive;

            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, dp(8), 0, dp(8));

            if (item.icon != null) {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(item.icon.mutate());
                if (isHidden) {
                    ColorMatrix cm = new ColorMatrix();
                    cm.setSaturation(0.1f);
                    iv.setColorFilter(new ColorMatrixColorFilter(cm));
                    iv.setAlpha(0.45f);
                } else {
                    iv.clearColorFilter();
                    iv.setAlpha(1f);
                }
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(32), dp(32));
                ivLp.rightMargin = dp(10);
                line.addView(iv, ivLp);
            }

            LinearLayout tc = new LinearLayout(this);
            tc.setOrientation(LinearLayout.VERTICAL);
            TextView tv = new TextView(this);
            tv.setText(item.title + (isActive ? " (当前使用)" : (isHidden ? " (已隐藏)" : "")));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            tv.setTextColor(isHidden ? disabledTextColor() : textPrimary());
            tc.addView(tv);

            PermissionHealth h = AssistantManager.inspectPermissions(this, item);
            TextView w = new TextView(this);
            w.setText(h.getShortSummary());
            w.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            w.setTextColor(h.hasMissingIssue() ? Color.parseColor("#EA580C") : textSecondary());
            tc.addView(w);
            line.addView(tc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final boolean[] visibleState = new boolean[]{!isHidden};
            final FrameLayout swHolder = new FrameLayout(this);
            final Runnable[] refreshSw = new Runnable[1];
            refreshSw[0] = new Runnable() {
                @Override
                public void run() {
                    swHolder.removeAllViews();
                    View t = buildHighContrastToggle(visibleState[0], GOOGLE_BLUE);
                    swHolder.addView(t, new FrameLayout.LayoutParams(dp(46), dp(26)));
                }
            };
            refreshSw[0].run();
            swHolder.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (isActive) {
                        Toast.makeText(MainActivity.this, "当前使用中的 AI 不能隐藏", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    visibleState[0] = !visibleState[0];
                    AssistantManager.setPackageHidden(MainActivity.this, item.packageName, !visibleState[0]);
                    refreshSw[0].run();
                }
            });
            line.addView(swHolder);
            box.addView(line);
        }

        View div = new View(this);
        div.setBackgroundColor(borderColor());
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dLp.topMargin = dp(10);
        dLp.bottomMargin = dp(10);
        box.addView(div, dLp);

        LinearLayout autoRow = new LinearLayout(this);
        autoRow.setOrientation(LinearLayout.HORIZONTAL);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);
        autoRow.setPadding(0, dp(4), 0, dp(4));
        TextView autoTv = new TextView(this);
        autoTv.setText("切换后立即弹出语音对话");
        autoTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        autoTv.setTextColor(textPrimary());
        autoRow.addView(autoTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final boolean[] autoState = new boolean[]{AssistantManager.isAutoLaunchEnabled(this)};
        final FrameLayout autoHolder = new FrameLayout(this);
        final Runnable[] refreshAuto = new Runnable[1];
        refreshAuto[0] = new Runnable() {
            @Override
            public void run() {
                autoHolder.removeAllViews();
                autoHolder.addView(
                        buildHighContrastToggle(autoState[0], Color.parseColor("#3B82F6")),
                        new FrameLayout.LayoutParams(dp(46), dp(26)));
            }
        };
        refreshAuto[0].run();
        autoHolder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                autoState[0] = !autoState[0];
                AssistantManager.setAutoLaunchEnabled(MainActivity.this, autoState[0]);
                refreshAuto[0].run();
            }
        });
        autoRow.addView(autoHolder);
        box.addView(autoRow);

        new AlertDialog.Builder(this)
                .setTitle("管理 AI 与设置")
                .setView(sv)
                .setNeutralButton("重置语音会话", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                final boolean ok = AssistantManager.resetCurrentSession(MainActivity.this);
                                mainHandler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        Toast.makeText(
                                                MainActivity.this,
                                                ok ? "已重置并重绑语音会话" : "重置失败",
                                                Toast.LENGTH_SHORT).show();
                                    }
                                });
                            }
                        }).start();
                    }
                })
                .setPositiveButton("完成", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        renderUi();
                    }
                })
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        renderUi();
                    }
                })
                .show();
    }

    private void triggerVoiceSession() {
        try {
            boolean shown = showAssist(null);
            if (!shown) {
                Toast.makeText(this, "正在连接语音服务，可在「⚙ 管理」中点重置会话", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            Toast.makeText(this, "唤起失败: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private int bgColor() {
        return isDark ? Color.parseColor("#0B1120") : Color.parseColor("#F3F5FA");
    }

    private int cardColor() {
        return isDark ? Color.parseColor("#182235") : Color.parseColor("#FFFFFF");
    }

    private int disabledCardColor() {
        return isDark ? Color.parseColor("#111827") : Color.parseColor("#F1F5F9");
    }

    private int borderColor() {
        return isDark ? Color.parseColor("#2A364C") : Color.parseColor("#E2E8F0");
    }

    private int disabledBorderColor() {
        return isDark ? Color.parseColor("#1E293B") : Color.parseColor("#E5E7EB");
    }

    private int textPrimary() {
        return isDark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
    }

    private int textSecondary() {
        return isDark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
    }

    private int textMuted() {
        return isDark ? Color.parseColor("#64748B") : Color.parseColor("#94A3B8");
    }

    private int disabledTextColor() {
        return isDark ? Color.parseColor("#52617A") : Color.parseColor("#94A3B8");
    }

    private int blendColors(int base, int overlay) {
        float a = Color.alpha(overlay) / 255f;
        int r = (int) (Color.red(base) * (1 - a) + Color.red(overlay) * a);
        int g = (int) (Color.green(base) * (1 - a) + Color.green(overlay) * a);
        int b = (int) (Color.blue(base) * (1 - a) + Color.blue(overlay) * a);
        return Color.rgb(r, g, b);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
