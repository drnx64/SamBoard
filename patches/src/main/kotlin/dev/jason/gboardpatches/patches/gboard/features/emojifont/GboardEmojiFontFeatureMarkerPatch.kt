package dev.jason.gboardpatches.patches.gboard.features.emojifont

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal val gboardEmojiFontFeatureMarkerPatch = resourcePatch(
    description = "Mark the custom emoji font feature as present in the target APK for settings UI filtering.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyFeatureMarker(EMOJI_FONT_FEATURE_MARKER_NAME)
    }
}

private const val EMOJI_FONT_FEATURE_MARKER_NAME =
    "dev.jason.gboardpatches.feature.custom_emoji_font"
