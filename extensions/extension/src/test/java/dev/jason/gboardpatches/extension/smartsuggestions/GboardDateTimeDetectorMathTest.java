package dev.jason.gboardpatches.extension.smartsuggestions;

import org.junit.Assert;
import org.junit.Test;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Fixed-clock tables for the date/time detector: zone conversions, relative math,
 * weekday combos, explicit dates, rejections, and idempotency of every emitted chip.
 */
public final class GboardDateTimeDetectorMathTest {
    private static final TimeZone NEW_YORK = TimeZone.getTimeZone("America/New_York");

    /** Saturday, 19 December 2026, 10:00 EST. */
    private final DateTimeDetector detector = at(2026, 12, 19, 10, 0);

    private static DateTimeDetector at(int year, int month, int day, int hour, int minute) {
        Calendar clock = Calendar.getInstance(NEW_YORK);
        clock.clear();
        clock.set(year, month - 1, day, hour, minute, 0);
        return new DateTimeDetector(clock.getTimeInMillis(), NEW_YORK);
    }

    private static GboardSmartSuggestionsInput input(String text) {
        return new GboardSmartSuggestionsInput(text, Locale.US, null);
    }

    /** CLDR/ICU put a no-break space before AM/PM; tables use a plain space. */
    private static String normalize(String rendered) {
        return rendered.replace(' ', ' ').replace(' ', ' ');
    }

    /** Asserts the chip, then proves applying it cannot re-offer it. */
    private void assertChip(String text, String expectedInsert, int expectedReplaceLength) {
        List<GboardSmartSuggestionChip> chips = detector.detect(null, input(text));
        Assert.assertEquals("chips for " + text, 1, chips.size());
        GboardSmartSuggestionChip chip = chips.get(0);
        Assert.assertEquals("insert for " + text, expectedInsert,
                normalize(chip.getInsertText()));
        Assert.assertEquals("replace length for " + text,
                expectedReplaceLength, chip.getReplaceLength());

        String applied = text.substring(0, text.length() - expectedReplaceLength)
                + chip.getInsertText();
        Assert.assertTrue("re-triggered by applied text: " + applied,
                detector.detect(null, input(applied)).isEmpty());
    }

    private void assertQuiet(String text) {
        Assert.assertTrue("expected no chip for " + text,
                detector.detect(null, input(text)).isEmpty());
    }

    @Test
    public void zoneTimesConvertIntoTheLocalZone() {
        assertChip("meet at 9am PST", "12:00 PM", 7);
        assertChip("9:30 pm CET", "3:30 PM", 11);
        assertChip("15:00 GMT+2", "8:00 AM", 11);
        assertChip("09:00 UTC", "4:00 AM", 9);
        assertChip("midnight EST", "12:00 AM", 12);
        assertChip("noon PST", "3:00 PM", 8);
    }

    @Test
    public void explicitTargetZoneIsLabelledAndDatesAppearAcrossMidnight() {
        assertChip("9am PST to CET", "6:00 PM (CET)", 14);
        assertChip("11pm EST to JST", "1:00 PM (JST)", 15);
        assertChip("11pm PST", "Dec 20, 2026, 2:00 AM", 8);
        assertChip("11pm PST to CET", "Dec 20, 2026, 8:00 AM (CET)", 15);
    }

    @Test
    public void relativeMathBecomesAnAbsoluteLocalTime() {
        assertChip("in 30 min", "10:30 AM", 9);
        assertChip("in 2 hours", "12:00 PM", 10);
        assertChip("in 3 days", "Dec 22, 2026, 10:00 AM", 9);
        assertChip("2 hours ago", "8:00 AM", 11);
        assertChip("in 1 week", "Dec 26, 2026, 10:00 AM", 9);
        assertChip("45 seconds ago", "9:59 AM", 14);
    }

    @Test
    public void weekdayAndDayCombosBecomeFullDateTimes() {
        assertChip("tomorrow 18:00", "Dec 20, 2026, 6:00 PM", 14);
        assertChip("next friday 3pm", "Dec 25, 2026, 3:00 PM", 15);
        assertChip("friday at 5pm", "Dec 25, 2026, 5:00 PM", 13);
        assertChip("today 9pm", "Dec 19, 2026, 9:00 PM", 9);
    }

    @Test
    public void explicitDatesRenderAsLocalizedDateTimes() {
        assertChip("due 2026-12-25 09:30", "Dec 25, 2026, 9:30 AM", 16);
        assertChip("on 25.12 10:00", "Dec 25, 2026, 10:00 AM", 11);
        assertChip("party Dec 25 10am", "Dec 25, 2026, 10:00 AM", 11);
    }

    @Test
    public void ambiguousOrInvalidValuesStayQuiet() {
        assertQuiet("meet at 9 PST");       // bare hour: 9am or 9pm?
        assertQuiet("9am xyz");             // unknown zone
        assertQuiet("in 5 parsecs");        // unknown unit
        assertQuiet("5.12 10:00");          // day/month order could go either way
        assertQuiet("2026-13-25 09:30");    // month 13
        assertQuiet("2026-12-32 09:30");    // day 32
        assertQuiet("friday at 5");         // bare hour after a weekday
        assertQuiet("tomorrow 25:00");      // hour 25
        assertQuiet("Dec 25 10");           // no minutes and no meridiem
        assertQuiet("15:99");               // minutes 99
        assertQuiet("meet at 3:30");        // ambiguous bare hour
        assertQuiet("");
    }

    @Test
    public void zoneAbbreviationsUseFixedOffsetsAllYear() {
        // July: US zones observe daylight time, but the abbreviation table is fixed,
        // so "PST" stays at UTC-8 and the chip reads 1:00 PM EDT, not 12:00 PM.
        DateTimeDetector summer = at(2026, 7, 19, 10, 0);
        List<GboardSmartSuggestionChip> chips = summer.detect(null, input("9am PST"));
        Assert.assertEquals(1, chips.size());
        Assert.assertEquals("1:00 PM", normalize(chips.get(0).getInsertText()));
        Assert.assertTrue(summer.detect(null, input("1:00 PM")).isEmpty());
    }
}
