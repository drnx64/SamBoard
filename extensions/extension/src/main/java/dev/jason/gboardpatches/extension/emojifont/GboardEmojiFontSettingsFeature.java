package dev.jason.gboardpatches.extension.emojifont;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesIcons;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

/**
 * Settings screen for the custom emoji font: shows the active import, imports a
 * font file through the system document picker, and resets to the phone font.
 */
public final class GboardEmojiFontSettingsFeature
        implements GboardPatchesSettingsContract.Feature {

    private static final String[] FONT_MIME_TYPES = {
            "font/ttf",
            "font/otf",
            "application/x-font-ttf",
            "application/octet-stream",
            "*/*",
    };

    private final Context context;

    public GboardEmojiFontSettingsFeature(Context context) {
        this.context = context;
    }

    @Override
    public String getEntryTitle() {
        return text(context, R.string.gboard_patches_emoji_font_title);
    }

    @Override
    public String getEntrySummary() {
        return text(context, R.string.gboard_patches_emoji_font_summary);
    }

    @Override
    public int getEntryIcon() {
        return GboardPatchesIcons.SPARKLE;
    }

    @Override
    public String getEntryTone() {
        return "amber";
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_CUSTOM_EMOJI_FONT);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        Context ctx = host.getContext();

        boolean active = GboardEmojiFontRuntime.isActive(ctx);
        String fontName = GboardEmojiFontRuntime.activeFontName(ctx);
        long fontSize = GboardEmojiFontRuntime.activeFontSize(ctx);
        String statusSummary = active
                ? String.format(Locale.US, "%s (%s)", fontName, formatSize(fontSize))
                : text(ctx, R.string.gboard_patches_emoji_font_status_none);

        GboardPatchesSettingsContract.Row statusRow =
                new GboardPatchesSettingsContract.InfoRow(
                        text(ctx, R.string.gboard_patches_emoji_font_status_title),
                        statusSummary,
                        true);

        GboardPatchesSettingsContract.Row importRow =
                new GboardPatchesSettingsContract.ActionRow(
                        text(ctx, R.string.gboard_patches_emoji_font_import_title),
                        text(ctx, R.string.gboard_patches_emoji_font_import_summary),
                        true,
                        () -> GboardPatchesSettingsContract.openBinaryDocument(
                                host,
                                FONT_MIME_TYPES,
                                GboardEmojiFontRuntime.MAX_FONT_BYTES,
                                doc -> {
                                    GboardEmojiFontRuntime.ImportResult result =
                                            GboardEmojiFontRuntime.importFont(
                                                    ctx, doc.getDisplayName(), doc.getData());
                                    GboardPatchesSettingsContract.showMessage(host,
                                            text(ctx, messageIdFor(result)));
                                    GboardPatchesSettingsContract.refresh(host);
                                }));

        List<GboardPatchesSettingsContract.Row> rows = new ArrayList<>();
        rows.add(statusRow);
        rows.add(importRow);
        if (active) {
            rows.add(new GboardPatchesSettingsContract.DangerRow(
                    text(ctx, R.string.gboard_patches_emoji_font_reset_title),
                    text(ctx, R.string.gboard_patches_emoji_font_reset_summary),
                    true,
                    () -> {
                        GboardEmojiFontRuntime.resetFont(ctx);
                        GboardPatchesSettingsContract.refresh(host);
                    },
                    text(ctx, R.string.gboard_patches_emoji_font_reset_confirm_title),
                    text(ctx, R.string.gboard_patches_emoji_font_reset_confirm_message)));
        }
        rows.add(new GboardPatchesSettingsContract.InfoRow(
                text(ctx, R.string.gboard_patches_emoji_font_scope), null, true));

        return new GboardPatchesSettingsContract.Screen(
                text(ctx, R.string.gboard_patches_emoji_font_title),
                text(ctx, R.string.gboard_patches_header_badge),
                text(ctx, R.string.gboard_patches_emoji_font_title),
                text(ctx, R.string.gboard_patches_emoji_font_summary),
                Collections.emptyList(),
                Collections.singletonList(
                        new GboardPatchesSettingsContract.Section(
                                text(ctx, R.string.gboard_patches_emoji_font_title),
                                rows)));
    }

    private int messageIdFor(GboardEmojiFontRuntime.ImportResult result) {
        switch (result) {
            case SUCCESS:
                return R.string.gboard_patches_emoji_font_import_done;
            case TOO_LARGE:
                return R.string.gboard_patches_emoji_font_import_failed_size;
            case NOT_EMOJI_FONT:
                return R.string.gboard_patches_emoji_font_import_failed_coverage;
            case LOAD_FAILED:
                return R.string.gboard_patches_emoji_font_import_failed_read;
            case INVALID_FONT:
            default:
                return R.string.gboard_patches_emoji_font_import_failed_invalid;
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 0) {
            return "";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%d KB", Math.max(1, bytes / 1024));
        }
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String text(Context context, int resId) {
        return GboardSettingsText.get(context, resId);
    }
}
