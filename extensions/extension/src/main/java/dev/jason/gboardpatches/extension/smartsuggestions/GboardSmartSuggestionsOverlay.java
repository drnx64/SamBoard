package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Owns Smart Suggestions placement and rendering: a horizontally scrollable pill row
 * pinned to the top of the keyboard panel, the same host the Simple Calculator overlay
 * uses so the two never fight over the input view.
 */
final class GboardSmartSuggestionsOverlay {
    static final String OVERLAY_TAG = "gboard-patches-smart-suggestions";

    /**
     * The calculator overlay ships in the feature-scoped extension, so its tag is matched
     * by name to keep the two rows stacked instead of overlapping.
     */
    private static final String CALCULATOR_OVERLAY_TAG = "gboard-patches-calculator-suggestion";
    private static final int ROW_HEIGHT_DP = 40;
    private static final int CALCULATOR_ROW_OFFSET_DP = 48;

    private GboardSmartSuggestionsOverlay() {
    }

    interface OnChipClick {
        void onChipClick(GboardSmartSuggestionChip chip);
    }

    static Placement resolvePlacement(View inputView) {
        if (!(inputView instanceof FrameLayout host)) {
            return null;
        }
        int[] hostLocation = new int[2];
        host.getLocationOnScreen(hostLocation);
        int keyboardTop = findKeyboardPanelTop(
                host, host, hostLocation[1], Integer.MAX_VALUE, 0);
        if (keyboardTop == Integer.MAX_VALUE) {
            return null;
        }
        int topMargin = Math.max(0, keyboardTop - hostLocation[1] + dp(host.getContext(), 4));
        if (host.findViewWithTag(CALCULATOR_OVERLAY_TAG) != null) {
            topMargin += dp(host.getContext(), CALCULATOR_ROW_OFFSET_DP);
        }
        return new Placement(host, topMargin);
    }

    static Handle show(Placement placement, List<GboardSmartSuggestionChip> chips,
            OnChipClick listener) {
        if (placement == null || chips == null || chips.isEmpty()) {
            return null;
        }
        FrameLayout host = placement.host;
        Context context = host.getContext();
        Palette palette = Palette.from(context);

        HorizontalScrollView root = new HorizontalScrollView(context);
        root.setTag(OVERLAY_TAG);
        root.setFillViewport(true);
        root.setHorizontalScrollBarEnabled(false);
        root.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.setElevation(dp(context, 24));
        root.setBackground(rounded(palette.surface, dp(context, 20)));
        root.setContentDescription("Smart Suggestions");

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padding = dp(context, 8);
        row.setPadding(padding, 0, padding, 0);

        for (GboardSmartSuggestionChip chip : chips) {
            TextView pill = pill(context, palette, chip, listener);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            params.setMarginEnd(dp(context, 6));
            row.addView(pill, params);
        }
        root.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        Handle handle = new Handle(host, root, listener);
        removeFrom(host);
        int availableWidth = Math.max(dp(context, 240), host.getWidth() - dp(context, 96));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                availableWidth, dp(context, ROW_HEIGHT_DP));
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.topMargin = placement.topMargin;
        host.addView(root, params);
        root.bringToFront();
        return handle;
    }

    static void removeFrom(FrameLayout host) {
        if (host == null) {
            return;
        }
        for (int index = host.getChildCount() - 1; index >= 0; index--) {
            View child = host.getChildAt(index);
            if (child != null && OVERLAY_TAG.equals(child.getTag())) {
                host.removeViewAt(index);
            }
        }
    }

    private static TextView pill(Context context, Palette palette,
            GboardSmartSuggestionChip chip, OnChipClick listener) {
        TextView pill = new TextView(context);
        pill.setText(chip.getLabel());
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        pill.setTextColor(palette.primaryText);
        pill.setTypeface(Typeface.DEFAULT);
        pill.setSingleLine(true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        pill.setBackground(rounded(palette.pill, dp(context, 16)));
        pill.setClickable(true);
        pill.setFocusable(true);
        pill.setContentDescription(chip.getLabel());
        pill.setOnClickListener(clicked -> {
            if (listener != null) {
                listener.onChipClick(chip);
            }
        });
        return pill;
    }

    private static int findKeyboardPanelTop(FrameLayout host, View current,
            int hostScreenTop, int bestScreenTop, int depth) {
        if (current == null || depth > 16 || current.getVisibility() != View.VISIBLE
                || !current.isAttachedToWindow()) {
            return bestScreenTop;
        }
        if (current != host
                && current.getWidth() >= Math.round(host.getWidth() * 0.85f)
                && current.getHeight() >= dp(host.getContext(), 160)) {
            int[] location = new int[2];
            current.getLocationOnScreen(location);
            int hostBottom = hostScreenTop + host.getHeight();
            int minimumTop = hostScreenTop + host.getHeight() / 3;
            if (location[1] >= minimumTop
                    && location[1] + current.getHeight()
                    >= hostBottom - dp(host.getContext(), 48)) {
                bestScreenTop = Math.min(bestScreenTop, location[1]);
            }
        }
        if (current instanceof ViewGroup group) {
            for (int index = 0; index < group.getChildCount(); index++) {
                bestScreenTop = findKeyboardPanelTop(
                        host, group.getChildAt(index), hostScreenTop,
                        bestScreenTop, depth + 1);
            }
        }
        return bestScreenTop;
    }

    private static GradientDrawable rounded(int color, int radiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radiusPx);
        return background;
    }

    private static int dp(Context context, int value) {
        float density = context != null
                ? context.getResources().getDisplayMetrics().density : 1f;
        return Math.max(1, Math.round(value * density));
    }

    static final class Placement {
        private final FrameLayout host;
        private final int topMargin;

        private Placement(FrameLayout host, int topMargin) {
            this.host = host;
            this.topMargin = topMargin;
        }

        FrameLayout host() {
            return host;
        }
    }

    static final class Handle {
        private final FrameLayout host;
        private final View root;
        private final OnChipClick listener;

        private Handle(FrameLayout host, View root, OnChipClick listener) {
            this.host = host;
            this.root = root;
            this.listener = listener;
        }

        boolean isAttachedTo(FrameLayout expectedHost) {
            return host == expectedHost && root.getParent() == host;
        }

        void click(GboardSmartSuggestionChip chip) {
            if (listener != null) {
                listener.onChipClick(chip);
            }
        }

        void close() {
            if (root.getParent() instanceof ViewGroup parent) {
                parent.removeView(root);
            }
        }
    }

    private static final class Palette {
        private final int surface;
        private final int pill;
        private final int primaryText;

        private Palette(int surface, int pill, int primaryText) {
            this.surface = surface;
            this.pill = pill;
            this.primaryText = primaryText;
        }

        private static Palette from(Context context) {
            boolean dark = context != null && (context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return dark
                    ? new Palette(0xff303134, 0xff3c4043, Color.WHITE)
                    : new Palette(0xfff1f3f4, 0xffe8eaed, 0xff202124);
        }
    }
}
