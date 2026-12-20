package dev.jason.gboardpatches.extension.emojifont;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Custom emoji font: import validation (magic, size, emoji coverage), activation
 * and reset behavior, fail-closed loading, and proof that nothing leaves the device.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
public final class GboardEmojiFontRuntimeTest {

    private static final String PREF_FILE = "gboard_patches_emoji_font";

    @Before
    public void setUp() {
        GboardEmojiFontRuntime.resetStateForTesting();
    }

    @After
    public void tearDown() {
        GboardEmojiFontRuntime.resetStateForTesting();
    }

    // --- pure validation ---

    @Test
    public void supportedMagicBytesAreAccepted() {
        Assert.assertEquals(0, GboardEmojiFontRuntime.sfntOffset(ttfMagic()));
        Assert.assertEquals(0, GboardEmojiFontRuntime.sfntOffset(ottoMagic()));
        Assert.assertEquals(0, GboardEmojiFontRuntime.sfntOffset(
                new byte[]{'t', 'r', 'u', 'e', 0, 0, 0, 0, 0, 0, 0, 0}));
        Assert.assertEquals(0, GboardEmojiFontRuntime.sfntOffset(
                new byte[]{'t', 'y', 'p', '1', 0, 0, 0, 0, 0, 0, 0, 0}));
    }

    @Test
    public void ttcCollectionsResolveToTheFirstFont() {
        byte[] collection = ttcCollection(fontWithGroups(16, 0x1F600, 0x1F6FF));
        int offset = GboardEmojiFontRuntime.sfntOffset(collection);
        Assert.assertEquals(16, offset);
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.SUCCESS,
                GboardEmojiFontRuntime.validate(collection));
    }

    @Test
    public void unknownOrTruncatedDataIsRejected() {
        Assert.assertEquals(-1, GboardEmojiFontRuntime.sfntOffset(null));
        Assert.assertEquals(-1, GboardEmojiFontRuntime.sfntOffset(new byte[]{1, 2, 3}));
        Assert.assertEquals(-1, GboardEmojiFontRuntime.sfntOffset(
                "not a font at all".getBytes(StandardCharsets.US_ASCII)));
        Assert.assertEquals(-1, GboardEmojiFontRuntime.sfntOffset(
                new byte[]{'t', 't', 'c', 'f', 0, 1, 0, 0, 9, 9, 9, 9, 0, 0, 0, 0}));
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.INVALID_FONT,
                GboardEmojiFontRuntime.validate(
                        "random bytes without magic".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    public void coverageHeuristicSeparatesEmojiFonts() {
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.SUCCESS,
                GboardEmojiFontRuntime.validate(emojiFont()));
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.NOT_EMOJI_FONT,
                GboardEmojiFontRuntime.validate(nonEmojiFont()));
        // Valid structure, emoji blocks without the sentinel: still rejected.
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.NOT_EMOJI_FONT,
                GboardEmojiFontRuntime.validate(fontWithGroups(0, 0x1F000, 0x1F020)));
    }

    // --- activation lifecycle ---

    @Test
    public void importActivatesAndResetRestoresStock() {
        Context context = RuntimeEnvironment.getApplication();
        GboardEmojiFontRuntime.setFontLoaderForTesting(file -> Typeface.DEFAULT);
        byte[] font = emojiFont();

        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.SUCCESS,
                GboardEmojiFontRuntime.importFont(context, "MyEmoji.ttf", font));
        Assert.assertTrue(GboardEmojiFontRuntime.isActive(context));
        Assert.assertEquals("MyEmoji.ttf", GboardEmojiFontRuntime.activeFontName(context));
        Assert.assertEquals(font.length, GboardEmojiFontRuntime.activeFontSize(context));
        Assert.assertSame("custom font must win over stock",
                Typeface.DEFAULT, GboardEmojiFontRuntime.override(Typeface.MONOSPACE));

        Assert.assertTrue(GboardEmojiFontRuntime.resetFont(context));
        Assert.assertFalse(GboardEmojiFontRuntime.isActive(context));
        Assert.assertNull(GboardEmojiFontRuntime.activeFontName(context));
        Assert.assertSame(Typeface.MONOSPACE,
                GboardEmojiFontRuntime.override(Typeface.MONOSPACE));
    }

    @Test
    public void invalidImportKeepsThePreviousFontActive() {
        Context context = RuntimeEnvironment.getApplication();
        GboardEmojiFontRuntime.setFontLoaderForTesting(file -> Typeface.DEFAULT);

        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.SUCCESS,
                GboardEmojiFontRuntime.importFont(context, "Good.ttf", emojiFont()));
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.NOT_EMOJI_FONT,
                GboardEmojiFontRuntime.importFont(context, "Bad.ttf", nonEmojiFont()));
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.INVALID_FONT,
                GboardEmojiFontRuntime.importFont(context, "Junk.ttf",
                        "junk".getBytes(StandardCharsets.US_ASCII)));
        Assert.assertEquals("Good.ttf", GboardEmojiFontRuntime.activeFontName(context));
        Assert.assertSame(Typeface.DEFAULT,
                GboardEmojiFontRuntime.override(Typeface.MONOSPACE));
    }

    @Test
    public void oversizedImportIsRejectedBeforeParsing() {
        Context context = RuntimeEnvironment.getApplication();
        byte[] oversized = new byte[GboardEmojiFontRuntime.MAX_FONT_BYTES + 1];
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.TOO_LARGE,
                GboardEmojiFontRuntime.importFont(context, "Huge.ttf", oversized));
        Assert.assertFalse(GboardEmojiFontRuntime.isActive(context));
    }

    @Test
    public void loaderFailureFailsClosedToStock() {
        Context context = RuntimeEnvironment.getApplication();
        GboardEmojiFontRuntime.setFontLoaderForTesting(file -> {
            throw new IllegalStateException("platform refused the font");
        });
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.LOAD_FAILED,
                GboardEmojiFontRuntime.importFont(context, "Refused.ttf", emojiFont()));
        Assert.assertFalse(GboardEmojiFontRuntime.isActive(context));
        Assert.assertSame(Typeface.MONOSPACE,
                GboardEmojiFontRuntime.override(Typeface.MONOSPACE));
    }

    @Test
    public void resetClearsTheStoredDisplayName() {
        Context context = RuntimeEnvironment.getApplication();
        GboardEmojiFontRuntime.setFontLoaderForTesting(file -> Typeface.DEFAULT);
        Assert.assertEquals(GboardEmojiFontRuntime.ImportResult.SUCCESS,
                GboardEmojiFontRuntime.importFont(context, "Named.ttf", emojiFont()));

        SharedPreferences preferences =
                GboardPatchesSettings.openPreferences(context, PREF_FILE);
        Assert.assertNotNull(preferences);
        Assert.assertEquals("Named.ttf", preferences.getString("font_name", null));

        Assert.assertTrue(GboardEmojiFontRuntime.resetFont(context));
        Assert.assertFalse(preferences.contains("font_name"));
    }

    // --- privacy and localization ---

    @Test
    public void runtimeSourceNeverTouchesNetworkOrClipboard() throws Exception {
        String source = read(
                "src/main/java/dev/jason/gboardpatches/extension/emojifont/"
                        + "GboardEmojiFontRuntime.java");
        for (String forbidden : List.of(
                "HttpURLConnection", "https://", "http://", "Socket",
                "setPrimaryClip", "getExternalStorage", "WebView", "NetworkInfo")) {
            Assert.assertFalse("forbidden API: " + forbidden,
                    source.contains(forbidden));
        }
    }

    @Test
    public void emojiFontStringsCoverAllTwentyLocales() throws Exception {
        String xml = read("src/main/settings-text/gboard_settings_text.xml");
        for (String name : List.of(
                "gboard_patches_emoji_font_title",
                "gboard_patches_emoji_font_summary",
                "gboard_patches_emoji_font_status_title",
                "gboard_patches_emoji_font_status_none",
                "gboard_patches_emoji_font_import_title",
                "gboard_patches_emoji_font_import_summary",
                "gboard_patches_emoji_font_import_done",
                "gboard_patches_emoji_font_import_failed_invalid",
                "gboard_patches_emoji_font_import_failed_size",
                "gboard_patches_emoji_font_import_failed_coverage",
                "gboard_patches_emoji_font_import_failed_read",
                "gboard_patches_emoji_font_reset_title",
                "gboard_patches_emoji_font_reset_summary",
                "gboard_patches_emoji_font_reset_confirm_title",
                "gboard_patches_emoji_font_reset_confirm_message",
                "gboard_patches_emoji_font_scope")) {
            Matcher block = Pattern.compile(
                    "<string name=\"" + Pattern.quote(name) + "\">(.*?)</string>",
                    Pattern.DOTALL).matcher(xml);
            Assert.assertTrue("missing settings-text entry: " + name, block.find());
            Matcher translations = Pattern.compile("<translation locale=")
                    .matcher(block.group(1));
            int count = 0;
            while (translations.find()) {
                count++;
            }
            Assert.assertEquals(name + " translation count", 20, count);
        }
    }

    // --- helpers ---

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Path.of(path)), StandardCharsets.UTF_8);
    }

    private static byte[] ttfMagic() {
        return new byte[]{0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    }

    private static byte[] ottoMagic() {
        return new byte[]{'O', 'T', 'T', 'O', 0, 0, 0, 0, 0, 0, 0, 0};
    }

    private static byte[] emojiFont() {
        return fontWithGroups(0, 0x1F600, 0x1F6FF);
    }

    private static byte[] nonEmojiFont() {
        return fontWithGroups(0, 0x41, 0x5A);
    }

    /**
     * Minimal TTF: sfnt header, cmap (format 12, one group) and glyf tables.
     * {@code prefix} bytes precede the font directory; table offsets are absolute
     * from the start of the file, as in a TTC entry.
     */
    private static byte[] fontWithGroups(int prefix, long start, long end) {
        int cmapTable = prefix + 44;
        int subtable = cmapTable + 12;
        int cmapLength = 12 + 16 + 12;
        int glyfTable = subtable + 16 + 12;
        byte[] data = new byte[glyfTable + 8];

        put32(data, prefix, 0x00010000);
        put16(data, prefix + 4, 2);
        putTag(data, prefix + 12, "cmap");
        put32(data, prefix + 20, cmapTable);
        put32(data, prefix + 24, cmapLength);
        putTag(data, prefix + 28, "glyf");
        put32(data, prefix + 36, glyfTable);
        put32(data, prefix + 40, 8);

        put16(data, cmapTable, 0);
        put16(data, cmapTable + 2, 1);
        put16(data, cmapTable + 4, 3);
        put16(data, cmapTable + 6, 10);
        put32(data, cmapTable + 8, 12);

        put16(data, subtable, 12);
        put16(data, subtable + 2, 0);
        put32(data, subtable + 4, 28);
        put32(data, subtable + 8, 0);
        put32(data, subtable + 12, 1);
        put32(data, subtable + 16, (int) start);
        put32(data, subtable + 20, (int) end);
        put32(data, subtable + 24, 0);
        return data;
    }

    /**
     * Turns a prefix-16 font into a TTC collection: the ttcf header is written
     * into the leading padding, so the font directory stays at offset 16 and the
     * table offsets are absolute from the start of the file, as in real TTC files.
     */
    private static byte[] ttcCollection(byte[] fontWithPrefix16) {
        fontWithPrefix16[0] = 't';
        fontWithPrefix16[1] = 't';
        fontWithPrefix16[2] = 'c';
        fontWithPrefix16[3] = 'f';
        put32(fontWithPrefix16, 4, 0x00010000);
        put32(fontWithPrefix16, 8, 1);
        put32(fontWithPrefix16, 12, 16);
        return fontWithPrefix16;
    }

    private static void putTag(byte[] data, int offset, String tag) {
        byte[] bytes = tag.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(bytes, 0, data, offset, bytes.length);
    }

    private static void put16(byte[] data, int offset, int value) {
        data[offset] = (byte) (value >> 8);
        data[offset + 1] = (byte) value;
    }

    private static void put32(byte[] data, int offset, int value) {
        data[offset] = (byte) (value >> 24);
        data[offset + 1] = (byte) (value >> 16);
        data[offset + 2] = (byte) (value >> 8);
        data[offset + 3] = (byte) value;
    }
}
