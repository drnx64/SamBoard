package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.Locale;

@RunWith(RobolectricTestRunner.class)
public final class GboardSnippetsSettingsTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        SharedPreferences preferences = GboardSnippetsSettings.prefs(context);
        Assert.assertNotNull(preferences);
        preferences.edit().clear().commit();
    }

    @Test
    public void snippetsRoundTripReplaceAndDelete() {
        GboardSnippetsSettings.Snippet first =
                new GboardSnippetsSettings.Snippet("sig", "Best regards", true);
        GboardSnippetsSettings.Snippet second =
                new GboardSnippetsSettings.Snippet("addr", "1 Main St", true);
        Assert.assertTrue(GboardSnippetsSettings.saveSnippet(context, null, first));
        Assert.assertTrue(GboardSnippetsSettings.saveSnippet(context, null, second));

        List<GboardSnippetsSettings.Snippet> read = GboardSnippetsSettings.readSnippets(context);
        Assert.assertEquals(2, read.size());
        Assert.assertEquals("sig", read.get(0).trigger);

        GboardSnippetsSettings.Snippet replaced =
                new GboardSnippetsSettings.Snippet("sig", "Sent from my phone", true);
        Assert.assertTrue(GboardSnippetsSettings.saveSnippet(context, first, replaced));
        read = GboardSnippetsSettings.readSnippets(context);
        Assert.assertEquals(2, read.size());
        Assert.assertEquals("Sent from my phone", read.get(1).body);

        Assert.assertTrue(GboardSnippetsSettings.deleteSnippet(context, replaced));
        Assert.assertEquals(1, GboardSnippetsSettings.readSnippets(context).size());
        Assert.assertFalse(GboardSnippetsSettings.deleteSnippet(context, replaced));
    }

    @Test
    public void invalidTriggersAndBodiesAreRejected() {
        Assert.assertFalse(GboardSnippetsSettings.isValidTrigger("has space"));
        Assert.assertFalse(GboardSnippetsSettings.isValidTrigger(""));
        StringBuilder longTrigger = new StringBuilder();
        for (int index = 0; index < 65; index++) {
            longTrigger.append('x');
        }
        Assert.assertFalse(GboardSnippetsSettings.isValidTrigger(longTrigger.toString()));
        Assert.assertTrue(GboardSnippetsSettings.isValidTrigger("ok_word-1"));

        Assert.assertFalse(GboardSnippetsSettings.saveSnippet(context, null,
                new GboardSnippetsSettings.Snippet("bad trigger", "body", true)));
        Assert.assertFalse(GboardSnippetsSettings.saveSnippet(context, null,
                new GboardSnippetsSettings.Snippet("ok", "   ", true)));
        Assert.assertTrue(GboardSnippetsSettings.readSnippets(context).isEmpty());
    }

    @Test
    public void variablesExpandAndUnknownNamesStayLiteral() {
        Assert.assertTrue(GboardSnippetsSettings.saveVariablesRaw(
                context, "sign=Sam\naddr=1 Main St"));
        Assert.assertEquals("Sam", GboardSnippetsSettings.expand(
                context, "{sign}", input("ignored"), ""));

        String expanded = GboardSnippetsSettings.expand(
                context, "Hi {unknown}, typed:{typed} app:{app}", input("ignored"), "hello ");
        Assert.assertTrue("actual=[" + expanded + "]",
                expanded.startsWith("Hi {unknown}, typed:hello  app:"));
        Assert.assertFalse(expanded.contains("{typed}"));
    }

    @Test
    public void dateAndTimeVariablesResolve() {
        String body = GboardSnippetsSettings.expand(context, "{date} {time}", input(""), "");
        Assert.assertFalse(body.contains("{date}"));
        Assert.assertFalse(body.contains("{time}"));
        Assert.assertFalse(body.trim().isEmpty());
    }

    @Test
    public void detectorExpandsTriggerAndStopsAfterApply() {
        GboardSnippetsSettings.saveSnippet(context, null,
                new GboardSnippetsSettings.Snippet("sig", "Best regards, {sign}", true));
        GboardSnippetsSettings.saveVariablesRaw(context, "sign=Sam");

        SnippetDetector detector = new SnippetDetector();
        List<GboardSmartSuggestionChip> chips = detector.detect(
                context, new GboardSmartSuggestionsInput("see ya sig", Locale.US, null));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("snippet:sig", chips.get(0).getId());
        Assert.assertEquals("Best regards, Sam", chips.get(0).getInsertText());
        Assert.assertEquals(3, chips.get(0).getReplaceLength());

        // After applying, the tail word belongs to the body, so no chip reappears.
        Assert.assertTrue(detector.detect(context,
                new GboardSmartSuggestionsInput("see ya Best regards, Sam", Locale.US, null))
                .isEmpty());
    }

    @Test
    public void disabledSnippetsAreIgnored() {
        GboardSnippetsSettings.saveSnippet(context, null,
                new GboardSnippetsSettings.Snippet("sig", "body", false));
        SnippetDetector detector = new SnippetDetector();
        Assert.assertTrue(detector.detect(context,
                new GboardSmartSuggestionsInput("sig", Locale.US, null)).isEmpty());
    }

    private static GboardSmartSuggestionsInput input(String text) {
        return new GboardSmartSuggestionsInput(text, Locale.US, null);
    }
}
