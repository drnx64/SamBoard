package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Smart Suggestions screen: master switch, detector switches, and usage notes. */
public final class GboardSmartSuggestionsSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private static final String TAG = "GboardPatches";

    private static final Map<String, int[]> DETECTOR_TEXT = detectorText();

    private final String title;
    private final String summary;
    private final String headerBadge;
    private final String enableTitle;
    private final String enableSummary;
    private final String sectionFeature;
    private final String sectionDetectors;
    private final String sectionUsage;
    private final String usageTitle;
    private final String usageSummary;
    private final String privacyTitle;
    private final String privacySummary;
    private final String errorTitle;
    private final String errorSummary;

    public GboardSmartSuggestionsSettingsFeature(Context context) {
        title = text(context, R.string.gboard_patches_smart_suggestions_title);
        summary = text(context, R.string.gboard_patches_smart_suggestions_summary);
        headerBadge = text(context, R.string.gboard_patches_header_badge);
        enableTitle = text(context, R.string.gboard_patches_smart_suggestions_enable_title);
        enableSummary = text(context, R.string.gboard_patches_smart_suggestions_enable_summary);
        sectionFeature = text(context, R.string.gboard_patches_smart_suggestions_section_feature);
        sectionDetectors =
                text(context, R.string.gboard_patches_smart_suggestions_section_detectors);
        sectionUsage = text(context, R.string.gboard_patches_smart_suggestions_section_usage);
        usageTitle = text(context, R.string.gboard_patches_smart_suggestions_usage_title);
        usageSummary = text(context, R.string.gboard_patches_smart_suggestions_usage_summary);
        privacyTitle = text(context, R.string.gboard_patches_smart_suggestions_privacy_title);
        privacySummary = text(context, R.string.gboard_patches_smart_suggestions_privacy_summary);
        errorTitle = text(context, R.string.gboard_patches_smart_suggestions_error_title);
        errorSummary = text(context, R.string.gboard_patches_smart_suggestions_error_summary);
    }

    @Override
    public String getEntryTitle() {
        return title;
    }

    @Override
    public String getEntrySummary() {
        return summary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_SMART_SUGGESTIONS);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            if (host == null || host.getContext() == null) {
                return errorScreen();
            }
            Context context = host.getContext();
            boolean enabled = GboardSmartSuggestionsSettings.readEnabled(context);
            return buildScreenForState(
                    enabled,
                    value -> GboardSmartSuggestionsSettings.writeEnabled(context, value),
                    detectorRows(context, enabled));
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to render Smart Suggestions settings", throwable);
            return errorScreen();
        }
    }

    GboardPatchesSettingsContract.Screen buildScreenForState(boolean enabled,
            GboardPatchesSettingsContract.ToggleAction toggleAction,
            List<GboardPatchesSettingsContract.Row> detectorRows) {
        List<GboardPatchesSettingsContract.Section> sections = new ArrayList<>();
        sections.add(new GboardPatchesSettingsContract.Section(
                sectionFeature,
                Collections.singletonList(
                        new GboardPatchesSettingsContract.ToggleRow(
                                enableTitle,
                                enableSummary,
                                true,
                                enabled,
                                toggleAction))));
        if (!detectorRows.isEmpty()) {
            sections.add(new GboardPatchesSettingsContract.Section(
                    sectionDetectors, detectorRows));
        }
        sections.add(new GboardPatchesSettingsContract.Section(
                sectionUsage,
                Arrays.asList(
                        new GboardPatchesSettingsContract.InfoRow(
                                usageTitle,
                                usageSummary,
                                true),
                        new GboardPatchesSettingsContract.InfoRow(
                                privacyTitle,
                                privacySummary,
                                true))));
        return new GboardPatchesSettingsContract.Screen(
                title,
                headerBadge,
                title,
                summary,
                Collections.emptyList(),
                sections);
    }

    private List<GboardPatchesSettingsContract.Row> detectorRows(Context context,
            boolean masterEnabled) {
        List<GboardPatchesSettingsContract.Row> rows = new ArrayList<>();
        for (SuggestionDetector detector : GboardSmartSuggestionsRegistry.detectors()) {
            int[] textIds = DETECTOR_TEXT.get(detector.id());
            if (textIds == null) {
                continue;
            }
            String detectorId = detector.id();
            String detectorTitle = text(context, textIds[0]);
            String detectorSummary = text(context, textIds[1]);
            boolean detectorEnabled = GboardSmartSuggestionsSettings.readDetectorEnabled(
                    context, detectorId, GboardSmartSuggestionsSettings.DEFAULT_DETECTOR_ENABLED);
            rows.add(new GboardPatchesSettingsContract.ToggleRow(
                    detectorTitle,
                    detectorSummary,
                    masterEnabled,
                    detectorEnabled,
                    value -> GboardSmartSuggestionsSettings.writeDetectorEnabled(
                            context, detectorId, value)));
        }
        return rows;
    }

    private GboardPatchesSettingsContract.Screen errorScreen() {
        return new GboardPatchesSettingsContract.Screen(
                title,
                headerBadge,
                title,
                summary,
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        errorTitle,
                        errorSummary,
                        GboardPatchesSettingsContract.StatusTone.WARNING)),
                Collections.emptyList());
    }

    private static Map<String, int[]> detectorText() {
        Map<String, int[]> textIds = new LinkedHashMap<>();
        textIds.put("date_time", new int[]{
                R.string.gboard_patches_smart_suggestions_detector_date_time_title,
                R.string.gboard_patches_smart_suggestions_detector_date_time_summary});
        textIds.put("conversion", new int[]{
                R.string.gboard_patches_smart_suggestions_detector_conversion_title,
                R.string.gboard_patches_smart_suggestions_detector_conversion_summary});
        textIds.put("contact_tidy", new int[]{
                R.string.gboard_patches_smart_suggestions_detector_contact_tidy_title,
                R.string.gboard_patches_smart_suggestions_detector_contact_tidy_summary});
        return Collections.unmodifiableMap(textIds);
    }

    private static String text(Context context, int resourceId) {
        return GboardSettingsText.get(context, resourceId);
    }
}
