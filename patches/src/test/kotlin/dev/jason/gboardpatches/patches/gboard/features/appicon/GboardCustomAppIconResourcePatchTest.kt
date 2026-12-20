package dev.jason.gboardpatches.patches.gboard.features.appicon

import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.InputSource

class GboardCustomAppIconResourcePatchTest {
    @Test
    fun bundledIconLayersAreValidPngAssets() {
        val expectedDimensions = mapOf(
            "/gboard/appicon/ic_samboard_launcher_background.png" to (432 to 432),
            "/gboard/appicon/ic_samboard_launcher_background_night.png" to (432 to 432),
            "/gboard/appicon/ic_samboard_launcher_foreground.png" to (432 to 432),
            "/gboard/appicon/ic_samboard_launcher_monochrome.png" to (432 to 432),
            "/gboard/appicon/ic_samboard_legacy.png" to (192 to 192),
        )
        for ((path, dimensions) in expectedDimensions) {
            val bytes = loadBundledIconBytes(path)
            assertTrue("Expected non-empty PNG at $path", bytes.size > 1000)
            assertEquals("PNG signature at $path", 0x89.toByte(), bytes[0])
            assertEquals("PNG signature at $path", 'P'.code.toByte(), bytes[1])
            assertEquals("PNG signature at $path", 'N'.code.toByte(), bytes[2])
            assertEquals("PNG signature at $path", 'G'.code.toByte(), bytes[3])
            // IHDR width/height live at bytes 16..23, big-endian.
            val width = ((bytes[16].toInt() and 0xFF) shl 24) or
                ((bytes[17].toInt() and 0xFF) shl 16) or
                ((bytes[18].toInt() and 0xFF) shl 8) or
                (bytes[19].toInt() and 0xFF)
            val height = ((bytes[20].toInt() and 0xFF) shl 24) or
                ((bytes[21].toInt() and 0xFF) shl 16) or
                ((bytes[22].toInt() and 0xFF) shl 8) or
                (bytes[23].toInt() and 0xFF)
            assertEquals("PNG width at $path", dimensions.first, width)
            assertEquals("PNG height at $path", dimensions.second, height)
        }
    }

    @Test
    fun adaptiveIconXmlReferencesBackgroundForegroundAndMonochrome() {
        assertTrue(
            "Adaptive icon must set background",
            ADAPTIVE_ICON_XML.contains("<background android:drawable=\"@drawable/$CUSTOM_APP_ICON_LAYER_NAME\"/>"),
        )
        assertTrue(
            "Adaptive icon must set foreground",
            ADAPTIVE_ICON_XML.contains("<foreground android:drawable=\"@drawable/$CUSTOM_APP_ICON_FOREGROUND_NAME\"/>"),
        )
        assertTrue(
            "Adaptive icon must set monochrome for Android 13+ themed icons",
            ADAPTIVE_ICON_XML.contains("<monochrome android:drawable=\"@drawable/$CUSTOM_APP_ICON_MONOCHROME_NAME\"/>"),
        )
        assertFalse(
            "Adaptive icon must not reference the removed empty shape",
            ADAPTIVE_ICON_XML.contains("ic_samboard_launcher_empty"),
        )
    }

    @Test
    fun manifestPatchReplacesApplicationAndExplicitActivityIcons() {
        val xml = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.google.android.inputmethod.latin">
                <application android:icon="@mipmap/ic_app" android:roundIcon="@mipmap/ic_app_round">
                    <activity android:name=".MainActivity" android:icon="@mipmap/ic_app"/>
                    <activity android:name=".OtherActivity"/>
                    <activity-alias android:name=".Alias" android:roundIcon="@mipmap/ic_app_round"/>
                </application>
            </manifest>
        """.trimIndent()
        val builder = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
        val doc = builder.parse(InputSource(StringReader(xml)))

        applyCustomAppIconToManifest(doc)

        val app = doc.getElementsByTagName("application").item(0) as org.w3c.dom.Element
        assertEquals(CUSTOM_APP_ICON_MIPMAP_REF, app.getAttributeNS("http://schemas.android.com/apk/res/android", "icon"))
        assertEquals(CUSTOM_APP_ICON_MIPMAP_REF, app.getAttributeNS("http://schemas.android.com/apk/res/android", "roundIcon"))

        val activities = doc.getElementsByTagName("activity")
        val main = activities.item(0) as org.w3c.dom.Element
        val other = activities.item(1) as org.w3c.dom.Element
        assertEquals(CUSTOM_APP_ICON_MIPMAP_REF, main.getAttributeNS("http://schemas.android.com/apk/res/android", "icon"))
        assertEquals("", other.getAttributeNS("http://schemas.android.com/apk/res/android", "icon"))

        val alias = doc.getElementsByTagName("activity-alias").item(0) as org.w3c.dom.Element
        assertEquals(CUSTOM_APP_ICON_MIPMAP_REF, alias.getAttributeNS("http://schemas.android.com/apk/res/android", "roundIcon"))
    }
}
