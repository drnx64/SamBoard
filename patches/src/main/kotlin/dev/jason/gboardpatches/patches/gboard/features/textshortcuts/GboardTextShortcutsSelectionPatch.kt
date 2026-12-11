package dev.jason.gboardpatches.patches.gboard.features.textshortcuts

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/**
 * Gboard commits symbol keys through the input connection instead of the soft-key input-event
 * hook, so auto-pair also needs a post-commit selection callback.
 */
internal val gboardTextShortcutsSelectionPatch = bytecodePatch(
    description = "Adds a selection-update delegate so Text Shortcuts auto-pair sees committed symbol keys.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    execute {
        val onUpdateSelection = GBOARD_SERVICE_ON_UPDATE_SELECTION.resolve(this)
        GBOARD_SERVICE_ON_UPDATE_SELECTION.ownerClass(this).addHelperMethodIfMissing(
            name = SELECTION_HELPER_NAME,
            parameterTypes = listOf("I", "I", "I", "I"),
            returnType = "V",
            accessFlags = AccessFlags.PRIVATE.value or AccessFlags.FINAL.value,
            registerCount = SELECTION_HELPER_REGISTER_COUNT,
            body = selectionHelperBody(),
        )
        onUpdateSelection.applyTextShortcutsSelectionDelegate()
    }
}

private fun MutableMethod.applyTextShortcutsSelectionDelegate() {
    val helperReference =
        "${GBOARD_SERVICE_ON_UPDATE_SELECTION.ownerDescriptor}" +
            "->$SELECTION_HELPER_NAME(IIII)V"
    val instructions = implementation?.instructions
        ?: error("No instructions in $definingClass->$name")
    val existing = instructions.count { it.isMethodReference(helperReference) }
    if (existing > 0) {
        check(existing == 1 && instructions[0].isMethodReference(helperReference)) {
            "Malformed Text Shortcuts selection delegate in $definingClass->$name"
        }
        return
    }
    addInstructions(0, "invoke-direct {p0, p1, p2, p3, p4}, $helperReference")
}

private fun selectionHelperBody(): String =
    RuntimeCallEmitter.invoke(
        RuntimeCallId.TEXT_SHORTCUTS_RUNTIME_ON_SELECTION_UPDATED,
        "p0, p1, p2, p3, p4",
    ) + "\nreturn-void"

private val GBOARD_SERVICE_ON_UPDATE_SELECTION = GboardMethodTarget(
    classType = "Lphr;",
    name = "onUpdateSelection",
    parameterTypes = listOf("I", "I", "I", "I", "I", "I"),
    returnType = "V",
)

private const val SELECTION_HELPER_REGISTER_COUNT = 5
private const val SELECTION_HELPER_NAME = "gboardPatchesTextShortcutsSelection"
