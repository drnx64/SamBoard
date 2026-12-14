package dev.jason.gboardpatches.patches.gboard.features.textshortcuts

import dev.jason.gboardpatches.patches.gboard.shared.generated.GboardTargetAdmission
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GboardTextShortcutsSelectionPatchContractTest {
    @Test
    fun selectionTargetComesFromTheGeneratedBindingNotAHardcodedClass() {
        val selection = source("GboardTextShortcutsSelectionPatch.kt")

        assertTrue(selection.contains("GboardVersionBindings.textShortcutsSelection"))
        assertFalse(
            "Selection patch must not hardcode the obfuscated service class",
            selection.contains("\"Lphr;\""),
        )
        assertFalse(
            "Selection patch must not hardcode the obfuscated service class",
            selection.contains("\"Lpki;\""),
        )
        assertFalse(
            "Selection patch must not construct its own GboardMethodTarget",
            selection.contains("GboardMethodTarget("),
        )
        assertTrue(selection.contains("GboardMethodTarget"))
    }

    @Test
    fun selectionBindingDeclaresTheOnUpdateSelectionTarget() {
        val bindings = bindings()
        val binding = bindings["text_shortcuts_selection"].asJsonObject
        assertEquals("method", binding["kind"].asString)
        assertEquals("Lpki;", binding["class_type"].asString)
        assertEquals("onUpdateSelection", binding["method_name"].asString)
        assertEquals(
            listOf("I", "I", "I", "I", "I", "I"),
            binding.getAsJsonArray("parameter_types").map { it.asString },
        )
        assertEquals("V", binding["return_type"].asString)
    }

    @Test
    fun catalogDeclaresTheSelectionContributionAndItsRuntimeCall() {
        val feature = features().single { it["feature_id"].asString == "text_shortcuts" }
        val contributions = feature.getAsJsonArray("contributions").map { it.asJsonObject }
        val selection = contributions.single { it["contribution_id"].asString == "text_shortcuts.selection" }

        assertEquals("dedicated_bytecode", selection["anchor_family_id"].asString)
        assertEquals("dedicated", selection["phase"].asString)
        assertEquals(
            listOf("text_shortcuts_selection"),
            selection.getAsJsonArray("required_bindings").map { it.asString },
        )
        assertEquals(
            listOf("TEXT_SHORTCUTS_RUNTIME_ON_SELECTION_UPDATED"),
            selection.getAsJsonArray("runtime_calls").map { it.asString },
        )

        assertEquals(
            setOf("text_shortcuts.resources", "text_shortcuts.selection"),
            GboardTargetAdmission.admittedContributionIdsByFeature["text_shortcuts"],
        )
    }

    @Test
    fun runtimeAbiDescriptorMatchesTheExtensionEntryPoints() {
        val abi = RuntimeAbiCatalog.abi(
            RuntimeCallId.TEXT_SHORTCUTS_RUNTIME_ON_SELECTION_UPDATED,
        )
        assertTrue(abi.owner.endsWith("/GboardTextShortcutsRuntime;"))
        assertEquals(
            "(Ljava/lang/Object;IIII)V",
            abi.descriptor,
        )
    }

    @Test
    fun extensionRuntimeCarriesNoObfuscatedGboardNames() {
        val runtime = Files.readString(
            repositoryRoot().resolve(
                "extensions/extension/src/main/java/dev/jason/gboardpatches/extension/" +
                    "textshortcuts/GboardTextShortcutsRuntime.java",
            ),
            StandardCharsets.UTF_8,
        )
        assertFalse(runtime.contains("Lphr;"))
        assertFalse(runtime.contains("Lpki;"))
    }

    private fun source(name: String): String = Files.readString(
        repositoryRoot().resolve(
            "patches/src/main/kotlin/dev/jason/gboardpatches/patches/gboard/" +
                "features/textshortcuts/$name",
        ),
        StandardCharsets.UTF_8,
    )

    private fun bindings() = com.google.gson.JsonParser.parseString(
        Files.readString(
            repositoryRoot().resolve(
                "patches/src/main/resources/gboard/gboard-version-bindings.json",
            ),
            StandardCharsets.UTF_8,
        ),
    ).asJsonObject.getAsJsonObject("bindings")

    private fun features(): List<com.google.gson.JsonObject> = com.google.gson.JsonParser.parseString(
        Files.readString(
            repositoryRoot().resolve(
                "patches/src/main/resources/gboard/gboard-port-product-catalog.json",
            ),
            StandardCharsets.UTF_8,
        ),
    ).asJsonObject.getAsJsonArray("features").map { it.asJsonObject }

    private fun repositoryRoot(): Path {
        var current = Path.of("").toAbsolutePath().normalize()
        while (!Files.isRegularFile(current.resolve("settings.gradle.kts"))) {
            current = current.parent ?: error("Repository root not found")
        }
        return current
    }
}
