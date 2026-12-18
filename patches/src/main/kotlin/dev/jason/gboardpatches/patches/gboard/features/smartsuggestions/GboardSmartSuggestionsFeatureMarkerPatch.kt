package dev.jason.gboardpatches.patches.gboard.features.smartsuggestions

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardSmartSuggestionsFeatureMarkerPatch = resourcePatch(
    description = "Marks the Smart Suggestions feature as present in the target APK for settings UI filtering.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(SMART_SUGGESTIONS_FEATURE_MARKER_NAME)
    }
}

private const val SMART_SUGGESTIONS_FEATURE_MARKER_NAME =
    "dev.jason.gboardpatches.feature.smart_suggestions"
