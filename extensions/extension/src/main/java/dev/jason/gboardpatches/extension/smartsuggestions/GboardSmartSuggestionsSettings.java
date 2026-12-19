package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/** Prefs backing the Smart Suggestions screen and the detector toggles. */
public final class GboardSmartSuggestionsSettings {
    public static final String PREF_FILE = "gboard_smart_suggestions";
    public static final String PREF_KEY_ENABLED = "pref_smart_suggestions_enabled";
    public static final boolean DEFAULT_ENABLED = false;
    public static final String DETECTOR_PREFIX = "pref_smart_suggestions_detector_";
    public static final boolean DEFAULT_DETECTOR_ENABLED = true;

    /** Detectors that stay off until the user opts in; every other one defaults on. */
    private static final Map<String, Boolean> DETECTOR_DEFAULT_OVERRIDES = Map.of("otp", false);

    private GboardSmartSuggestionsSettings() {
    }

    /** Built-in default for a detector switch, before the user ever changes it. */
    public static boolean defaultDetectorEnabled(String detectorId) {
        Boolean override = detectorId != null
                ? DETECTOR_DEFAULT_OVERRIDES.get(detectorId)
                : null;
        return override != null ? override.booleanValue() : DEFAULT_DETECTOR_ENABLED;
    }

    public static boolean readEnabled(Context context) {
        if (context == null) {
            return false;
        }
        SharedPreferences preferences = GboardPatchesSettings.openPreferences(context, PREF_FILE);
        ensureDefault(preferences);
        return readEnabled(preferences);
    }

    static boolean readEnabled(SharedPreferences preferences) {
        if (preferences == null) {
            return false;
        }
        Object raw = preferences.getAll().get(PREF_KEY_ENABLED);
        if (raw instanceof Boolean value) {
            return value.booleanValue();
        }
        if (raw instanceof String value) {
            if ("true".equalsIgnoreCase(value)) {
                return true;
            }
            if ("false".equalsIgnoreCase(value)) {
                return false;
            }
        }
        return DEFAULT_ENABLED;
    }

    static void ensureDefault(SharedPreferences preferences) {
        if (preferences != null && !preferences.contains(PREF_KEY_ENABLED)) {
            preferences.edit().putBoolean(PREF_KEY_ENABLED, DEFAULT_ENABLED).commit();
        }
    }

    public static boolean writeEnabled(Context context, boolean enabled) {
        if (context == null) {
            return false;
        }
        SharedPreferences preferences = GboardPatchesSettings.openPreferences(context, PREF_FILE);
        if (preferences == null) {
            return false;
        }
        return preferences.edit()
                .putBoolean(PREF_KEY_ENABLED, enabled)
                .commit();
    }

    /** Per-detector switch; unknown or malformed ids fall back to the built-in default. */
    public static boolean readDetectorEnabled(Context context, String detectorId,
            boolean fallback) {
        if (context == null || !isDetectorId(detectorId)) {
            return fallback;
        }
        SharedPreferences preferences = GboardPatchesSettings.openPreferences(context, PREF_FILE);
        if (preferences == null) {
            return fallback;
        }
        Object raw = preferences.getAll().get(DETECTOR_PREFIX + detectorId);
        if (raw instanceof Boolean value) {
            return value.booleanValue();
        }
        if (raw instanceof String value) {
            if ("true".equalsIgnoreCase(value)) {
                return true;
            }
            if ("false".equalsIgnoreCase(value)) {
                return false;
            }
        }
        return fallback;
    }

    public static boolean writeDetectorEnabled(Context context, String detectorId,
            boolean enabled) {
        if (context == null || !isDetectorId(detectorId)) {
            return false;
        }
        SharedPreferences preferences = GboardPatchesSettings.openPreferences(context, PREF_FILE);
        if (preferences == null) {
            return false;
        }
        return preferences.edit()
                .putBoolean(DETECTOR_PREFIX + detectorId, enabled)
                .commit();
    }

    private static boolean isDetectorId(String detectorId) {
        if (detectorId == null || detectorId.isEmpty() || detectorId.length() > 64) {
            return false;
        }
        for (int index = 0; index < detectorId.length(); index++) {
            char character = detectorId.charAt(index);
            boolean allowed = character == '_' ||
                    (character >= 'a' && character <= 'z') ||
                    (character >= '0' && character <= '9');
            if (!allowed) {
                return false;
            }
        }
        return true;
    }
}
