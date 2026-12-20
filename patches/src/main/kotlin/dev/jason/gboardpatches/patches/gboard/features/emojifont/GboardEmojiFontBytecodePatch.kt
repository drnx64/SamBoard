package dev.jason.gboardpatches.patches.gboard.features.emojifont

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.gboardStructuralFingerprint
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/**
 * Hooks the emoji cell renderer (obfuscated `ftq.call()`): right after it reads
 * the EmojiCompat typeface from `oin.g`, the value is passed through
 * `GboardEmojiFontRuntime.override` so an imported emoji font wins over the
 * GMS-fetched typeface. Structural fingerprint only, fails closed on drift.
 */
internal val gboardEmojiFontBytecodePatch = bytecodePatch(
    description = "Route the emoji renderer typeface through the imported custom emoji font.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)
    execute {
        val method = findMutableMethodOrThrow(
            EMOJI_RENDERER_CLASS,
            "call",
            "Ljava/lang/Object;",
            emptyList(),
        )
        val runtimeReference =
            RuntimeAbiCatalog.abi(RuntimeCallId.EMOJI_FONT_RUNTIME_OVERRIDE).reference
        if (method.implementation!!.instructions.any { it.isMethodReference(runtimeReference) }) {
            return@execute
        }
        val actual = method.gboardStructuralFingerprint()
        check(actual == EMOJI_RENDERER_CALL_FINGERPRINT) {
            "Unexpected emoji renderer shape for $EMOJI_RENDERER_CLASS->call(): " +
                "$actual != $EMOJI_RENDERER_CALL_FINGERPRINT"
        }

        val instructions = method.implementation!!.instructions
        val typefaceRead = instructions.indexOfFirst { instruction ->
            instruction.opcode == Opcode.IGET_OBJECT &&
                instruction is ReferenceInstruction &&
                (instruction.reference as? FieldReference)?.toString() == EMOJI_TYPEFACE_FIELD
        }
        check(typefaceRead >= 0) {
            "Could not find the EmojiCompat typeface read in $EMOJI_RENDERER_CLASS->call()"
        }
        check(instructions[typefaceRead + 1].opcode == Opcode.IF_EQZ) {
            "Emoji typeface read is not guarded by a null check in $EMOJI_RENDERER_CLASS->call()"
        }
        val typefaceRegister =
            (instructions[typefaceRead] as OneRegisterInstruction).registerA
        method.addInstructions(
            typefaceRead + 1,
            """
                ${RuntimeCallEmitter.invoke(
                    RuntimeCallId.EMOJI_FONT_RUNTIME_OVERRIDE,
                    "v$typefaceRegister",
                )}
                move-result-object v$typefaceRegister
            """.trimIndent(),
        )
    }
}

private const val EMOJI_RENDERER_CLASS = "Lftq;"
private const val EMOJI_TYPEFACE_FIELD = "Loin;->g:Landroid/graphics/Typeface;"
private const val EMOJI_RENDERER_CALL_FINGERPRINT =
    "cd78ad9f39c72a8169d9b9f7743d3216a4aa14c8c43532a69fa96be25b7db63c"
