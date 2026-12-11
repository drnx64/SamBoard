package dev.jason.gboardpatches.extension.calculator;

import android.content.Context;
import android.content.SharedPreferences;

/** Local angle-mode preference shared with the patched-APK settings file. */
final class GboardCalculatorPreferences {
    private static final String PREF_FILE = "gboard_patches_settings";
    private static final String PREF_KEY_ANGLE_MODE = "pref_simple_calculator_angle_mode";

    private GboardCalculatorPreferences() {
    }

    static GboardCalculatorEngine.AngleMode readAngleMode(Context context) {
        if (context == null) {
            return GboardCalculatorEngine.AngleMode.DEGREES;
        }
        try {
            Context lookup = context.getApplicationContext();
            if (lookup == null) {
                lookup = context;
            }
            SharedPreferences preferences = lookup.getSharedPreferences(
                    PREF_FILE, Context.MODE_PRIVATE);
            Object raw = preferences.getAll().get(PREF_KEY_ANGLE_MODE);
            if (raw instanceof String value
                    && "radians".equalsIgnoreCase(value)) {
                return GboardCalculatorEngine.AngleMode.RADIANS;
            }
        } catch (Throwable ignored) {
        }
        return GboardCalculatorEngine.AngleMode.DEGREES;
    }

    static void writeAngleMode(Context context, GboardCalculatorEngine.AngleMode mode) {
        if (context == null) {
            return;
        }
        try {
            Context lookup = context.getApplicationContext();
            if (lookup == null) {
                lookup = context;
            }
            lookup.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                    .edit()
                    .putString(PREF_KEY_ANGLE_MODE,
                            mode == GboardCalculatorEngine.AngleMode.RADIANS
                                    ? "radians" : "degrees")
                    .apply();
        } catch (Throwable ignored) {
        }
    }
}
