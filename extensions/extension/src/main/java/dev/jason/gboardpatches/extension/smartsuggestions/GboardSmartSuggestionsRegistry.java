package dev.jason.gboardpatches.extension.smartsuggestions;

import java.util.List;

/** Built-in detectors compiled into this build, in chip display order. */
public final class GboardSmartSuggestionsRegistry {
    private static final List<SuggestionDetector> DETECTORS = List.of(
            new SnippetDetector(),
            new DateTimeDetector(),
            new ConversionDetector(),
            new ContactTidyDetector(),
            new SelectionTransformDetector(),
            new OtpDetector());

    private GboardSmartSuggestionsRegistry() {
    }

    public static List<SuggestionDetector> detectors() {
        return DETECTORS;
    }

    /** Forwards an applied chip so detectors can suppress what they just offered. */
    public static void onChipApplied(GboardSmartSuggestionChip chip) {
        if (chip == null) {
            return;
        }
        for (SuggestionDetector detector : DETECTORS) {
            try {
                detector.onChipApplied(chip);
            } catch (Throwable ignored) {
                // Remembering an apply must never break the keyboard.
            }
        }
    }

    /** Clears memory-only detector state with the input window. */
    public static void resetTransientState() {
        for (SuggestionDetector detector : DETECTORS) {
            try {
                detector.resetTransientState();
            } catch (Throwable ignored) {
                // Resetting memory state must never break the keyboard.
            }
        }
    }
}
