package dev.jason.gboardpatches.extension.smartsuggestions;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Privacy-first OTP chip: extraction tables, false-positive rejection, typed cleanup,
 * suppression after apply, bounded memory state, and proof that nothing is persisted.
 */
@RunWith(RobolectricTestRunner.class)
public final class GboardOtpDetectorTest {
    private String clipboard = "";
    private final OtpDetector detector = new OtpDetector(context -> clipboard);

    private static GboardSmartSuggestionsInput input(String text) {
        return new GboardSmartSuggestionsInput(text, Locale.US, null);
    }

    private List<GboardSmartSuggestionChip> detect(String text) {
        return detector.detect(null, input(text));
    }

    private void assertEmpty(String text) {
        Assert.assertTrue("expected no chip for " + text, detect(text).isEmpty());
    }

    private void assertClipboardCode(String content, String expectedCode) {
        clipboard = content;
        List<GboardSmartSuggestionChip> chips = detect("");
        Assert.assertEquals("chips for " + content, 1, chips.size());
        GboardSmartSuggestionChip chip = chips.get(0);
        Assert.assertEquals("code for " + content, expectedCode, chip.getInsertText());
        Assert.assertEquals(0, chip.getReplaceLength());
        Assert.assertTrue(chip.getId().startsWith("otp:clip:"));
    }

    private void assertTypedChip(String text, String expectedCode, int expectedReplaceLength) {
        List<GboardSmartSuggestionChip> chips = detect(text);
        Assert.assertEquals("chips for " + text, 1, chips.size());
        GboardSmartSuggestionChip chip = chips.get(0);
        Assert.assertEquals("code for " + text, expectedCode, chip.getInsertText());
        Assert.assertEquals("replace length for " + text,
                expectedReplaceLength, chip.getReplaceLength());
        Assert.assertEquals("otp:typed:" + expectedCode, chip.getId());

        String applied = text.substring(0, text.length() - expectedReplaceLength)
                + chip.getInsertText();
        Assert.assertTrue("re-triggered by applied text: " + applied,
                detect(applied).isEmpty());
    }

    @Test
    public void bareClipboardValueOffersAnInsertChip() {
        clipboard = "123456";
        List<GboardSmartSuggestionChip> chips = detect("");
        Assert.assertEquals(1, chips.size());
        GboardSmartSuggestionChip chip = chips.get(0);
        Assert.assertEquals("123456", chip.getLabel());
        Assert.assertEquals("123456", chip.getInsertText());
        Assert.assertEquals(0, chip.getReplaceLength());

        // The same clipboard content keeps the same id, so a tap re-detects cleanly.
        Assert.assertEquals(chip.getId(), detect("hello").get(0).getId());
    }

    @Test
    public void keywordPatternsExtractTheCode() {
        assertClipboardCode("Your verification code is 482913", "482913");
        assertClipboardCode("G-654321", "654321");
        assertClipboardCode("OTP: 112233", "112233");
        assertClipboardCode("Your code is 999887. Don't share it.", "999887");
        assertClipboardCode("Use 456 789 as your password", "456789");
        assertClipboardCode("456 789 is your password", "456789");
        assertClipboardCode("one-time 246810", "246810");
        assertClipboardCode("  135790\n", "135790");
    }

    @Test
    public void falsePositivesStayQuiet() {
        clipboard = "2026";
        assertEmpty("");
        clipboard = "1999";
        assertEmpty("");
        clipboard = "$1234";
        assertEmpty("");
        clipboard = "1234.56";
        assertEmpty("");
        clipboard = "1234567890";
        assertEmpty("");
        clipboard = "+15551234567";
        assertEmpty("");
        clipboard = "5551234567";
        assertEmpty("");
        clipboard = "Order 123456";
        assertEmpty("");
        clipboard = "your order code is 123456";
        assertEmpty("");
        clipboard = "https://x.io/123456";
        assertEmpty("");
        clipboard = "verify https://x.io 123456";
        assertEmpty("");
        clipboard = "code 1234567890";
        assertEmpty("");
        clipboard = "code 1234.56";
        assertEmpty("");
        clipboard = "code123456abc";
        assertEmpty("");
        clipboard = "";
        assertEmpty("");
        clipboard = null;
        assertEmpty("");
    }

    @Test
    public void typedTailIsCleanedToTheCode() {
        assertTypedChip("code 123456", "123456", 11);
        assertTypedChip("my code is 123456", "123456", 14);
        assertTypedChip("otp 998877", "998877", 10);
        assertTypedChip("PIN: 554433", "554433", 11);
        assertTypedChip("the verification code is 770099", "770099", 27);

        assertEmpty("123456");        // no keyword to clean up
        assertEmpty("code 123");      // too short to be a code
        assertEmpty("code1234567890"); // phone-sized run, never a code
        assertEmpty("");              // empty editor
    }

    @Test
    public void typedPhraseWinsOverClipboardAndCodeAtCursorStaysQuiet() {
        clipboard = "222222";
        List<GboardSmartSuggestionChip> chips = detect("code 111111");
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("otp:typed:111111", chips.get(0).getId());
        Assert.assertEquals("111111", chips.get(0).getInsertText());

        clipboard = "482913";
        assertEmpty("482913");    // the code already sits at the cursor
        assertEmpty("  482913 "); // ...even with surrounding whitespace

        // A different code than the one at the cursor is still worth offering.
        List<GboardSmartSuggestionChip> other = detect("999999");
        Assert.assertEquals(1, other.size());
        Assert.assertEquals("482913", other.get(0).getInsertText());
    }

    @Test
    public void appliedClipboardContentIsSuppressedUntilReset() {
        clipboard = "482913";
        detector.onChipApplied(detect("").get(0));
        assertEmpty("hello"); // same clipboard content: no repeat offer

        clipboard = "555666"; // a fresh clipboard value may appear again
        List<GboardSmartSuggestionChip> changed = detect("");
        Assert.assertEquals(1, changed.size());
        Assert.assertEquals("555666", changed.get(0).getInsertText());

        clipboard = "482913"; // the applied value stays suppressed
        assertEmpty("");

        detector.resetTransientState(); // window hidden or input start
        List<GboardSmartSuggestionChip> again = detect("");
        Assert.assertEquals(1, again.size());
        Assert.assertEquals("482913", again.get(0).getInsertText());
    }

    @Test
    public void suppressionSetIsBounded() {
        for (int index = 0; index < 17; index++) {
            clipboard = String.format(Locale.ROOT, "6%05d", index);
            detector.onChipApplied(detect("").get(0));
        }
        clipboard = "600000"; // first applied value was evicted from the bounded set
        Assert.assertEquals(1, detect("").size());
        clipboard = "600016"; // most recent value is still suppressed
        assertEmpty("");
    }

    @Test
    public void runtimeGateSkipsSensitiveAndIncognitoSessions() {
        // The OTP detector only ever runs behind this gate: password fields and
        // incognito sessions never reach clipboard scanning.
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(true, true, false));
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(true, false, true));
        Assert.assertFalse(GboardSmartSuggestionsRuntime.skipDetection(true, false, false));
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(false, false, false));
    }

    @Test
    public void detectorIsOffByDefaultAndRegistered() {
        Assert.assertFalse(GboardSmartSuggestionsSettings.defaultDetectorEnabled("otp"));
        Assert.assertTrue(GboardSmartSuggestionsSettings.defaultDetectorEnabled("date_time"));
        Assert.assertTrue(GboardSmartSuggestionsSettings.defaultDetectorEnabled(null));

        Application context = RuntimeEnvironment.getApplication();
        Assert.assertFalse(detector.isEnabled(context));
        Assert.assertFalse(detector.isEnabled(null));

        boolean registered = false;
        for (SuggestionDetector candidate : GboardSmartSuggestionsRegistry.detectors()) {
            registered |= OtpDetector.ID.equals(candidate.id());
        }
        Assert.assertTrue("otp detector missing from the registry", registered);
    }

    @Test
    public void detectionChangesNoPreferences() {
        Application context = RuntimeEnvironment.getApplication();
        SharedPreferences preferences = context.getSharedPreferences(
                GboardSmartSuggestionsSettings.PREF_FILE, Context.MODE_PRIVATE);
        Map<String, ?> before = new HashMap<>(preferences.getAll());

        clipboard = "482913";
        detector.detect(context, input("hello"));
        detector.resetTransientState();

        Assert.assertEquals(before, preferences.getAll());
    }

    @Test
    public void detectorSourceNeverLogsPersistsOrWritesTheClipboard() throws Exception {
        String source = new String(Files.readAllBytes(Path.of(
                "src/main/java/dev/jason/gboardpatches/extension/smartsuggestions/"
                        + "OtpDetector.java")), StandardCharsets.UTF_8);
        Assert.assertFalse("logs", source.contains("Log."));
        Assert.assertFalse("prefs", source.contains("SharedPreferences"));
        Assert.assertFalse("stdout", source.contains("System.out"));
        Assert.assertFalse("stack traces", source.contains("printStackTrace"));
        Assert.assertFalse("clipboard writes", source.contains("setPrimaryClip"));
    }

    @Test
    public void otpStringsCoverAllTwentyLocales() throws Exception {
        String xml = new String(Files.readAllBytes(Path.of(
                "src/main/settings-text/gboard_settings_text.xml")),
                StandardCharsets.UTF_8);
        for (String name : List.of(
                "gboard_patches_smart_suggestions_detector_otp_title",
                "gboard_patches_smart_suggestions_detector_otp_summary",
                "gboard_patches_smart_suggestions_detector_otp_warning")) {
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
}
