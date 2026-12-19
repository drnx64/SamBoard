package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tail matches for dates, times, time-zone conversions, and relative math.
 *
 * <p>The clock and zone are injectable so tests stay deterministic; production uses the
 * device clock and default zone. Zone abbreviations carry fixed offsets on purpose:
 * DST rules are not modelled, which keeps "9am PST" stable all year.</p>
 *
 * <p>Every chip renders a complete value whose text cannot match these patterns again,
 * so applying a chip never immediately re-offers it.</p>
 */
final class DateTimeDetector implements SuggestionDetector {
    static final String ID = "date_time";

    private static final Map<String, Integer> RELATIVE_DAYS = Map.of(
            "today", 0,
            "tomorrow", 1,
            "yesterday", -1);

    private static final Map<String, Integer> WEEKDAYS = Map.of(
            "monday", Calendar.MONDAY,
            "tuesday", Calendar.TUESDAY,
            "wednesday", Calendar.WEDNESDAY,
            "thursday", Calendar.THURSDAY,
            "friday", Calendar.FRIDAY,
            "saturday", Calendar.SATURDAY,
            "sunday", Calendar.SUNDAY);

    private static final Map<String, Integer> MONTHS = Map.ofEntries(
            Map.entry("jan", 0), Map.entry("feb", 1), Map.entry("mar", 2),
            Map.entry("apr", 3), Map.entry("may", 4), Map.entry("jun", 5),
            Map.entry("jul", 6), Map.entry("aug", 7), Map.entry("sep", 8),
            Map.entry("oct", 9), Map.entry("nov", 10), Map.entry("dec", 11));

    /** Fixed offsets in minutes; DST is intentionally not modelled. */
    private static final Map<String, Integer> ZONE_OFFSETS;

    static {
        Map<String, Integer> zones = new HashMap<>();
        zones.put("utc", 0);
        zones.put("gmt", 0);
        zones.put("wet", 0);
        zones.put("pst", -480);   // US Pacific
        zones.put("mst", -420);   // US Mountain
        zones.put("cst", -360);   // US Central, not China or Central Europe
        zones.put("est", -300);   // US Eastern
        zones.put("ast", -240);
        zones.put("nst", -210);
        zones.put("bst", 60);
        zones.put("west", 60);
        zones.put("cet", 60);
        zones.put("cest", 120);
        zones.put("eet", 180);
        zones.put("eest", 180);
        zones.put("msk", 180);
        zones.put("gst", 240);
        zones.put("ist", 330);    // India Standard Time
        zones.put("sgt", 480);
        zones.put("hkt", 480);
        zones.put("jst", 540);
        zones.put("kst", 540);
        zones.put("aest", 600);
        zones.put("aedt", 660);
        zones.put("nzst", 720);
        zones.put("nzdt", 780);
        ZONE_OFFSETS = Map.copyOf(zones);
    }

    private static final Pattern TAIL_PHRASE = Pattern.compile(
            "(?i)(next week|next month|next year|next monday|next tuesday|next wednesday"
                    + "|next thursday|next friday|next saturday|next sunday"
                    + "|monday|tuesday|wednesday|thursday|friday|saturday|sunday"
                    + "|tomorrow|today|yesterday)\\z");

    private static final Pattern TAIL_TIME = Pattern.compile("(\\d{1,2}):(\\d{2})\\z");

    /** Free-form clock: "9:30 pm", "15:00", "9am". */
    private static final Pattern CLOCK = Pattern.compile(
            "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?");

    private static final String ZONE_TOKEN = "([a-z]{2,5}(?:[+-]\\d{1,2}(?::\\d{2})?)?)";

    /** "9am PST", "9:30 pm CET to GMT+2", "midnight EST", "15:00 UTC". */
    private static final Pattern TAIL_ZONE_TIME = Pattern.compile(
            "(?i)(midnight|noon|\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)\\s+" + ZONE_TOKEN
                    + "(?:\\s+to\\s+" + ZONE_TOKEN + ")?\\z");

    private static final Pattern ZONE_OFFSET = Pattern.compile(
            "([+-])(\\d{1,2})(?::(\\d{2}))?");

    private static final String UNIT =
            "seconds?|secs?|minutes?|mins?|hours?|hrs?|days?|weeks?|months?|years?";

    /** "in 30 min", "in 2 hours", "2 hours ago", "45 seconds ago". */
    private static final Pattern TAIL_RELATIVE = Pattern.compile(
            "(?i)(?:in\\s+(\\d+)\\s*(" + UNIT + ")"
                    + "|(\\d+)\\s*(" + UNIT + ")\\s+ago)\\z");

    /** "tomorrow 18:00", "next friday 3pm", "friday at 5pm", "today 9pm". */
    private static final Pattern TAIL_COMBINED = Pattern.compile(
            "(?i)(today|tomorrow|yesterday"
                    + "|next\\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)"
                    + "|monday|tuesday|wednesday|thursday|friday|saturday|sunday)"
                    + "(?:\\s+at)?\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\z");

    /** "2026-12-25 09:30". */
    private static final Pattern TAIL_ISO_DATE = Pattern.compile(
            "(\\d{4})-(\\d{1,2})-(\\d{1,2})\\s+(\\d{1,2}):(\\d{2})\\z");

    /** "25.12 10:00"; only accepted when the day/month order is unambiguous. */
    private static final Pattern TAIL_DOT_DATE = Pattern.compile(
            "(\\d{1,2})\\.(\\d{1,2})\\s+(\\d{1,2}):(\\d{2})\\z");

    /** "Dec 25 10am". The year stays out so this can never match a rendered date. */
    private static final Pattern TAIL_MONTH_DATE = Pattern.compile(
            "(?i)(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?"
                    + "(?:\\s+at)?\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\z");

    private final LongSupplier nowMillis;
    private final Supplier<TimeZone> zone;

    DateTimeDetector() {
        this(System::currentTimeMillis, TimeZone::getDefault);
    }

    /** Fixed clock and zone for deterministic tests. */
    DateTimeDetector(long nowMillis, TimeZone zone) {
        this(() -> nowMillis, () -> zone);
    }

    private DateTimeDetector(LongSupplier nowMillis, Supplier<TimeZone> zone) {
        this.nowMillis = nowMillis;
        this.zone = zone;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isEnabled(Context context) {
        return GboardSmartSuggestionsSettings.readDetectorEnabled(
                context, ID, GboardSmartSuggestionsSettings.DEFAULT_DETECTOR_ENABLED);
    }

    @Override
    public List<GboardSmartSuggestionChip> detect(Context context,
            GboardSmartSuggestionsInput input) {
        String text = input.getTextBeforeCursor();
        if (text.isEmpty()) {
            return List.of();
        }
        Locale locale = input.getLocale();
        // Most specific first; a textual match with an invalid value falls through so
        // "in 30 min" is not swallowed by the zone pattern looking at "min".
        GboardSmartSuggestionChip chip = zoneTimeChip(text, locale);
        if (chip == null) {
            chip = relativeChip(text, locale);
        }
        if (chip == null) {
            chip = combinedChip(text, locale);
        }
        if (chip == null) {
            chip = explicitDateChip(text, locale);
        }
        if (chip == null) {
            chip = phraseChip(text, locale);
        }
        if (chip == null) {
            chip = bareTimeChip(text, locale);
        }
        return chip == null ? List.of() : List.of(chip);
    }

    /** Converts a wall-clock time in one zone into the local zone, or an explicit target. */
    private GboardSmartSuggestionChip zoneTimeChip(String text, Locale locale) {
        Matcher matcher = TAIL_ZONE_TIME.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int[] clock = parseClock(matcher.group(1));
        if (clock == null) {
            return null;
        }
        Integer sourceOffset = resolveZone(matcher.group(2));
        if (sourceOffset == null) {
            return null;
        }
        Integer targetOffset = null;
        String targetLabel = null;
        if (matcher.group(3) != null) {
            targetOffset = resolveZone(matcher.group(3));
            if (targetOffset == null) {
                return null;
            }
            targetLabel = matcher.group(3).toUpperCase(Locale.ROOT);
        }

        long now = nowMillis.getAsLong();
        TimeZone sourceZone = fixedZone(sourceOffset);
        Calendar sourceNow = Calendar.getInstance(sourceZone);
        sourceNow.setTimeInMillis(now);

        Calendar sourceValue = Calendar.getInstance(sourceZone);
        sourceValue.clear();
        sourceValue.set(sourceNow.get(Calendar.YEAR), sourceNow.get(Calendar.MONTH),
                sourceNow.get(Calendar.DAY_OF_MONTH), clock[0], clock[1], 0);
        long instant = sourceValue.getTimeInMillis();

        TimeZone targetZone = targetOffset != null ? fixedZone(targetOffset) : zone.get();
        Calendar targetToday = Calendar.getInstance(targetZone);
        targetToday.setTimeInMillis(now);
        Calendar targetValue = Calendar.getInstance(targetZone);
        targetValue.setTimeInMillis(instant);
        boolean isToday = targetValue.get(Calendar.YEAR) == targetToday.get(Calendar.YEAR)
                && targetValue.get(Calendar.DAY_OF_YEAR)
                        == targetToday.get(Calendar.DAY_OF_YEAR);

        DateFormat format = isToday
                ? DateFormat.getTimeInstance(DateFormat.SHORT, locale)
                : DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT, locale);
        String rendered = format(format, instant, targetZone);
        if (targetLabel != null) {
            // Parentheses keep the label out of every pattern, so the chip is idempotent.
            rendered += " (" + targetLabel + ")";
        }
        return chip("zone:" + matcher.group(), rendered, matcher.group().length());
    }

    /** "in 30 min" and "2 hours ago" become an absolute local date and time. */
    private GboardSmartSuggestionChip relativeChip(String text, Locale locale) {
        Matcher matcher = TAIL_RELATIVE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        boolean ago = matcher.group(3) != null;
        String amountText = ago ? matcher.group(3) : matcher.group(1);
        String unit = (ago ? matcher.group(4) : matcher.group(2)).toLowerCase(Locale.ROOT);
        long amount;
        try {
            amount = Long.parseLong(amountText);
        } catch (NumberFormatException overflow) {
            return null;
        }
        if (amount > 100_000_000L) {
            return null;
        }
        int sign = ago ? -1 : 1;

        Calendar target = newCalendar();
        if (unit.startsWith("week")) {
            target.add(Calendar.DAY_OF_MONTH, sign * (int) (amount * 7));
        } else {
            int field = relativeField(unit);
            if (field < 0) {
                return null;
            }
            target.add(field, sign * (int) amount);
        }

        String rendered = renderNear(target.getTimeInMillis(), locale);
        return chip("relative:" + matcher.group(), rendered, matcher.group().length());
    }

    /** Weekday or relative day plus a clock: "friday at 5pm", "tomorrow 18:00". */
    private GboardSmartSuggestionChip combinedChip(String text, Locale locale) {
        Matcher matcher = TAIL_COMBINED.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        StringBuilder clockText = new StringBuilder(matcher.group(2));
        if (matcher.group(3) != null) {
            clockText.append(':').append(matcher.group(3));
        }
        if (matcher.group(4) != null) {
            clockText.append(' ').append(matcher.group(4));
        }
        int[] clock = parseClock(clockText.toString());
        if (clock == null) {
            return null;
        }

        String trigger = matcher.group(1).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        Calendar target = newCalendar();
        addTriggerDate(target, trigger);
        target.set(Calendar.HOUR_OF_DAY, clock[0]);
        target.set(Calendar.MINUTE, clock[1]);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        String rendered = format(DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT, locale),
                target.getTimeInMillis(), zone.get());
        return chip("datetime:" + matcher.group(), rendered, matcher.group().length());
    }

    private GboardSmartSuggestionChip explicitDateChip(String text, Locale locale) {
        GboardSmartSuggestionChip chip = isoDateChip(text, locale);
        if (chip == null) {
            chip = dotDateChip(text, locale);
        }
        if (chip == null) {
            chip = monthDateChip(text, locale);
        }
        return chip;
    }

    private GboardSmartSuggestionChip isoDateChip(String text, Locale locale) {
        Matcher matcher = TAIL_ISO_DATE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int year = Integer.parseInt(matcher.group(1));
        if (year < 1900 || year > 2999) {
            return null;
        }
        int[] clock = clock(Integer.parseInt(matcher.group(4)),
                Integer.parseInt(matcher.group(5)), true, null);
        if (clock == null) {
            return null;
        }
        Long instant = absolute(year,
                Integer.parseInt(matcher.group(2)) - 1,
                Integer.parseInt(matcher.group(3)), clock);
        if (instant == null) {
            return null;
        }
        return explicitChip(matcher, instant, locale);
    }

    private GboardSmartSuggestionChip dotDateChip(String text, Locale locale) {
        Matcher matcher = TAIL_DOT_DATE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int first = Integer.parseInt(matcher.group(1));
        int second = Integer.parseInt(matcher.group(2));
        int day;
        int month;
        if (first > 12 && second <= 12) {
            day = first;
            month = second;
        } else if (second > 12 && first <= 12) {
            month = first;
            day = second;
        } else {
            // "5.12" could be 5 December or 12 May; never guess.
            return null;
        }
        int[] clock = clock(Integer.parseInt(matcher.group(3)),
                Integer.parseInt(matcher.group(4)), true, null);
        if (clock == null) {
            return null;
        }
        Long instant = absolute(newCalendar().get(Calendar.YEAR), month - 1, day, clock);
        if (instant == null) {
            return null;
        }
        return explicitChip(matcher, instant, locale);
    }

    private GboardSmartSuggestionChip monthDateChip(String text, Locale locale) {
        Matcher matcher = TAIL_MONTH_DATE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        Integer month = MONTHS.get(matcher.group(1).toLowerCase(Locale.ROOT));
        if (month == null) {
            return null;
        }
        int[] clock = clock(Integer.parseInt(matcher.group(3)),
                matcher.group(4) != null ? Integer.parseInt(matcher.group(4)) : 0,
                matcher.group(4) != null, matcher.group(5));
        if (clock == null) {
            return null;
        }
        Long instant = absolute(newCalendar().get(Calendar.YEAR), month,
                Integer.parseInt(matcher.group(2)), clock);
        if (instant == null) {
            return null;
        }
        return explicitChip(matcher, instant, locale);
    }

    private GboardSmartSuggestionChip explicitChip(Matcher matcher, long instant,
            Locale locale) {
        String rendered = format(DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT, locale), instant, zone.get());
        return chip("date:" + matcher.group(), rendered, matcher.group().length());
    }

    /** Bare phrase such as "call me tomorrow"; unchanged behavior, now injectable. */
    private GboardSmartSuggestionChip phraseChip(String text, Locale locale) {
        Matcher phrase = TAIL_PHRASE.matcher(text);
        if (!phrase.find()) {
            return null;
        }
        String trigger = phrase.group(1).toLowerCase(Locale.ROOT);
        Calendar target = newCalendar();
        addTriggerDate(target, trigger);
        String rendered = format(DateFormat.getDateInstance(DateFormat.MEDIUM, locale),
                target.getTimeInMillis(), zone.get());
        return chip(trigger, rendered, trigger.length());
    }

    /** Only hour >= 13 is unambiguous, so "3:30" never gets a guessed AM/PM. */
    private GboardSmartSuggestionChip bareTimeChip(String text, Locale locale) {
        Matcher time = TAIL_TIME.matcher(text);
        if (!time.find()) {
            return null;
        }
        int hour = Integer.parseInt(time.group(1));
        int minute = Integer.parseInt(time.group(2));
        if (hour > 23 || minute > 59 || hour < 13) {
            return null;
        }
        String matched = time.group();
        Calendar value = newCalendar();
        value.set(Calendar.HOUR_OF_DAY, hour);
        value.set(Calendar.MINUTE, minute);
        value.set(Calendar.SECOND, 0);
        value.set(Calendar.MILLISECOND, 0);
        String rendered = format(DateFormat.getTimeInstance(DateFormat.SHORT, locale),
                value.getTimeInMillis(), zone.get());
        if (rendered.equalsIgnoreCase(matched)) {
            return null;
        }
        return chip("time:" + matched, rendered, matched.length());
    }

    private static GboardSmartSuggestionChip chip(String key, String rendered,
            int replaceLength) {
        return new GboardSmartSuggestionChip(
                "date_time:" + key, rendered, rendered, replaceLength);
    }

    /** Moves now onto the date named by a trigger (today, next friday, ...). */
    private void addTriggerDate(Calendar target, String trigger) {
        Integer relative = RELATIVE_DAYS.get(trigger);
        if (relative != null) {
            target.add(Calendar.DAY_OF_MONTH, relative);
            return;
        }
        if (trigger.startsWith("next ")) {
            String tail = trigger.substring(5);
            if ("week".equals(tail)) {
                target.add(Calendar.DAY_OF_MONTH, 7);
            } else if ("month".equals(tail)) {
                target.add(Calendar.MONTH, 1);
            } else if ("year".equals(tail)) {
                target.add(Calendar.YEAR, 1);
            } else {
                addNextWeekday(target, WEEKDAYS.get(tail), true);
            }
            return;
        }
        addNextWeekday(target, WEEKDAYS.get(trigger), false);
    }

    /** Bare weekday means the next occurrence including today; "next weekday" skips today. */
    private static void addNextWeekday(Calendar target, Integer weekday, boolean strict) {
        if (weekday == null) {
            return;
        }
        int delta = (weekday - target.get(Calendar.DAY_OF_WEEK) + 7) % 7;
        if (strict && delta == 0) {
            delta = 7;
        }
        target.add(Calendar.DAY_OF_MONTH, delta);
    }

    /** Date plus time on other days, bare time when the value lands today. */
    private String renderNear(long instant, Locale locale) {
        Calendar target = Calendar.getInstance(zone.get());
        target.setTimeInMillis(instant);
        Calendar now = newCalendar();
        boolean isToday = target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        DateFormat format = isToday
                ? DateFormat.getTimeInstance(DateFormat.SHORT, locale)
                : DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT, locale);
        return format(format, instant, zone.get());
    }

    /** "midnight"/"noon"/"9:30 pm" into 24h {hour, minute}; null when ambiguous. */
    private static int[] parseClock(String timeText) {
        String text = timeText.trim().toLowerCase(Locale.ROOT);
        if (text.equals("midnight")) {
            return new int[]{0, 0};
        }
        if (text.equals("noon")) {
            return new int[]{12, 0};
        }
        Matcher matcher = CLOCK.matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        boolean hasMinutes = matcher.group(2) != null;
        return clock(Integer.parseInt(matcher.group(1)),
                hasMinutes ? Integer.parseInt(matcher.group(2)) : 0,
                hasMinutes, matcher.group(3));
    }

    /** 24h conversion with validation; null when the value is ambiguous or out of range. */
    private static int[] clock(int hour, int minute, boolean hasMinutes, String meridiem) {
        if (minute > 59) {
            return null;
        }
        if (meridiem == null) {
            // A bare "5" could be 5am or 5pm; require minutes or a meridiem.
            if (!hasMinutes || hour > 23) {
                return null;
            }
            return new int[]{hour, minute};
        }
        if (hour < 1 || hour > 12) {
            return null;
        }
        String meridiemLower = meridiem.toLowerCase(Locale.ROOT);
        if (meridiemLower.equals("pm") && hour != 12) {
            hour += 12;
        }
        if (meridiemLower.equals("am") && hour == 12) {
            hour = 0;
        }
        return new int[]{hour, minute};
    }

    /** Fixed offset in minutes for an abbreviation or gmt/utc offset; null when unknown. */
    private static Integer resolveZone(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        String lower = token.toLowerCase(Locale.ROOT);
        Integer known = ZONE_OFFSETS.get(lower);
        if (known != null) {
            return known;
        }
        String offsetText;
        if (lower.startsWith("gmt")) {
            offsetText = lower.substring(3);
        } else if (lower.startsWith("utc")) {
            offsetText = lower.substring(3);
        } else {
            return null;
        }
        if (offsetText.isEmpty()) {
            return 0;
        }
        Matcher matcher = ZONE_OFFSET.matcher(offsetText);
        if (!matcher.matches()) {
            return null;
        }
        int hours = Integer.parseInt(matcher.group(2));
        int minutes = matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : 0;
        if (hours > 14 || minutes > 59) {
            return null;
        }
        int total = hours * 60 + minutes;
        return matcher.group(1).equals("-") ? -total : total;
    }

    private static TimeZone fixedZone(int offsetMinutes) {
        int absolute = Math.abs(offsetMinutes);
        String id = String.format(Locale.ROOT, "GMT%s%02d:%02d",
                offsetMinutes < 0 ? "-" : "+", absolute / 60, absolute % 60);
        return TimeZone.getTimeZone(id);
    }

    private static int relativeField(String unit) {
        if (unit.startsWith("sec")) {
            return Calendar.SECOND;
        }
        if (unit.startsWith("min")) {
            return Calendar.MINUTE;
        }
        if (unit.startsWith("hour") || unit.startsWith("hr")) {
            return Calendar.HOUR_OF_DAY;
        }
        if (unit.startsWith("day")) {
            return Calendar.DAY_OF_MONTH;
        }
        if (unit.startsWith("month")) {
            return Calendar.MONTH;
        }
        if (unit.startsWith("year")) {
            return Calendar.YEAR;
        }
        return -1;
    }

    /** Absolute instant for a local date and time; null when the date does not exist. */
    private Long absolute(int year, int month, int day, int[] clock) {
        Calendar value = Calendar.getInstance(zone.get());
        value.setLenient(false);
        value.clear();
        value.set(year, month, day, clock[0], clock[1], 0);
        try {
            return value.getTimeInMillis();
        } catch (IllegalArgumentException invalidDate) {
            // February 30 and friends never render.
            return null;
        }
    }

    private Calendar newCalendar() {
        Calendar calendar = Calendar.getInstance(zone.get());
        calendar.setTimeInMillis(nowMillis.getAsLong());
        return calendar;
    }

    private static String format(DateFormat format, long instant, TimeZone timeZone) {
        format.setTimeZone(timeZone);
        return format.format(new Date(instant));
    }
}
