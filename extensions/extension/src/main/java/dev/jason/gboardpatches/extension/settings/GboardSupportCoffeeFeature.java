package dev.jason.gboardpatches.extension.settings;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;

import dev.jason.gboardpatches.extension.R;

/**
 * Bottom "support" entry with a dark/light card layout that points at the
 * SamBoard GitHub repository instead of a third-party donation page.
 */
public final class GboardSupportCoffeeFeature implements GboardPatchesSettingsContract.Feature {
    private static final String GITHUB_URL = "https://github.com/drnx64/SamBoard";

    private final String entryTitle;
    private final String entrySummary;
    private final String headerBadge;
    private final String cardTitle;
    private final String cardSubtitle;
    private final String githubTitle;
    private final String githubSummary;

    public GboardSupportCoffeeFeature(Context context) {
        this.entryTitle = GboardSettingsText.get(context, R.string.gboard_patches_support_coffee_title);
        this.entrySummary = GboardSettingsText.get(context, R.string.gboard_patches_support_coffee_summary);
        this.headerBadge = GboardSettingsText.get(context, R.string.gboard_patches_header_badge);
        this.cardTitle = GboardSettingsText.get(context, R.string.gboard_patches_support_card_title);
        this.cardSubtitle = GboardSettingsText.get(context, R.string.gboard_patches_support_card_subtitle);
        this.githubTitle = GboardSettingsText.get(context,
                R.string.gboard_patches_advanced_voice_github_star_title);
        this.githubSummary = GboardSettingsText.get(context,
                R.string.gboard_patches_advanced_voice_github_star_summary);
    }

    @Override
    public String getEntryTitle() {
        return entryTitle;
    }

    @Override
    public String getEntrySummary() {
        return entrySummary;
    }

    @Override
    public int getEntryIcon() {
        return GboardPatchesIcons.HEART;
    }

    @Override
    public String getEntryTone() {
        return "pink";
    }

    @Override
    public boolean isAvailable(Context context) {
        return true;
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        GboardPatchesSettingsContract.CustomViewRow cardRow =
                new GboardPatchesSettingsContract.CustomViewRow(h -> buildSupportCard(h));

        return new GboardPatchesSettingsContract.Screen(
                entryTitle,
                headerBadge,
                entryTitle,
                entrySummary,
                Collections.emptyList(),
                Collections.singletonList(
                        new GboardPatchesSettingsContract.Section(
                                null,
                                null,
                                GboardPatchesSettingsContract.SectionStyle.DEFAULT,
                                Collections.singletonList(cardRow))),
                GboardPatchesSettingsContract.RefreshPolicy.none(),
                GboardPatchesSettingsContract.PanelStyle.FLAT);
    }

    private View buildSupportCard(GboardPatchesSettingsContract.FeatureHost host) {
        Context context = host.getContext();
        boolean nightMode = isNightMode(context);

        int containerBgColor = nightMode ? 0xFF161A23 : 0xFFF7F8FC;
        int containerStrokeColor = nightMode ? 0xFF2B3140 : 0xFFDCE1EC;
        int titleColor = nightMode ? 0xFFF5F7FA : 0xFF15181F;
        int subtitleColor = nightMode ? 0xFF9AA3B2 : 0xFF5C6473;
        int accentColor = nightMode ? 0xFFFF9838 : 0xFFC85A17;

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(context, 20);
        int padV = dp(context, 22);
        container.setPadding(padH, padV, padH, padV);
        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setColor(containerBgColor);
        containerBg.setCornerRadius(dp(context, 26));
        containerBg.setStroke(dp(context, 1), containerStrokeColor);
        container.setBackground(containerBg);

        TextView titleView = new TextView(context);
        titleView.setText(cardTitle);
        titleView.setTextColor(titleColor);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = dp(context, 6);
        container.addView(titleView, titleLp);

        TextView subtitleView = new TextView(context);
        subtitleView.setText(cardSubtitle);
        subtitleView.setTextColor(subtitleColor);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.bottomMargin = dp(context, 20);
        container.addView(subtitleView, subLp);

        // Single warm card linking to the SamBoard repository.
        LinearLayout githubCard = new LinearLayout(context);
        githubCard.setOrientation(LinearLayout.HORIZONTAL);
        githubCard.setGravity(Gravity.CENTER_VERTICAL);
        githubCard.setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16));
        githubCard.setClickable(true);
        githubCard.setFocusable(true);
        GradientDrawable githubBg = new GradientDrawable();
        githubBg.setColor(nightMode ? 0xFF472A1A : 0xFFFFF3E8);
        githubBg.setCornerRadius(dp(context, 18));
        githubBg.setStroke(dp(context, 1.2f), nightMode ? 0xFFAD6434 : 0xFFE6853C);
        githubCard.setBackground(githubBg);

        LinearLayout githubTextCol = new LinearLayout(context);
        githubTextCol.setOrientation(LinearLayout.VERTICAL);
        TextView githubTitleView = new TextView(context);
        githubTitleView.setText(githubTitle);
        githubTitleView.setTextColor(accentColor);
        githubTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        githubTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        githubTextCol.addView(githubTitleView);

        TextView githubSubView = new TextView(context);
        githubSubView.setText(githubSummary);
        githubSubView.setTextColor(nightMode ? 0xFFB8BFC9 : 0xFF5F6570);
        githubSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams gsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gsLp.topMargin = dp(context, 4);
        githubTextCol.addView(githubSubView, gsLp);

        LinearLayout.LayoutParams cardTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cardTextLp.rightMargin = dp(context, 10);
        githubCard.addView(githubTextCol, cardTextLp);

        TextView arrowView = new TextView(context);
        arrowView.setText("\u2192");
        arrowView.setTextColor(accentColor);
        arrowView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        arrowView.setTypeface(Typeface.DEFAULT_BOLD);
        githubCard.addView(arrowView);

        githubCard.setOnClickListener(v ->
                GboardPatchesSettingsContract.openExternalUrl(host, GITHUB_URL));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        container.addView(githubCard, cardLp);

        return container;
    }

    private static boolean isNightMode(Context context) {
        if (context == null || context.getResources() == null) {
            return true;
        }
        int mask = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    private static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }
}
