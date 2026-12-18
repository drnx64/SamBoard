package dev.jason.gboardpatches.extension.textshortcuts;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardNewSettingsHighlight;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSheet;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Samsung Keyboard-style Text Shortcuts management screen.
 */
public final class GboardTextShortcutsSettingsFeature
        implements GboardPatchesSettingsContract.Feature {

    private final Context context;

    /** Current inline search query; empty means show every shortcut. */
    private String query = "";

    public GboardTextShortcutsSettingsFeature(Context context) {
        this.context = context;
    }

    @Override
    public String getEntryTitle() {
        return text(context, R.string.gboard_text_shortcuts_title);
    }

    @Override
    public String getEntrySummary() {
        int count = GboardTextShortcutsSettings.readEntries(context).size();
        if (count > 0) {
            return text(context, R.string.gboard_text_shortcuts_summary) + " (" + count + ")";
        }
        return text(context, R.string.gboard_text_shortcuts_summary);
    }

    @Override
    public int getEntryIcon() {
        return GboardPatchesIcons.TAG;
    }

    @Override
    public String getEntryTone() {
        return "indigo";
    }

    @Override
    public void onVisible(GboardPatchesSettingsContract.FeatureHost host) {
        if (GboardTextShortcutsRuntime.consumePendingQuickAddDialog()) {
            showEditorDialog(host, null);
        }
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_TEXT_SHORTCUTS);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context ctx = host.getContext();
        GboardNewSettingsHighlight.markItemViewed(ctx, GboardNewSettingsHighlight.ITEM_TEXT_SHORTCUTS);

        boolean enabled = GboardTextShortcutsSettings.isEnabled(ctx);
        int mode = GboardTextShortcutsSettings.getExpansionMode(ctx);
        List<GboardTextShortcutsSettings.Entry> entries = GboardTextShortcutsSettings.readEntries(ctx);

        List<GboardPatchesSettingsContract.Row> controlRows = new ArrayList<>();
        controlRows.add(new GboardPatchesSettingsContract.SwitchRow(
                text(ctx, R.string.gboard_text_shortcuts_enable_title),
                text(ctx, R.string.gboard_text_shortcuts_enable_summary),
                true,
                enabled,
                checked -> {
                    GboardNewSettingsHighlight.markItemViewed(ctx, GboardNewSettingsHighlight.ITEM_TEXT_SHORTCUTS);
                    GboardTextShortcutsSettings.setEnabled(ctx, checked);
                    GboardPatchesSettingsContract.refresh(host);
                }));
        controlRows.add(new GboardPatchesSettingsContract.CommandRow(
                text(ctx, R.string.gboard_text_shortcuts_mode_title),
                modeLabel(ctx, mode),
                enabled,
                () -> showModeDialog(host, mode)));
        controlRows.add(new GboardPatchesSettingsContract.SwitchRow(
                text(ctx, R.string.gboard_text_shortcuts_auto_pair_title),
                text(ctx, R.string.gboard_text_shortcuts_auto_pair_summary),
                true,
                GboardTextShortcutsSettings.isAutoPairEnabled(ctx),
                checked -> {
                    GboardTextShortcutsSettings.setAutoPairEnabled(ctx, checked);
                    GboardPatchesSettingsContract.refresh(host);
                }));
        controlRows.add(new GboardPatchesSettingsContract.SwitchRow(
                text(ctx, R.string.gboard_text_shortcuts_auto_space_immediate_title),
                text(ctx, R.string.gboard_text_shortcuts_auto_space_immediate_summary),
                true,
                GboardTextShortcutsSettings.isAutoSpaceImmediateEnabled(ctx),
                checked -> {
                    GboardTextShortcutsSettings.setAutoSpaceImmediateEnabled(ctx, checked);
                    GboardPatchesSettingsContract.refresh(host);
                }));
        controlRows.add(new GboardPatchesSettingsContract.CommandRow(
                text(ctx, R.string.gboard_text_shortcuts_add_title),
                text(ctx, R.string.gboard_text_shortcuts_add_summary),
                true,
                () -> showEditorDialog(host, null)));
        controlRows.add(new GboardPatchesSettingsContract.CommandRow(
                text(ctx, R.string.gboard_text_shortcuts_bulk_title),
                text(ctx, R.string.gboard_text_shortcuts_bulk_summary),
                true,
                () -> showBulkEditorDialog(host)));
        if (GboardTextShortcutsSettings.hasBulkSnapshot(ctx)) {
            controlRows.add(new GboardPatchesSettingsContract.DangerRow(
                    text(ctx, R.string.gboard_text_shortcuts_bulk_undo),
                    text(ctx, R.string.gboard_text_shortcuts_bulk_undo_summary),
                    true,
                    () -> {
                        if (GboardTextShortcutsSettings.restoreBulkSnapshot(ctx)) {
                            GboardPatchesSettingsContract.showMessage(host,
                                    text(ctx, R.string.gboard_text_shortcuts_bulk_restored));
                            GboardPatchesSettingsContract.refresh(host);
                        }
                    },
                    text(ctx, R.string.gboard_text_shortcuts_bulk_undo_confirm_title),
                    text(ctx, R.string.gboard_text_shortcuts_bulk_undo_confirm_message)));
        }

        List<GboardPatchesSettingsContract.Row> entryRows = new ArrayList<>();
        GboardPatchesSettingsContract.SearchRow searchRow =
                new GboardPatchesSettingsContract.SearchRow(
                        text(ctx, R.string.gboard_text_shortcuts_search_title),
                        query.isEmpty()
                                ? text(ctx, R.string.gboard_text_shortcuts_search_hint)
                                : query,
                        () -> GboardPatchesSettingsContract.showTextInputDialog(
                                host,
                                text(ctx, R.string.gboard_text_shortcuts_search_title),
                                text(ctx, R.string.gboard_text_shortcuts_search_hint),
                                query,
                                value -> {
                                    query = value == null ? "" : value.trim();
                                    GboardPatchesSettingsContract.refresh(host);
                                }));
        searchRow.setDecoration(new GboardPatchesSettingsContract.RowDecoration()
                .leadingIcon(GboardPatchesIcons.SEARCH, "teal"));
        entryRows.add(searchRow);

        String needle = query.toLowerCase(java.util.Locale.ROOT);
        int matched = 0;
        if (entries.isEmpty()) {
            entryRows.add(new GboardPatchesSettingsContract.InfoRow(
                    text(ctx, R.string.gboard_text_shortcuts_empty_title),
                    text(ctx, R.string.gboard_text_shortcuts_empty_summary),
                    false));
        } else {
            for (GboardTextShortcutsSettings.Entry entry : entries) {
                if (!needle.isEmpty() && !matchesQuery(entry, needle)) {
                    continue;
                }
                matched++;
                String preview = formatPhrasePreview(entry.phrase);
                entryRows.add(new GboardPatchesSettingsContract.CommandRow(
                        entryLabel(entry),
                        preview,
                        true,
                        () -> showEditorDialog(host, entry)));
            }
            if (matched == 0) {
                entryRows.add(new GboardPatchesSettingsContract.InfoRow(
                        text(ctx, R.string.gboard_text_shortcuts_search_no_results) + " \"" + query + "\"",
                        null,
                        false));
            }
        }

        List<GboardPatchesSettingsContract.Section> sections = new ArrayList<>();
        sections.add(new GboardPatchesSettingsContract.Section(
                text(ctx, R.string.gboard_text_shortcuts_title),
                null,
                GboardPatchesSettingsContract.SectionStyle.DEFAULT,
                controlRows));
        String listHeader = text(ctx, R.string.gboard_text_shortcuts_list_section)
                + (entries.isEmpty() ? "" : needle.isEmpty()
                        ? " (" + entries.size() + ")"
                        : " (" + matched + "/" + entries.size() + ")");
        sections.add(new GboardPatchesSettingsContract.Section(
                listHeader,
                null,
                GboardPatchesSettingsContract.SectionStyle.DEFAULT,
                entryRows));

        return new GboardPatchesSettingsContract.Screen(
                text(ctx, R.string.gboard_text_shortcuts_title),
                text(ctx, R.string.gboard_patches_header_badge),
                text(ctx, R.string.gboard_text_shortcuts_title),
                text(ctx, R.string.gboard_text_shortcuts_summary),
                Collections.emptyList(),
                sections);
    }

    /** Case-insensitive substring match over the trigger and the replacement phrase. */
    private static boolean matchesQuery(GboardTextShortcutsSettings.Entry entry, String needle) {
        if (needle == null || needle.isEmpty()) {
            return true;
        }
        String shortcut = entry.shortcut == null ? "" : entry.shortcut.toLowerCase(java.util.Locale.ROOT);
        String phrase = entry.phrase == null ? "" : entry.phrase.toLowerCase(java.util.Locale.ROOT);
        return shortcut.contains(needle) || phrase.contains(needle);
    }

    private static void showModeDialog(GboardPatchesSettingsContract.FeatureHost host, int currentMode) {
        Context ctx = host.getContext();
        String[] labels = new String[] {
                text(ctx, R.string.gboard_text_shortcuts_mode_suggestion),
                text(ctx, R.string.gboard_text_shortcuts_mode_auto_space),
                text(ctx, R.string.gboard_text_shortcuts_mode_both)
        };
        String[] values = new String[] {"0", "1", "2"};
        GboardPatchesSettingsContract.showChoiceDialog(
                host,
                text(ctx, R.string.gboard_text_shortcuts_mode_title),
                labels,
                values,
                String.valueOf(currentMode),
                null,
                null,
                chosen -> {
                    try {
                        GboardTextShortcutsSettings.setExpansionMode(ctx, Integer.parseInt(chosen));
                        GboardPatchesSettingsContract.refresh(host);
                    } catch (Throwable ignored) {
                    }
                });
    }

    private static String modeLabel(Context ctx, int mode) {
        if (mode == GboardTextShortcutsSettings.MODE_AUTO_SPACE) {
            return text(ctx, R.string.gboard_text_shortcuts_mode_auto_space);
        }
        if (mode == GboardTextShortcutsSettings.MODE_BOTH) {
            return text(ctx, R.string.gboard_text_shortcuts_mode_both);
        }
        return text(ctx, R.string.gboard_text_shortcuts_mode_suggestion);
    }

    private static void showEditorDialog(
            GboardPatchesSettingsContract.FeatureHost host,
            GboardTextShortcutsSettings.Entry existing) {
        Context ctx = host.getContext();
        GboardPatchesSettingsContract.showManagedDialog(host, onDismiss -> {
            GboardPatchesSheet.Palette palette = GboardPatchesSheet.Palette.forContext(ctx);
            Dialog dialog = GboardPatchesSheet.createDialog(ctx);
            LinearLayout sheet = GboardPatchesSheet.createContainer(ctx, palette);
            sheet.addView(GboardPatchesSheet.createHandle(ctx, palette, 8));
            sheet.addView(GboardPatchesSheet.createTitle(ctx, palette, existing == null
                    ? text(ctx, R.string.gboard_text_shortcuts_add_title)
                    : text(ctx, R.string.gboard_text_shortcuts_edit_title)));

            LinearLayout content = new LinearLayout(ctx);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(ctx, 24), 0, dp(ctx, 24), dp(ctx, 8));

            content.addView(GboardPatchesSheet.createLabel(
                    ctx, palette, text(ctx, R.string.gboard_text_shortcuts_field_shortcut)));
            EditText shortcutInput = GboardPatchesSheet.createInput(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_field_shortcut_hint), false);
            if (existing != null) {
                shortcutInput.setText(existing.shortcut);
                shortcutInput.setSelection(existing.shortcut.length());
            }
            content.addView(shortcutInput, matchWidth());

            TextView phraseLabel = GboardPatchesSheet.createLabel(
                    ctx, palette, text(ctx, R.string.gboard_text_shortcuts_field_phrase));
            LinearLayout.LayoutParams phraseLabelLp = matchWidth();
            phraseLabelLp.topMargin = dp(ctx, 14);
            content.addView(phraseLabel, phraseLabelLp);
            EditText phraseInput = GboardPatchesSheet.createInput(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_field_phrase_hint), true);
            if (existing != null) {
                phraseInput.setText(existing.phrase);
            }
            content.addView(phraseInput, matchWidth());

            LinearLayout switchList = new LinearLayout(ctx);
            switchList.setOrientation(LinearLayout.VERTICAL);
            switchList.setPadding(0, dp(ctx, 8), 0, 0);
            final boolean[] regexState = new boolean[] {existing != null && existing.isRegex};
            final boolean[] immediateState =
                    new boolean[] {existing != null && existing.expandImmediately};
            final boolean[] enabledState = new boolean[] {existing == null || existing.enabled};
            switchList.addView(GboardPatchesSheet.createSwitchRow(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_field_regex),
                    null,
                    regexState[0],
                    (button, checked) -> regexState[0] = checked), matchWidth());
            switchList.addView(GboardPatchesSheet.createSwitchRow(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_field_immediate),
                    null,
                    immediateState[0],
                    (button, checked) -> immediateState[0] = checked), matchWidth());
            switchList.addView(GboardPatchesSheet.createSwitchRow(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_field_enabled),
                    null,
                    enabledState[0],
                    (button, checked) -> enabledState[0] = checked), matchWidth());
            content.addView(switchList, matchWidth());

            LinearLayout pasteRow = GboardPatchesSheet.createButtonRow(ctx);
            pasteRow.setGravity(Gravity.END);
            pasteRow.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_from_clipboard),
                    palette.accent,
                    () -> {
                        try {
                            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(
                                    Context.CLIPBOARD_SERVICE);
                            if (cm != null && cm.hasPrimaryClip()
                                    && cm.getPrimaryClip() != null
                                    && cm.getPrimaryClip().getItemCount() > 0) {
                                CharSequence clip = cm.getPrimaryClip()
                                        .getItemAt(0).coerceToText(ctx);
                                if (clip != null && clip.length() > 0) {
                                    phraseInput.setText(clip);
                                    phraseInput.setSelection(clip.length());
                                }
                            }
                        } catch (Throwable ignored) {
                        }
                    }));
            content.addView(pasteRow, matchWidth());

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
                    text(ctx, R.string.gboard_text_shortcuts_save), null);
            saveButton.setOnClickListener(view -> {
                String shortcut = shortcutInput.getText() == null
                        ? ""
                        : shortcutInput.getText().toString().trim();
                String phrase = phraseInput.getText() == null
                        ? ""
                        : phraseInput.getText().toString();
                GboardTextShortcutsSettings.Entry updated = new GboardTextShortcutsSettings.Entry(
                        shortcut, phrase,
                        regexState[0],
                        enabledState[0],
                        immediateState[0]);
                if (!GboardTextShortcutsSettings.isValidEntry(updated)) {
                    status.setText(text(ctx, R.string.gboard_text_shortcuts_invalid));
                    status.setVisibility(TextView.VISIBLE);
                    return;
                }
                GboardTextShortcutsSettings.saveEntry(ctx, existing, updated);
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
                        text(ctx, R.string.gboard_text_shortcuts_delete),
                        palette.danger,
                        () -> {
                            GboardTextShortcutsSettings.deleteEntry(ctx, existing);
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
            shortcutInput.requestFocus();
            return true;
        });
    }

    private static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static void showBulkEditorDialog(GboardPatchesSettingsContract.FeatureHost host) {
        Context ctx = host.getContext();
        List<GboardTextShortcutsSettings.Entry> existing = GboardTextShortcutsSettings.readEntries(ctx);
        GboardPatchesSettingsContract.showManagedDialog(host, onDismiss -> {
            GboardPatchesSheet.Palette palette = GboardPatchesSheet.Palette.forContext(ctx);
            Dialog dialog = GboardPatchesSheet.createDialog(ctx);
            LinearLayout sheet = GboardPatchesSheet.createContainer(ctx, palette);
            sheet.addView(GboardPatchesSheet.createHandle(ctx, palette, 8));
            sheet.addView(GboardPatchesSheet.createTitle(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_title)));

            LinearLayout content = new LinearLayout(ctx);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(ctx, 24), 0, dp(ctx, 24), dp(ctx, 4));
            content.addView(GboardPatchesSheet.createBodyText(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_hint)), matchWidth());

            EditText editor = GboardPatchesSheet.createInput(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_hint), true);
            editor.setTypeface(Typeface.MONOSPACE);
            editor.setText(GboardTextShortcutsBulk.format(existing));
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

            LinearLayout utilities = GboardPatchesSheet.createButtonRow(ctx);
            utilities.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_import),
                    palette.accent,
                    () -> GboardPatchesSettingsContract.openTextDocument(
                            host, new String[] {"text/plain"},
                            value -> {
                                if (value != null) {
                                    editor.setText(value);
                                    editor.setSelection(value.length());
                                }
                            })), new LinearLayout.LayoutParams(
                                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            utilities.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_export),
                    palette.accent,
                    () -> GboardPatchesSettingsContract.createTextDocument(
                            host, "text-shortcuts.txt", "text/plain",
                            editor.getText() == null ? "" : editor.getText().toString(),
                            () -> GboardPatchesSettingsContract.showMessage(
                                    host, text(ctx, R.string.gboard_text_shortcuts_bulk_exported)))),
                    new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            utilities.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_bulk_copy_all),
                    palette.accent,
                    () -> {
                        copyBulkText(ctx,
                                editor.getText() == null ? "" : editor.getText().toString());
                        GboardPatchesSettingsContract.showMessage(
                                host, text(ctx, R.string.gboard_text_shortcuts_bulk_copied));
                    }), new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            foot.addView(utilities, matchWidth());

            TextView saveButton = GboardPatchesSheet.createPrimaryButton(ctx, palette,
                    text(ctx, R.string.gboard_text_shortcuts_save), null);
            saveButton.setOnClickListener(view -> {
                GboardTextShortcutsBulk.ParseResult result =
                        GboardTextShortcutsBulk.parse(
                                editor.getText() == null ? "" : editor.getText().toString());
                if (result.hasProblems()) {
                    StringBuilder message = new StringBuilder();
                    for (GboardTextShortcutsBulk.Problem problem : result.problems) {
                        if (message.length() > 0) {
                            message.append('\n');
                        }
                        message.append(GboardSettingsText.format(ctx,
                                R.string.gboard_text_shortcuts_bulk_problem,
                                problem.line, problem.message));
                    }
                    status.setText(message);
                    status.setVisibility(TextView.VISIBLE);
                    return;
                }
                GboardTextShortcutsBulk.Diff diff =
                        GboardTextShortcutsBulk.diff(existing, result.entries);
                if (!GboardTextShortcutsSettings.saveAllEntries(ctx, result.entries)) {
                    status.setText(text(ctx, R.string.gboard_text_shortcuts_invalid));
                    status.setVisibility(TextView.VISIBLE);
                    return;
                }
                dialog.dismiss();
                GboardPatchesSettingsContract.showMessage(host, GboardSettingsText.format(ctx,
                        R.string.gboard_text_shortcuts_bulk_saved,
                        diff.added.size(), diff.updated.size(), diff.deleted.size()));
                GboardPatchesSettingsContract.refresh(host);
            });
            LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 48));
            saveLp.topMargin = dp(ctx, 6);
            foot.addView(saveButton, saveLp);

            LinearLayout cancelRow = GboardPatchesSheet.createButtonRow(ctx);
            cancelRow.setGravity(Gravity.CENTER);
            cancelRow.addView(GboardPatchesSheet.createTextButton(ctx, palette,
                    text(ctx, R.string.gboard_patches_dialog_cancel),
                    palette.textSecondary,
                    dialog::dismiss), new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT));
            foot.addView(cancelRow, matchWidth());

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
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            dialog.show();
            return true;
        });
    }

    private static void copyBulkText(Context ctx, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) {
                return;
            }
            ClipData clip = ClipData.newPlainText("Text shortcuts", text);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                android.os.PersistableBundle extras = new android.os.PersistableBundle();
                extras.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true);
                clip.getDescription().setExtras(extras);
            }
            cm.setPrimaryClip(clip);
        } catch (Throwable ignored) {
        }
    }

    private static String entryLabel(GboardTextShortcutsSettings.Entry entry) {
        String trigger = entry.isRegex ? "regex: " + entry.shortcut : entry.shortcut;
        return entry.enabled ? trigger : trigger + " (off)";
    }

    private static String formatPhrasePreview(String phrase) {
        if (phrase == null) {
            return "";
        }
        String single = phrase.replace('\n', ' ').trim();
        return single.length() > 90 ? single.substring(0, 89) + "…" : single;
    }

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static String text(Context context, int resId) {
        return GboardSettingsText.get(context, resId);
    }
}
