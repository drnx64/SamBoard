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
        Assert.assertTrue(conversion.detect(null, input("5 inch")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 minutes")).isEmpty());

        // min is a real unit, not a mid-word fragment.
        List<GboardSmartSuggestionChip> minutes = conversion.detect(null, input("5 min"));
        Assert.assertEquals(1, minutes.size());
        Assert.assertEquals("0.08333 h", minutes.get(0).getInsertText());
    }

    @Test
    public void requiredExampleConversionsRenderExactly() {
        assertConversion("2 m^3", "2000 L");
        assertConversion("100 km/h", "62.14 mph");
        assertConversion("4 GiB", "4.29 GB");
        assertConversion("90 min", "1.5 h");
        assertConversion("2 bar", "29.01 psi");
    }

    @Test
    public void everyDimensionConvertsThroughItsPreferredTarget() {
        assertConversion("5 mm", "0.1969 in");        // length
        assertConversion("7 oz", "198.4 g");          // mass
        assertConversion("32 °F", "0 °C");            // temperature (affine)
        assertConversion("1 gal", "3.79 L");          // volume (US gallon)
        assertConversion("1 acre", "0.4047 ha");      // area
        assertConversion("60 mph", "96.56 km/h");     // speed
        assertConversion("1 TB", "0.9095 TiB");       // data
        assertConversion("2 days", "48 h");           // time
        assertConversion("1000 J", "239 cal");        // energy
        assertConversion("2 kW", "2.68 hp");          // power
        assertConversion("1 atm", "1.01 bar");        // pressure
    }

    @Test
    public void exponentAndSuperscriptSpellingsConvert() {
        assertConversion("2 m³", "2000 L");
        assertConversion("2 m3", "2000 L");
        assertConversion("1 ft²", "0.0929 m²");
        assertConversion("1 cm^2", "0.155 in²");
    }

    @Test
    public void pluralAndWordAliasesMatch() {
        assertConversion("5 mins", "0.08333 h");
        assertConversion("2 hrs", "120 min");
        assertConversion("3 weeks", "21 day");
        assertConversion("6 secs", "0.1 min");
    }

    @Test
    public void unitSymbolsAreCaseSensitive() {
        // Mega, millilitre-in-upper-case, and lower-case binary units are not defined.
        Assert.assertTrue(conversion.detect(null, input("5 KM")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 ML")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 MI")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 giB")).isEmpty());

        // l and L are both the litre, m is metre, t is tonne.
        assertConversion("2 l", "0.5283 gal");
        assertConversion("2 L", "0.5283 gal");
        assertConversion("3 t", "6614 lb");
        assertConversion("5 m", "16.4 ft");
    }

    @Test
    public void ounceAndFluidOunceAreDistinctUnits() {
        assertConversion("5 oz", "141.7 g");
        assertConversion("5 fl oz", "147.9 ml");
        assertConversion("5 floz", "147.9 ml");
    }

    @Test
    public void signedAndCommaDecimalsConvertWithOrWithoutSpace() {
        assertConversion("-40 °C", "-40 °F");
        assertConversion("5,5 km", "3.42 mi");
        assertConversion("5km", "3.11 mi");
    }

    @Test
    public void invalidValuesAndUnknownUnitsStayQuiet() {
        Assert.assertTrue(conversion.detect(null, input("")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("km")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("abc km")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 ..km")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 parsec")).isEmpty());
    }

    @Test
    public void currencyNeverConverts() {
        Assert.assertTrue(conversion.detect(null, input("$5")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("5 USD")).isEmpty());
        Assert.assertTrue(conversion.detect(null, input("100 EUR")).isEmpty());
    }

    @Test
    public void applyingTheOutputDoesNotImmediatelyOfferTheReverseConversion() {
        List<GboardSmartSuggestionChip> chips = conversion.detect(null, input("about5 km"));
        Assert.assertEquals(1, chips.size());
        String applied = chips.get(0).getInsertText();

        // The detector alone would offer the reverse conversion on the applied text...
        Assert.assertFalse(conversion.detect(null, input("about " + applied)).isEmpty());

        // ...but the runtime stays quiet while the inserted text sits at the cursor,
        // and wakes up as soon as the user types beyond it.
        Assert.assertTrue(GboardSmartSuggestionsRuntime.suppressForAppliedText(
                applied, "about " + applied));
        Assert.assertFalse(GboardSmartSuggestionsRuntime.suppressForAppliedText(
                applied, "about " + applied + "!"));
        Assert.assertFalse(GboardSmartSuggestionsRuntime.suppressForAppliedText(
                null, "about " + applied));
    }

    private void assertConversion(String text, String expectedInsert) {
        List<GboardSmartSuggestionChip> chips = conversion.detect(null, input(text));
        Assert.assertEquals("chips for " + text, 1, chips.size());
        Assert.assertEquals("insert for " + text, expectedInsert, chips.get(0).getInsertText());
        Assert.assertEquals("replace length for " + text,
                text.length(), chips.get(0).getReplaceLength());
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
