package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tail matches for length, mass, and temperature conversion. Currency is intentionally absent. */
final class ConversionDetector implements SuggestionDetector {
    static final String ID = "conversion";

    /** Lowercase unit to [target unit, multiplier]; longest aliases first in the regex. */
    private static final String[][] CONVERSIONS = {
            {"km", "mi", "0.621371"},
            {"mi", "km", "1.609344"},
            {"m", "ft", "3.28084"},
            {"ft", "m", "0.3048"},
            {"cm", "in", "0.393701"},
            {"in", "cm", "2.54"},
            {"kg", "lb", "2.20462"},
            {"lb", "kg", "0.453592"},
            {"g", "oz", "0.035274"},
            {"oz", "g", "28.3495"},
            {"°c", "°F", null},
            {"°f", "°C", null},
            {"c", "°F", null},
            {"f", "°C", null},
    };

    private static final Pattern TAIL_VALUE = Pattern.compile(
            "(-?\\d+(?:[.,]\\d+)?)\\s*("
                    + "km|mi|ft|cm|in|kg|lb|oz|"
                    + "°c|°f|"
                    + "[mcf])\\b\\s*\\z",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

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
        Matcher matcher = TAIL_VALUE.matcher(input.getTextBeforeCursor());
        if (!matcher.find()) {
            return List.of();
        }
        String rawValue = matcher.group(1).replace(',', '.');
        String unit = matcher.group(2).toLowerCase(Locale.ROOT);
        double value;
        try {
            value = Double.parseDouble(rawValue);
        } catch (NumberFormatException ignored) {
            return List.of();
        }
        for (String[] conversion : CONVERSIONS) {
            if (!conversion[0].equals(unit)) {
                continue;
            }
            String target = conversion[1];
            String rendered = conversion[2] == null
                    ? format(temperature(value, unit)) + " " + target
                    : format(value * Double.parseDouble(conversion[2])) + " " + target;
            String matched = matcher.group();
            if (rendered.replace(" ", "").equalsIgnoreCase(matched.replace(" ", ""))) {
                return List.of();
            }
            return List.of(new GboardSmartSuggestionChip(
                    "conversion:" + unit + ":" + target,
                    rendered,
                    rendered,
                    matched.length()));
        }
        return List.of();
    }

    private static double temperature(double value, String unit) {
        if ("c".equals(unit) || "°c".equals(unit)) {
            return value * 9 / 5 + 32;
        }
        return (value - 32) * 5 / 9;
    }

    private static String format(double value) {
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        if (formatted.contains(".")) {
            formatted = formatted.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return formatted;
    }
}
