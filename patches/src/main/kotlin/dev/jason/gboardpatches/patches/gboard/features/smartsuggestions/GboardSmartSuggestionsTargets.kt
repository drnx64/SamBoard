package dev.jason.gboardpatches.patches.gboard.features.smartsuggestions

import dev.jason.gboardpatches.patches.gboard.shared.GboardFieldTarget
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardVersionBindings

/**
 * Smart Suggestions rides the input-session hooks published by the product catalog as
 * the `calculator_*` bindings: the same start/selection/window-hidden callbacks and the
 * same input-view field, resolved from the generated version bindings instead of
 * hardcoded obfuscated names.
 */
internal object GboardSmartSuggestionsTargets {
    val inputView: GboardFieldTarget
        get() = GboardVersionBindings.calculatorInputView

    val onStartInputView: GboardMethodTarget
        get() = GboardVersionBindings.calculatorInputStart

    val onUpdateSelection: GboardMethodTarget
        get() = GboardVersionBindings.calculatorSelection

    val onWindowHidden: GboardMethodTarget
        get() = GboardVersionBindings.calculatorHidden
}
