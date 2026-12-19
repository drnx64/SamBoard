package dev.jason.gboardpatches.extension.smartsuggestions;

import android.app.Dialog;
import android.content.Context;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSheet;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/** Smart Suggestions screen: master switch, detectors, snippets, and usage notes. */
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
    private final String sectionSnippets;
    private final String snippetAdd;
    private final String snippetEmpty;
    private final String snippetEdit;
    private final String snippetTrigger;
    private final String snippetTriggerHint;
    private final String snippetBody;
    private final String snippetBodyHint;
    private final String snippetDelete;
    private final String snippetInvalid;
    private final String snippetVariables;
    private final String snippetVariablesSummary;
    private final String snippetVariablesHint;
    private final String sectionUsage;
    private final String usageTitle;
    private final String usageSummary;
    private final String privacyTitle;
    private final String privacySummary;
    private final String otpWarning;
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
        sectionSnippets =
                text(context, R.string.gboard_patches_smart_suggestions_snippets_section);
        snippetAdd = text(context, R.string.gboard_patches_smart_suggestions_snippet_add);
        snippetEmpty = text(context, R.string.gboard_patches_smart_suggestions_snippet_empty);
        snippetEdit = text(context, R.string.gboard_patches_smart_suggestions_snippet_edit);
        snippetTrigger = text(context, R.string.gboard_patches_smart_suggestions_snippet_trigger);
        snippetTriggerHint =
                text(context, R.string.gboard_patches_smart_suggestions_snippet_trigger_hint);
        snippetBody = text(context, R.string.gboard_patches_smart_suggestions_snippet_body);
        snippetBodyHint =
                text(context, R.string.gboard_patches_smart_suggestions_snippet_body_hint);
        snippetDelete = text(context, R.string.gboard_patches_smart_suggestions_snippet_delete);
        snippetInvalid = text(context, R.string.gboard_patches_smart_suggestions_snippet_invalid);
        snippetVariables =
                text(context, R.string.gboard_patches_smart_suggestions_snippet_variables);
        snippetVariablesSummary =
                text(context, R.string.gboard_patches_smart_suggestions_snippet_variables_summary);
        snippetVariablesHint =
                text(context, R.string.gboard_patches_smart_suggestions_snippet_variables_hint);
        sectionUsage = text(context, R.string.gboard_patches_smart_suggestions_section_usage);
        usageTitle = text(context, R.string.gboard_patches_smart_suggestions_usage_title);
        usageSummary = text(context, R.string.gboard_patches_smart_suggestions_usage_summary);
        privacyTitle = text(context, R.string.gboard_patches_smart_suggestions_privacy_title);
        privacySummary = text(context, R.string.gboard_patches_smart_suggestions_privacy_summary);
        otpWarning = text(context,
                R.string.gboard_patches_smart_suggestions_detector_otp_warning);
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
                    detectorRows(context, enabled),
                    snippetRows(host, context, enabled));
        } catch (Throwable throwable) {
            Log.w(TAG, "Failed to render Smart Suggestions settings", throwable);
            return errorScreen();
        }
    }

    GboardPatchesSettingsContract.Screen buildScreenForState(boolean enabled,
            GboardPatchesSettingsContract.ToggleAction toggleAction,
            List<GboardPatchesSettingsContract.Row> detectorRows,
            List<GboardPatchesSettingsContract.Row> snippetRows) {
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
        if (!snippetRows.isEmpty()) {
            sections.add(new GboardPatchesSettingsContract.Section(
                    sectionSnippets, snippetRows));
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
                    context, detectorId,
                    GboardSmartSuggestionsSettings.defaultDetectorEnabled(detectorId));
            rows.add(new GboardPatchesSettingsContract.ToggleRow(
                    detectorTitle,
                    detectorSummary,
                    masterEnabled,
                    detectorEnabled,
                    value -> GboardSmartSuggestionsSettings.writeDetectorEnabled(
                            context, detectorId, value)));
            if (OtpDetector.ID.equals(detectorId) && detectorEnabled) {
                // The privacy warning only matters while the chip can actually run.
                rows.add(new GboardPatchesSettingsContract.InfoRow(
                        otpWarning, null, masterEnabled));
            }
        }
        return rows;
    }

    private List<GboardPatchesSettingsContract.Row> snippetRows(
            GboardPatchesSettingsContract.FeatureHost host, Context context,
            boolean masterEnabled) {
        List<GboardPatchesSettingsContract.Row> rows = new ArrayList<>();
        rows.add(new GboardPatchesSettingsContract.CommandRow(
                snippetAdd,
                null,
                masterEnabled,
                () -> showSnippetEditor(host, null)));
        List<GboardSnippetsSettings.Snippet> snippets = GboardSnippetsSettings.readSnippets(context);
        if (snippets.isEmpty()) {
            rows.add(new GboardPatchesSettingsContract.InfoRow(snippetEmpty, null, false));
        } else {
            for (GboardSnippetsSettings.Snippet snippet : snippets) {
                rows.add(new GboardPatchesSettingsContract.CommandRow(
                        snippet.trigger,
                        preview(snippet.body),
                        masterEnabled,
                        () -> showSnippetEditor(host, snippet)));
            }
        }
        rows.add(new GboardPatchesSettingsContract.CommandRow(
                snippetVariables,
                snippetVariablesSummary,
                true,
                () -> showVariablesDialog(host)));
        return rows;
    }

    private void showSnippetEditor(GboardPatchesSettingsContract.FeatureHost host,
            GboardSnippetsSettings.Snippet existing) {
        Context ctx = host.getContext();
        GboardPatchesSettingsContract.showManagedDialog(host, onDismiss -> {
            GboardPatchesSheet.Palette palette = GboardPatchesSheet.Palette.forContext(ctx);
            Dialog dialog = GboardPatchesSheet.createDialog(ctx);
            LinearLayout sheet = GboardPatchesSheet.createContainer(ctx, palette);
            sheet.addView(GboardPatchesSheet.createHandle(ctx, palette, 8));
            sheet.addView(GboardPatchesSheet.createTitle(ctx, palette, existing == null
                    ? snippetAdd : snippetEdit));

            LinearLayout content = new LinearLayout(ctx);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(ctx, 24), 0, dp(ctx, 24), dp(ctx, 8));

            content.addView(GboardPatchesSheet.createLabel(
                    ctx, palette, snippetTrigger), matchWidth());
            EditText triggerInput = GboardPatchesSheet.createInput(ctx, palette,
                    snippetTriggerHint, false);
            if (existing != null) {
                triggerInput.setText(existing.trigger);
                triggerInput.setSelection(existing.trigger.length());
            }
            content.addView(triggerInput, matchWidth());

            TextView bodyLabel = GboardPatchesSheet.createLabel(ctx, palette, snippetBody);
            LinearLayout.LayoutParams bodyLabelLp = matchWidth();
            bodyLabelLp.topMargin = dp(ctx, 14);
            content.addView(bodyLabel, bodyLabelLp);
            EditText bodyInput = GboardPatchesSheet.createInput(ctx, palette,
                    snippetBodyHint, true);
            if (existing != null) {
                bodyInput.setText(existing.body);
            }
            content.addView(bodyInput, matchWidth());

            final boolean[] enabledState = new boolean[] {existing == null || existing.enabled};
            LinearLayout switchList = new LinearLayout(ctx);
            switchList.setOrientation(LinearLayout.VERTICAL);
            switchList.setPadding(0, dp(ctx, 8), 0, 0);
            switchList.addView(GboardPatchesSheet.createSwitchRow(ctx, palette,
                    enableTitle,
                    null,
                    enabledState[0],
                    (button, checked) -> enabledState[0] = checked), matchWidth());
            content.addView(switchList, matchWidth());

            TextView status = new TextView(ctx);
            status.setTextColor(palette.danger);
            status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            status.setVisibility(TextView.GONE);
            status.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), 0);
            content.addView(status, matchWidth());

            sheet.addView(GboardPatchesSheet.createCappedScrollView(ctx, content, 0.62f));

            LinearLayout foot = new LinearLayout(ctx);
            foot.setOrientation(LinearLayout.VERTICAL);
            foot.setPadding(dp(ctx, 24), dp(ctx, 10), dp(ctx, 24), 0);

            TextView saveButton = GboardPatchesSheet.createPrimaryButton(ctx, palette,
                    text(ctx, R.string.gboard_patches_dialog_save), null);
            saveButton.setOnClickListener(view -> {
                String trigger = triggerInput.getText() == null
                        ? ""
                        : triggerInput.getText().toString().trim();
                String body = bodyInput.getText() == null
                        ? ""
                        : bodyInput.getText().toString();
                GboardSnippetsSettings.Snippet updated = new GboardSnippetsSettings.Snippet(
                        trigger, body, enabledState[0]);
                boolean saved = GboardSnippetsSettings.isValid(updated)
                        && GboardSnippetsSettings.saveSnippet(ctx, existing, updated);
                if (!saved) {
                    status.setText(snippetInvalid);
                    status.setVisibility(TextView.VISIBLE);
                    return;
                }
                dialog.dismiss();
                GboardPatchesSettingsContract.refresh(host);
            });
            foot.addView(saveButton, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 48)));

            LinearLayout actions = GboardPatchesSheet.createButtonRow(ctx);
            actions.setPadding(0, dp(ctx, 6), 0, 0);
            actions.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_patches_dialog_cancel),
                    palette.textSecondary,
                    dialog::dismiss), new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (existing != null) {
                actions.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                        snippetDelete,
                        palette.danger,
                        () -> {
                            GboardSnippetsSettings.deleteSnippet(ctx, existing);
                            dialog.dismiss();
                            GboardPatchesSettingsContract.refresh(host);
                        }), new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            foot.addView(actions);

            sheet.addView(foot);

            dialog.setContentView(sheet, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dialog.setOnDismissListener(d -> {
                if (onDismiss != null) {
                    onDismiss.run();
                }
            });
            Window window = dialog.getWindow();
            if (window != null) {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.show();
            triggerInput.requestFocus();
            return true;
        });
    }

    private void showVariablesDialog(GboardPatchesSettingsContract.FeatureHost host) {
        Context ctx = host.getContext();
        GboardPatchesSettingsContract.showManagedDialog(host, onDismiss -> {
            GboardPatchesSheet.Palette palette = GboardPatchesSheet.Palette.forContext(ctx);
            Dialog dialog = GboardPatchesSheet.createDialog(ctx);
            LinearLayout sheet = GboardPatchesSheet.createContainer(ctx, palette);
            sheet.addView(GboardPatchesSheet.createHandle(ctx, palette, 8));
            sheet.addView(GboardPatchesSheet.createTitle(ctx, palette, snippetVariables));

            LinearLayout content = new LinearLayout(ctx);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(ctx, 24), 0, dp(ctx, 24), dp(ctx, 4));
            content.addView(GboardPatchesSheet.createBodyText(
                    ctx, palette, snippetVariablesHint), matchWidth());

            EditText editor = GboardPatchesSheet.createInput(ctx, palette,
                    snippetVariablesHint, true);
            editor.setTypeface(android.graphics.Typeface.MONOSPACE);
            editor.setText(GboardSnippetsSettings.readVariablesRaw(ctx));
            LinearLayout.LayoutParams editorLp = matchWidth();
            editorLp.topMargin = dp(ctx, 12);
            editorLp.height = dp(ctx, 220);
            content.addView(editor, editorLp);

            TextView status = new TextView(ctx);
            status.setTextColor(palette.danger);
            status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            status.setVisibility(TextView.GONE);
            status.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), 0);
            content.addView(status, matchWidth());

            sheet.addView(GboardPatchesSheet.createCappedScrollView(ctx, content, 0.6f));

            LinearLayout foot = new LinearLayout(ctx);
            foot.setOrientation(LinearLayout.VERTICAL);
            foot.setPadding(dp(ctx, 24), dp(ctx, 10), dp(ctx, 24), 0);

            TextView saveButton = GboardPatchesSheet.createPrimaryButton(ctx, palette,
                    text(ctx, R.string.gboard_patches_dialog_save), null);
            saveButton.setOnClickListener(view -> {
                String raw = editor.getText() == null ? "" : editor.getText().toString();
                if (!GboardSnippetsSettings.saveVariablesRaw(ctx, raw)) {
                    status.setText(snippetInvalid);
                    status.setVisibility(TextView.VISIBLE);
                    return;
                }
                dialog.dismiss();
                GboardPatchesSettingsContract.refresh(host);
            });
            foot.addView(saveButton, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 48)));

            LinearLayout actions = GboardPatchesSheet.createButtonRow(ctx);
            actions.setPadding(0, dp(ctx, 6), 0, 0);
            actions.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_patches_dialog_cancel),
                    palette.textSecondary,
                    dialog::dismiss), new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(actions);

            sheet.addView(foot);

            dialog.setContentView(sheet, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dialog.setOnDismissListener(d -> {
                if (onDismiss != null) {
                    onDismiss.run();
                }
            });
            Window window = dialog.getWindow();
            if (window != null) {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.show();
            editor.requestFocus();
            return true;
        });
    }

    private static String preview(String body) {
        String single = body.replace('\n', ' ').replace('\r', ' ').trim();
        return single.length() > 60 ? single.substring(0, 59) + "..." : single;
    }

    private static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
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
        textIds.put("selection_transform", new int[]{
                R.string.gboard_patches_smart_suggestions_detector_selection_transform_title,
                R.string.gboard_patches_smart_suggestions_detector_selection_transform_summary});
        textIds.put("otp", new int[]{
                R.string.gboard_patches_smart_suggestions_detector_otp_title,
                R.string.gboard_patches_smart_suggestions_detector_otp_summary});
        return Collections.unmodifiableMap(textIds);
    }

    private static String text(Context context, int resourceId) {
        return GboardSettingsText.get(context, resourceId);
    }
}
