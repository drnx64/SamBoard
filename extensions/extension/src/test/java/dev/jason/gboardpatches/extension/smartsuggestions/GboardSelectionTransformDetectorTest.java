package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.view.inputmethod.InputConnection;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Selection transforms: table results, gating, and the runtime replacement path. */
@RunWith(RobolectricTestRunner.class)
public final class GboardSelectionTransformDetectorTest {
    private static final String ID = "selection_transform:";

    private final SelectionTransformDetector transforms = new SelectionTransformDetector();
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
    }

    private static GboardSmartSuggestionsInput selected(String text) {
        return new GboardSmartSuggestionsInput("typed ", Locale.US, null, text, true);
    }

    private List<GboardSmartSuggestionChip> detect(String selection) {
        return transforms.detect(context, selected(selection));
    }

    private static GboardSmartSuggestionChip chip(List<GboardSmartSuggestionChip> chips,
            String key) {
        String wanted = ID + key;
        for (GboardSmartSuggestionChip candidate : chips) {
            if (candidate.getId().equals(wanted)) {
                return candidate;
            }
        }
        throw new AssertionError("missing chip " + wanted + " among " + ids(chips));
    }

    private static List<String> ids(List<GboardSmartSuggestionChip> chips) {
        List<String> names = new ArrayList<>();
        for (GboardSmartSuggestionChip candidate : chips) {
            names.add(candidate.getId());
        }
        return names;
    }

    private static void assertIds(List<GboardSmartSuggestionChip> chips, String... keys) {
        List<String> expected = new ArrayList<>();
        for (String key : keys) {
            expected.add(ID + key);
        }
        Assert.assertEquals(expected, ids(chips));
    }

    @Test
    public void caseTransformsCoverUpperLowerTitleAndSentence() {
        // Underscore keeps URL encode a no-op, so all four case chips surface.
        List<GboardSmartSuggestionChip> chips = detect("HELLO_world");
        assertIds(chips, "upper", "lower", "title", "sentence");
        Assert.assertEquals("HELLO_WORLD", chip(chips, "upper").getInsertText());
        Assert.assertEquals("hello_world", chip(chips, "lower").getInsertText());
        Assert.assertEquals("Hello_World", chip(chips, "title").getInsertText());
        Assert.assertEquals("Hello_world", chip(chips, "sentence").getInsertText());
        for (GboardSmartSuggestionChip candidate : chips) {
            Assert.assertTrue(candidate.isReplaceSelection());
            Assert.assertEquals(0, candidate.getReplaceLength());
        }
    }

    @Test
    public void whitespaceTransformsTidySpacesAndLineBreaks() {
        assertIds(detect("a  b"), "url_encode", "upper", "sentence", "collapse_spaces");
        Assert.assertEquals("a b", chip(detect("a  b"), "collapse_spaces").getInsertText());

        List<GboardSmartSuggestionChip> lines = detect("a\nb");
        assertIds(lines, "url_encode", "upper", "strip_line_breaks", "join_lines");
        Assert.assertEquals("ab", chip(lines, "strip_line_breaks").getInsertText());
        Assert.assertEquals("a b", chip(lines, "join_lines").getInsertText());

        assertIds(detect(" hi "), "url_encode", "upper", "title", "trim");
        Assert.assertEquals("hi", chip(detect(" hi "), "trim").getInsertText());
    }

    @Test
    public void urlAndJsonTransformsEncodeDecodeAndFormat() {
        List<GboardSmartSuggestionChip> slashed = detect("a b/c");
        assertIds(slashed, "url_encode", "upper", "sentence");
        Assert.assertEquals("a+b%2Fc", chip(slashed, "url_encode").getInsertText());

        List<GboardSmartSuggestionChip> encoded = detect("a%20b");
        Assert.assertEquals("a b", chip(encoded, "url_decode").getInsertText());

        List<GboardSmartSuggestionChip> unicode = detect("%C3%A9");
        Assert.assertEquals("é", chip(unicode, "url_decode").getInsertText());

        String pretty = "{\n  \"a\": 1\n}";
        List<GboardSmartSuggestionChip> json = detect(pretty);
        assertIds(json, "pretty_json", "minify_json", "url_encode", "upper");
        Assert.assertEquals("{\n    \"a\": 1\n}", chip(json, "pretty_json").getInsertText());
        Assert.assertEquals("{\"a\":1}", chip(json, "minify_json").getInsertText());

        // Plain prose is not JSON, so no formatting chips are offered for it.
        for (GboardSmartSuggestionChip candidate : detect("plain text")) {
            Assert.assertFalse(candidate.getId().endsWith("_json"));
        }
    }

    @Test
    public void unicodeSurvivesCaseTransforms() {
        List<GboardSmartSuggestionChip> chips = detect("café");
        Assert.assertEquals("CAFÉ", chip(chips, "upper").getInsertText());
        Assert.assertEquals("Café", chip(chips, "title").getInsertText());
    }

    @Test
    public void noopAndDuplicateResultsAreSuppressed() {
        List<GboardSmartSuggestionChip> chips = detect("hello");
        // lower, trim, collapse, url encode/decode and sentence all agree with the input
        // or with an earlier chip, so only two chips remain.
        assertIds(chips, "upper", "title");
        for (GboardSmartSuggestionChip candidate : chips) {
            Assert.assertNotEquals("hello", candidate.getInsertText());
        }

        Assert.assertTrue(detect("").isEmpty());
        Assert.assertTrue(transforms.detect(context,
                new GboardSmartSuggestionsInput("typed ", Locale.US, null, "hello", false))
                .isEmpty());
    }

    @Test
    public void chipCountIsCappedAtFourInPriorityOrder() {
        List<GboardSmartSuggestionChip> capped = detect("a\nb");
        Assert.assertEquals(4, capped.size());
        // JSON and URL beat case, case beats whitespace; the cap never overflows.
        Assert.assertTrue(capped.size() <= 4);
    }

    @Test
    public void selectionGatesTailDetectorsAndClearingRestoresThem() {
        List<SuggestionDetector> detectors =
                List.of(new ConversionDetector(), new SelectionTransformDetector());

        GboardSmartSuggestionsInput withSelection =
                new GboardSmartSuggestionsInput("5 km", Locale.US, null, "Hi", true);
        List<GboardSmartSuggestionChip> whileSelected =
                GboardSmartSuggestionsRuntime.detect(context, withSelection, detectors);
        for (GboardSmartSuggestionChip candidate : whileSelected) {
            Assert.assertFalse("tail detector ran during a selection: " + candidate.getId(),
                    candidate.getId().startsWith("conversion:"));
        }
        Assert.assertEquals("hi", chip(whileSelected, "lower").getInsertText());

        GboardSmartSuggestionsInput cleared =
                new GboardSmartSuggestionsInput("5 km", Locale.US, null, "", false);
        List<GboardSmartSuggestionChip> afterClear =
                GboardSmartSuggestionsRuntime.detect(context, cleared, detectors);
        String conversionInsert = null;
        for (GboardSmartSuggestionChip candidate : afterClear) {
            if (candidate.getId().startsWith("conversion:")) {
                conversionInsert = candidate.getInsertText();
            }
        }
        Assert.assertEquals("tail detector stayed silent after the selection was cleared",
                "3.11 mi", conversionInsert);
        Assert.assertTrue(transforms.detect(context, cleared).isEmpty());
    }

    @Test
    public void onlySelectionAwareDetectorsClaimARunDuringSelection() {
        Assert.assertTrue(transforms.runsWithSelection());
        Assert.assertFalse(new ConversionDetector().runsWithSelection());
        Assert.assertFalse(new DateTimeDetector().runsWithSelection());
        Assert.assertFalse(new ContactTidyDetector().runsWithSelection());
        Assert.assertFalse(new SnippetDetector().runsWithSelection());
    }

    @Test
    public void sensitiveAndIncognitoStatesSkipDetectionEntirely() {
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(true, true, false));
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(true, false, true));
        Assert.assertTrue(GboardSmartSuggestionsRuntime.skipDetection(false, false, false));
        Assert.assertFalse(GboardSmartSuggestionsRuntime.skipDetection(true, false, false));
    }

    @Test
    public void selectionChipsReplaceTheSelectionWithoutDeletingCursorText() {
        RecordingConnection selectionPath = new RecordingConnection();
        GboardSmartSuggestionChip selectionChip = new GboardSmartSuggestionChip(
                "selection_transform:upper", "UPPER", "HELLO", 0, true);
        GboardSmartSuggestionsRuntime.commitChip(selectionPath.connection, selectionChip);

        Assert.assertEquals(List.of("beginBatchEdit", "commitText", "endBatchEdit"),
                selectionPath.calls);
        Assert.assertEquals(List.of("HELLO", 1), selectionPath.arguments.get(1));

        RecordingConnection tailPath = new RecordingConnection();
        GboardSmartSuggestionChip tailChip = new GboardSmartSuggestionChip(
                "conversion", "mi", "3.11 mi", 4);
        GboardSmartSuggestionsRuntime.commitChip(tailPath.connection, tailChip);

        Assert.assertEquals(List.of("beginBatchEdit", "deleteSurroundingText",
                "commitText", "endBatchEdit"), tailPath.calls);
        Assert.assertEquals(List.of(4, 0), tailPath.arguments.get(1));
        Assert.assertEquals(List.of("3.11 mi", 1), tailPath.arguments.get(2));
    }

    @Test
    public void applyingASelectionChipLeavesNoTextToStayQuietAbout() {
        GboardSmartSuggestionChip selectionChip = new GboardSmartSuggestionChip(
                "selection_transform:upper", "UPPER", "HELLO", 0, true);
        Assert.assertNull(GboardSmartSuggestionsRuntime.nextAppliedText(selectionChip));

        GboardSmartSuggestionChip tailChip = new GboardSmartSuggestionChip(
                "conversion", "mi", "3.11 mi", 4);
        Assert.assertEquals("3.11 mi",
                GboardSmartSuggestionsRuntime.nextAppliedText(tailChip));
        Assert.assertNull(GboardSmartSuggestionsRuntime.nextAppliedText(null));
    }

    /** Records every InputConnection call so the write path can be asserted exactly. */
    private static final class RecordingConnection {
        final List<String> calls = new ArrayList<>();
        final List<List<Object>> arguments = new ArrayList<>();
        final InputConnection connection = (InputConnection) Proxy.newProxyInstance(
                RecordingConnection.class.getClassLoader(),
                new Class<?>[]{InputConnection.class},
                (proxy, method, args) -> {
                    calls.add(method.getName());
                    List<Object> recorded = new ArrayList<>();
                    if (args != null) {
                        for (Object argument : args) {
                            recorded.add(argument);
                        }
                    }
                    arguments.add(recorded);
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) {
                        return false;
                    }
                    if (returnType == int.class) {
                        return 0;
                    }
                    if (returnType == long.class) {
                        return 0L;
                    }
                    return null;
                });
    }
}
