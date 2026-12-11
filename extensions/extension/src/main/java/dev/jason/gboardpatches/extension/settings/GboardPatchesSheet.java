package dev.jason.gboardpatches.extension.settings;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Shared bottom-sheet construction used by feature dialogs so custom modals match the
 * main settings screen: drag handle, rounded surface, material switches, and filled actions.
 */
public final class GboardPatchesSheet {
    private static final int SURFACE_RADIUS_DP = 28;
    private static final int HANDLE_WIDTH_DP = 32;
    private static final int HANDLE_HEIGHT_DP = 4;

    private GboardPatchesSheet() {
    }

    public static final class Palette {
        public final boolean nightMode;
        public final int surface;
        public final int surfaceAlt;
        public final int surfaceStroke;
        public final int textPrimary;
        public final int textSecondary;
        public final int textTertiary;
        public final int accent;
        public final int onAccent;
        public final int danger;

        private Palette(boolean nightMode) {
            this.nightMode = nightMode;
            surface = pick("#FFFFFFFF", "#FF1D2126");
            surfaceAlt = pick("#FFE3E7EE", "#FF2A2E34");
            surfaceStroke = pick("#1F44474E", "#1FE2E2E6");
            textPrimary = pick("#FF191C20", "#FFE2E2E6");
            textSecondary = pick("#FF44474E", "#FFC4C6D0");
            textTertiary = pick("#FF74777F", "#FF8E9099");
            accent = pick("#FF0B57D0", "#FFA8C7FA");
            onAccent = pick("#FFFFFFFF", "#FF062E6F");
            danger = pick("#FFB3261E", "#FFF2B8B5");
        }

        public static Palette forContext(Context context) {
            Configuration configuration = context == null
                    ? null
                    : context.getResources().getConfiguration();
            boolean nightMode = configuration != null
                    && (configuration.uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            return new Palette(nightMode);
        }

        private int pick(String light, String dark) {
            return Color.parseColor(nightMode ? dark : light);
        }
    }

    public static Dialog createDialog(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setDimAmount(0.36f);
            window.setWindowAnimations(android.R.style.Animation_InputMethod);
        }
        dialog.setOnShowListener(ignored -> matchWindow(dialog));
        return dialog;
    }

    public static LinearLayout createContainer(Context context, Palette palette) {
        LinearLayout sheet = new LinearLayout(context);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(palette.surface);
        float radius = dp(context, SURFACE_RADIUS_DP);
        background.setCornerRadii(new float[] {
                radius, radius, radius, radius, 0f, 0f, 0f, 0f });
        sheet.setBackground(background);
        sheet.setPadding(0, 0, 0, dp(context, 20));
        return sheet;
    }

    public static View createHandle(Context context, Palette palette, int bottomMarginDp) {
        View handle = new View(context);
        GradientDrawable background = new GradientDrawable();
        background.setColor(palette.textTertiary);
        background.setCornerRadius(dp(context, HANDLE_HEIGHT_DP / 2));
        handle.setBackground(background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dp(context, HANDLE_WIDTH_DP), dp(context, HANDLE_HEIGHT_DP));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(context, 10);
        params.bottomMargin = dp(context, bottomMarginDp);
        handle.setLayoutParams(params);
        return handle;
    }

    public static TextView createTitle(Context context, Palette palette, String title) {
        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        titleView.setTypeface(mediumTypeface());
        titleView.setTextColor(palette.textPrimary);
        titleView.setPadding(dp(context, 24), 0, dp(context, 24), dp(context, 12));
        return titleView;
    }

    public static TextView createLabel(Context context, Palette palette, String label) {
        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        labelView.setTypeface(mediumTypeface());
        labelView.setTextColor(palette.textSecondary);
        labelView.setPadding(dp(context, 2), 0, dp(context, 2), dp(context, 7));
        return labelView;
    }

    public static TextView createBodyText(Context context, Palette palette, String text) {
        TextView body = new TextView(context);
        body.setText(text);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        body.setTextColor(palette.textSecondary);
        body.setLineSpacing(dp(context, 2), 1f);
        return body;
    }

    public static EditText createInput(Context context, Palette palette, String hint,
            boolean multiline) {
        EditText input = new EditText(context);
        input.setHint(hint);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        input.setTextColor(palette.textPrimary);
        input.setHintTextColor(palette.textTertiary);
        input.setBackground(roundedBackground(context, palette.surfaceAlt,
                dp(context, 16), dp(context, 1), palette.surfaceStroke));
        input.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
        int inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        if (multiline) {
            inputType |= InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
            input.setSingleLine(false);
            input.setMinLines(3);
            input.setMaxLines(8);
            input.setGravity(Gravity.TOP | Gravity.START);
        } else {
            input.setSingleLine(true);
        }
        input.setInputType(inputType);
        if (!multiline) {
            input.setMinHeight(dp(context, 52));
        }
        return input;
    }

    public static LinearLayout createSwitchRow(Context context, Palette palette,
            String title, String summary, boolean checked,
            CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
        row.setMinimumHeight(dp(context, 56));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ripple(context, palette, dp(context, 16), null));

        LinearLayout textColumn = new LinearLayout(context);
        textColumn.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        titleView.setTextColor(palette.textPrimary);
        textColumn.addView(titleView);

        if (summary != null && !summary.isEmpty()) {
            TextView summaryView = new TextView(context);
            summaryView.setText(summary);
            summaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            summaryView.setTextColor(palette.textSecondary);
            summaryView.setPadding(0, dp(context, 2), 0, 0);
            textColumn.addView(summaryView);
        }

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.rightMargin = dp(context, 12);
        row.addView(textColumn, textParams);

        Switch switchView = new Switch(context);
        applySwitchStyle(context, palette, switchView);
        switchView.setChecked(checked);
        switchView.setOnCheckedChangeListener(listener);
        row.addView(switchView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(view -> switchView.toggle());
        return row;
    }

    public static TextView createPrimaryButton(Context context, Palette palette,
            String label, Runnable action) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        button.setTypeface(mediumTypeface());
        button.setTextColor(palette.onAccent);
        button.setClickable(true);
        button.setFocusable(true);
        button.setBackground(ripple(context, palette, dp(context, 24),
                roundedColor(context, palette.accent, dp(context, 24))));
        button.setOnClickListener(view -> {
            if (action != null) {
                action.run();
            }
        });
        return button;
    }

    public static TextView createTextButton(Context context, Palette palette,
            String label, int color, Runnable action) {
        TextView button = new TextView(context);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        button.setTypeface(mediumTypeface());
        button.setTextColor(color);
        button.setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10));
        button.setClickable(true);
        button.setFocusable(true);
        button.setBackground(ripple(context, palette, dp(context, 20), null));
        button.setOnClickListener(view -> {
            if (action != null) {
                action.run();
            }
        });
        return button;
    }

    public static LinearLayout createButtonRow(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    public static ScrollView createCappedScrollView(Context context, View content,
            float maxScreenFraction) {
        int maxHeight = Math.round(
                context.getResources().getDisplayMetrics().heightPixels * maxScreenFraction);
        ScrollView scrollView = new ScrollView(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            }
        };
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scrollView;
    }

    public static void matchWindow(Dialog dialog) {
        Window window = dialog == null ? null : dialog.getWindow();
        if (window == null) {
            return;
        }
        boolean bottomSheet =
                (window.getAttributes().gravity & Gravity.BOTTOM) == Gravity.BOTTOM;
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                bottomSheet
                        ? ViewGroup.LayoutParams.WRAP_CONTENT
                        : ViewGroup.LayoutParams.MATCH_PARENT);
    }

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static Typeface mediumTypeface() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    private static void applySwitchStyle(Context context, Palette palette, Switch switchView) {
        float density = context.getResources().getDisplayMetrics().density;
        switchView.setShowText(false);
        switchView.setSwitchMinWidth(dp(context, GboardPatchesSwitchDrawables.TRACK_WIDTH_DP));
        switchView.setThumbDrawable(new GboardPatchesSwitchDrawables.ThumbDrawable(
                density, switchColors(palette)));
        switchView.setTrackDrawable(new GboardPatchesSwitchDrawables.TrackDrawable(
                density, switchColors(palette)));
        switchView.setBackground(null);
    }

    private static GboardPatchesSwitchDrawables.Colors switchColors(Palette palette) {
        return new GboardPatchesSwitchDrawables.Colors(
                palette.accent,
                GboardPatchesSwitchDrawables.blend(
                        palette.surface, palette.textSecondary, 0.18f),
                palette.textSecondary,
                palette.onAccent,
                palette.textSecondary,
                palette.accent);
    }

    private static Drawable ripple(Context context, Palette palette, int radiusPx,
            Drawable content) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(
                ColorStateList.valueOf(blendAlpha(palette.accent, 0.14f)),
                content,
                mask);
    }

    public static GradientDrawable roundedBackground(Context context, int color,
            int radiusPx, int strokePx, int strokeColor) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            background.setStroke(strokePx, strokeColor);
        }
        return background;
    }

    private static GradientDrawable roundedColor(Context context, int color, int radiusPx) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radiusPx);
        return background;
    }

    private static int blendAlpha(int color, float alphaFraction) {
        int alpha = Math.round(Color.alpha(color) * alphaFraction);
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
