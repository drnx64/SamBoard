package dev.jason.gboardpatches.patches.gboard.features.appicon

import app.morphe.patcher.patch.ResourcePatchContext
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.resource.PublicXmlManager
import dev.jason.gboardpatches.patches.gboard.shared.ANDROID_NS
import dev.jason.gboardpatches.patches.gboard.shared.childElements
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD
import java.io.File
import org.w3c.dom.Document
import org.w3c.dom.Element

internal const val CUSTOM_APP_ICON_MIPMAP_NAME = "ic_samboard_app"
internal const val CUSTOM_APP_ICON_MIPMAP_REF = "@mipmap/$CUSTOM_APP_ICON_MIPMAP_NAME"
internal const val CUSTOM_APP_ICON_LAYER_NAME = "ic_samboard_launcher_layer"
internal const val CUSTOM_APP_ICON_FOREGROUND_NAME = "ic_samboard_launcher_foreground"
internal const val CUSTOM_APP_ICON_MONOCHROME_NAME = "ic_samboard_launcher_monochrome"

private const val CLASSPATH_BACKGROUND_PNG = "/gboard/appicon/ic_samboard_launcher_background.png"
private const val CLASSPATH_BACKGROUND_NIGHT_PNG =
    "/gboard/appicon/ic_samboard_launcher_background_night.png"
private const val CLASSPATH_FOREGROUND_PNG = "/gboard/appicon/ic_samboard_launcher_foreground.png"
private const val CLASSPATH_MONOCHROME_PNG = "/gboard/appicon/ic_samboard_launcher_monochrome.png"
private const val CLASSPATH_LEGACY_PNG = "/gboard/appicon/ic_samboard_legacy.png"

internal const val ADAPTIVE_ICON_XML =
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
        "<adaptive-icon xmlns:android=\"http://schemas.android.com/apk/res/android\">\n" +
        "    <background android:drawable=\"@drawable/$CUSTOM_APP_ICON_LAYER_NAME\"/>\n" +
        "    <foreground android:drawable=\"@drawable/$CUSTOM_APP_ICON_FOREGROUND_NAME\"/>\n" +
        "    <monochrome android:drawable=\"@drawable/$CUSTOM_APP_ICON_MONOCHROME_NAME\"/>\n" +
        "</adaptive-icon>\n"

internal val gboardCustomAppIconResourcePatch = resourcePatch(
    description =
        "Replace Gboard's launcher icon with the SamBoard Light/Dark adaptive icon " +
            "(automatically switches via Android night-mode resources).",
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    finalize {
        applyCustomAppIcon()
    }
}

context(context: ResourcePatchContext)
private fun applyCustomAppIcon() = with(context) {
    val backgroundBytes = loadBundledIconBytes(CLASSPATH_BACKGROUND_PNG)
    val backgroundNightBytes = loadBundledIconBytes(CLASSPATH_BACKGROUND_NIGHT_PNG)
    val foregroundBytes = loadBundledIconBytes(CLASSPATH_FOREGROUND_PNG)
    val monochromeBytes = loadBundledIconBytes(CLASSPATH_MONOCHROME_PNG)
    val legacyBytes = loadBundledIconBytes(CLASSPATH_LEGACY_PNG)

    writeResourceFile(this["res/drawable-nodpi/$CUSTOM_APP_ICON_LAYER_NAME.png", false], backgroundBytes)
    writeResourceFile(
        this["res/drawable-night-nodpi/$CUSTOM_APP_ICON_LAYER_NAME.png", false],
        backgroundNightBytes,
    )
    writeResourceFile(
        this["res/drawable-nodpi/$CUSTOM_APP_ICON_FOREGROUND_NAME.png", false],
        foregroundBytes,
    )
    writeResourceFile(
        this["res/drawable-nodpi/$CUSTOM_APP_ICON_MONOCHROME_NAME.png", false],
        monochromeBytes,
    )
    writeResourceFile(this["res/mipmap-anydpi-v26/$CUSTOM_APP_ICON_MIPMAP_NAME.xml", false], ADAPTIVE_ICON_XML.toByteArray(Charsets.UTF_8))
    writeResourceFile(this["res/mipmap-xxxhdpi/$CUSTOM_APP_ICON_MIPMAP_NAME.png", false], legacyBytes)

    PublicXmlManager(this["res/values/public.xml"]).use { publicIds ->
        publicIds.createPublicId("drawable", CUSTOM_APP_ICON_LAYER_NAME)
        publicIds.createPublicId("drawable", CUSTOM_APP_ICON_FOREGROUND_NAME)
        publicIds.createPublicId("drawable", CUSTOM_APP_ICON_MONOCHROME_NAME)
        publicIds.createPublicId("mipmap", CUSTOM_APP_ICON_MIPMAP_NAME)
        document("AndroidManifest.xml").use { manifest ->
            applyCustomAppIconToManifest(manifest)
        }
    }
}

internal fun applyCustomAppIconToManifest(manifestDocument: Document) {
    val applications = manifestDocument.documentElement.childElements("application").toList()
    check(applications.size == 1) {
        "Expected exactly one application element, found ${applications.size}"
    }
    val application = applications.single()
    application.setAttributeNS(ANDROID_NS, "android:icon", CUSTOM_APP_ICON_MIPMAP_REF)
    application.setAttributeNS(ANDROID_NS, "android:roundIcon", CUSTOM_APP_ICON_MIPMAP_REF)

    for (tag in listOf("activity", "activity-alias")) {
        for (node in application.childElements(tag).toList()) {
            if (node.hasAndroidAttr("icon")) {
                node.setAttributeNS(ANDROID_NS, "android:icon", CUSTOM_APP_ICON_MIPMAP_REF)
            }
            if (node.hasAndroidAttr("roundIcon")) {
                node.setAttributeNS(ANDROID_NS, "android:roundIcon", CUSTOM_APP_ICON_MIPMAP_REF)
            }
        }
    }
}

internal fun loadBundledIconBytes(classpathLocation: String): ByteArray {
    val stream = GboardCustomAppIconResourceMarker::class.java.getResourceAsStream(classpathLocation)
        ?: error("Missing bundled SamBoard icon resource: $classpathLocation")
    return stream.use { it.readBytes() }
}

private fun writeResourceFile(target: File, bytes: ByteArray) {
    val parent = target.parentFile
    check(parent != null && (parent.isDirectory || parent.mkdirs())) {
        "Could not create resource directory for ${target.path}"
    }
    target.writeBytes(bytes)
}

private fun Element.hasAndroidAttr(localName: String): Boolean {
    if (hasAttributeNS(ANDROID_NS, localName)) return true
    return hasAttribute("android:$localName")
}

private object GboardCustomAppIconResourceMarker
