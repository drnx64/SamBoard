package dev.jason.gboardpatches.extension.smartsuggestions;

import java.util.List;

/** Built-in detectors compiled into this build, in chip display order. */
public final class GboardSmartSuggestionsRegistry {
    private static final List<SuggestionDetector> DETECTORS = List.of(
            new SnippetDetector(),
            new DateTimeDetector(),
            new ConversionDetector(),
            new ContactTidyDetector(),
            new SelectionTransformDetector());

    private GboardSmartSuggestionsRegistry() {
    }

    public static List<SuggestionDetector> detectors() {
        return DETECTORS;
    }
}
