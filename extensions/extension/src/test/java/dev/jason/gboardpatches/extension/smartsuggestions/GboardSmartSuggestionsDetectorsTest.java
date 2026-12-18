package dev.jason.gboardpatches.extension.smartsuggestions;

import org.junit.Assert;
import org.junit.Test;

import java.util.List;
import java.util.Locale;

public final class GboardSmartSuggestionsDetectorsTest {
    private final DateTimeDetector dateTime = new DateTimeDetector();
    private final ConversionDetector conversion = new ConversionDetector();
    private final ContactTidyDetector tidy = new ContactTidyDetector();

    private static GboardSmartSuggestionsInput input(String text) {
        return new GboardSmartSuggestionsInput(text, Locale.US, null);
    }

    @Test
    public void relativeDateExpandsOnceAndStopsMatching() {
        List<GboardSmartSuggestionChip> chips = dateTime.detect(null, input("call me tomorrow"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("date_time:tomorrow", chips.get(0).getId());
        Assert.assertEquals(8, chips.get(0).getReplaceLength());
        Assert.assertFalse(chips.get(0).getInsertText().isEmpty());

        // Applying the chip removes the trigger, so no chip reappears.
        String applied = "call me " + chips.get(0).getInsertText();
        Assert.assertTrue(dateTime.detect(null, input(applied)).isEmpty());
    }

    @Test
    public void unambiguousTwentyFourHourTimeConvertsAndAmbiguousDoesNot() {
        List<GboardSmartSuggestionChip> chips = dateTime.detect(null, input("meet at 15:30"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("date_time:time:15:30", chips.get(0).getId());
        Assert.assertEquals(5, chips.get(0).getReplaceLength());

        Assert.assertTrue(dateTime.detect(null, input("meet at 3:30")).isEmpty());
        Assert.assertTrue(dateTime.detect(null, input("15:99")).isEmpty());
    }

    @Test
    public void lengthAndTemperatureConvertWithIdempotentTailMatch() {
        List<GboardSmartSuggestionChip> chips = conversion.detect(null, input("about5 km"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("3.11 mi", chips.get(0).getInsertText());
        Assert.assertEquals(4, chips.get(0).getReplaceLength());

        List<GboardSmartSuggestionChip> temperature = conversion.detect(null, input("100 c"));
        Assert.assertEquals(1, temperature.size());
        Assert.assertEquals("212 °F", temperature.get(0).getInsertText());

        // Bare unit letters never match mid-word.
        Assert.assertTrue(conversion.detect(null, input("5 min")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 inch")).isEmpty());
    }

    @Test
    public void emailLowercasingIsIdempotent() {
        List<GboardSmartSuggestionChip> chips = tidy.detect(null, input("Mail John.DOE@Example.COM"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("john.doe@example.com", chips.get(0).getInsertText());

        Assert.assertTrue(tidy.detect(null, input("Mail john.doe@example.com")).isEmpty());
    }

    @Test
    public void urlTrackingParametersAreStrippedOnce() {
        String dirty = "https://example.com/a?utm_source=x&id=7&fbclid=abc";
        List<GboardSmartSuggestionChip> chips = tidy.detect(null, input(dirty));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("https://example.com/a?id=7", chips.get(0).getInsertText());

        Assert.assertTrue(
                tidy.detect(null, input("https://example.com/a?id=7")).isEmpty());
    }

    @Test
    public void phoneNumberCompactsToDigitsAndStaysStable() {
        List<GboardSmartSuggestionChip> chips = tidy.detect(null, input("call +7 (912) 345-67-89"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("+79123456789", chips.get(0).getInsertText());

        Assert.assertTrue(tidy.detect(null, input("call +79123456789")).isEmpty());
    }
}
