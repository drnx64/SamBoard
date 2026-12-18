package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tail matches for relative dates, weekdays, and unambiguous 24-hour times. */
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

    private static final Pattern TAIL_PHRASE = Pattern.compile(
            "(?i)(next week|next month|next year|next monday|next tuesday|next wednesday"
                    + "|next thursday|next friday|next saturday|next sunday"
                    + "|monday|tuesday|wednesday|thursday|friday|saturday|sunday"
                    + "|tomorrow|today|yesterday)\\z");

    private static final Pattern TAIL_TIME = Pattern.compile("(\\d{1,2}):(\\d{2})\\z");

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
        Matcher phrase = TAIL_PHRASE.matcher(text);
        if (phrase.find()) {
            GboardSmartSuggestionChip chip = dateChip(phrase.group(1).toLowerCase(Locale.ROOT));
            if (chip != null) {
                return List.of(chip);
            }
        }
        Matcher time = TAIL_TIME.matcher(text);
        if (time.find()) {
            GboardSmartSuggestionChip chip = timeChip(text, time);
            if (chip != null) {
                return List.of(chip);
            }
        }
        return List.of();
    }

    private static GboardSmartSuggestionChip dateChip(String trigger) {
        Calendar target = Calendar.getInstance();
        Integer relative = RELATIVE_DAYS.get(trigger);
        if (relative != null) {
            target.add(Calendar.DAY_OF_MONTH, relative);
        } else if (trigger.startsWith("next ")) {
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
        } else {
            addNextWeekday(target, WEEKDAYS.get(trigger), false);
        }
        String rendered = DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(target.getTime());
        return new GboardSmartSuggestionChip(
                "date_time:" + trigger, rendered, rendered, trigger.length());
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

    /** Only hour >= 13 is unambiguous, so "3:30" never gets a guessed AM/PM. */
    private static GboardSmartSuggestionChip timeChip(String text, Matcher time) {
        int hour = Integer.parseInt(time.group(1));
        int minute = Integer.parseInt(time.group(2));
        if (hour > 23 || minute > 59 || hour < 13) {
            return null;
        }
        String matched = time.group();
        Calendar value = Calendar.getInstance();
        value.set(Calendar.HOUR_OF_DAY, hour);
        value.set(Calendar.MINUTE, minute);
        value.set(Calendar.SECOND, 0);
        value.set(Calendar.MILLISECOND, 0);
        String rendered = DateFormat.getTimeInstance(DateFormat.SHORT).format(value.getTime());
        if (rendered.equalsIgnoreCase(matched)) {
            return null;
        }
        return new GboardSmartSuggestionChip(
                "date_time:time:" + matched, rendered, rendered, matched.length());
    }
}
