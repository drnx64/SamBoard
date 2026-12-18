package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.view.View;

/**
 * Patched-APK adapter between the input session lifecycle delegates and the Smart
 * Suggestions runtime. The three entry points below are the exact ABI the bytecode
 * patch emits; their descriptors are asserted by the patch contract tests.
 */
public final class GboardSmartSuggestionsLifecycleRuntime {
    private GboardSmartSuggestionsLifecycleRuntime() {
    }

    public static void onInputViewStarted(Object receiver) {
        try {
            boolean enabled = receiver instanceof Context context &&
                    GboardSmartSuggestionsSettings.readEnabled(context);
            GboardSmartSuggestionsRuntime.onInputViewStarted(receiver, enabled);
        } catch (Throwable ignored) {
            // Lifecycle hooks must never escape into Gboard.
        }
    }

    public static void onSelectionUpdated(Object receiver, View inputView,
            int selectionStart, int selectionEnd) {
        try {
            GboardSmartSuggestionsRuntime.onSelectionUpdated(
                    receiver, inputView, selectionStart, selectionEnd);
        } catch (Throwable ignored) {
            // Lifecycle hooks must never escape into Gboard.
        }
    }

    public static void onInputWindowHidden() {
        try {
            GboardSmartSuggestionsRuntime.onInputWindowHidden();
        } catch (Throwable ignored) {
            // Lifecycle hooks must never escape into Gboard.
        }
    }
}
