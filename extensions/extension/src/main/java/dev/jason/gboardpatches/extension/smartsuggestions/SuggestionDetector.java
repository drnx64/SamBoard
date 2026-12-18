package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.util.List;

/**
 * Detection SPI for Smart Suggestions.
 *
 * <p>Implementations must be cheap and side-effect free: they run on the keyboard thread
 * for every selection change over a bounded text window. A detector is idempotent by
 * contract - once its suggestion has been applied, the same input must no longer produce
 * a chip, otherwise the chip would reappear right after it is used.</p>
 */
public interface SuggestionDetector {
    /** Stable id used for the settings toggle and the pref key. */
    String id();

    /** Whether the user enabled this detector in Patches settings. */
    boolean isEnabled(Context context);

    /** Chips for the current input, or an empty list. Must never return null. */
    List<GboardSmartSuggestionChip> detect(Context context, GboardSmartSuggestionsInput input);
}
