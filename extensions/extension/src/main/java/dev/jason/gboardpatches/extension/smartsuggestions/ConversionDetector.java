package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tail matches for unit conversion across length, mass, temperature, volume, area, speed,
 * data, time, energy, power, and pressure. Currency is intentionally absent.
 *
 * <p>Each unit converts to its dimension base (metre, kilogram, litre, byte, second, ...)
 * through a factor plus an affine offset used only by temperature, then out through the
 * preferred target unit. Aliases are matched case-sensitively so {@code m} never collides
 * with {@code M}, {@code l} with {@code L}, or {@code t} with {@code T}.
 */
final class ConversionDetector implements SuggestionDetector {
    static final String ID = "conversion";

    /** One unit: alias spellings, scale to the dimension base, and preferred target. */
    private static final class Unit {
        final String id;
        final String display;
        final double factor;
        final double offset;
        final String targetId;
        final String[] aliases;

        Unit(String id, String display, double factor, double offset,
                String targetId, String... aliases) {
            this.id = id;
            this.display = display;
            this.factor = factor;
            this.offset = offset;
            this.targetId = targetId;
            this.aliases = aliases;
        }
    }

    private static final Unit[] UNITS = {
            // Length (base: metre)
            new Unit("mm", "mm", 0.001, 0, "in", "mm"),
            new Unit("cm", "cm", 0.01, 0, "in", "cm"),
            new Unit("m", "m", 1, 0, "ft", "m"),
            new Unit("km", "km", 1000, 0, "mi", "km"),
            new Unit("in", "in", 0.0254, 0, "cm", "in"),
            new Unit("ft", "ft", 0.3048, 0, "m", "ft"),
            new Unit("yd", "yd", 0.9144, 0, "m", "yd"),
            new Unit("mi", "mi", 1609.344, 0, "km", "mi"),
            new Unit("nmi", "nmi", 1852, 0, "km", "nmi"),

            // Mass (base: kilogram)
            new Unit("mg", "mg", 0.000001, 0, "g", "mg"),
            new Unit("g", "g", 0.001, 0, "oz", "g"),
            new Unit("kg", "kg", 1, 0, "lb", "kg"),
            new Unit("t", "t", 1000, 0, "lb", "t"),
            new Unit("oz", "oz", 0.028349523125, 0, "g", "oz"),
            new Unit("lb", "lb", 0.45359237, 0, "kg", "lb"),
            new Unit("st", "st", 6.35029318, 0, "kg", "st"),

            // Temperature (base: degree Celsius, affine)
            new Unit("°C", "°C", 1, 0, "°F", "°C", "°c", "c", "C"),
            new Unit("°F", "°F", 5.0 / 9.0, -32.0 * 5.0 / 9.0, "°C", "°F", "°f", "f", "F"),
            new Unit("K", "K", 1, -273.15, "°C", "K"),

            // Volume (base: litre, US customary targets)
            new Unit("ml", "ml", 0.001, 0, "floz", "ml", "mL"),
            new Unit("cl", "cl", 0.01, 0, "floz", "cl"),
            new Unit("dl", "dl", 0.1, 0, "floz", "dl"),
            new Unit("L", "L", 1, 0, "gal", "l", "L"),
            new Unit("m3", "m³", 1000, 0, "L", "m3", "m^3", "m³"),
            new Unit("cm3", "cm³", 0.001, 0, "ml", "cm3", "cm^3", "cm³"),
            new Unit("gal", "gal", 3.785411784, 0, "L", "gal"),
            new Unit("qt", "qt", 0.946352946, 0, "L", "qt"),
            new Unit("pt", "pt", 0.473176473, 0, "L", "pt"),
            new Unit("cup", "cup", 0.2365882365, 0, "ml", "cup"),
            new Unit("floz", "fl oz", 0.0295735295625, 0, "ml", "fl oz", "floz"),
            new Unit("tbsp", "tbsp", 0.01478676478125, 0, "ml", "tbsp"),
            new Unit("tsp", "tsp", 0.00492892159375, 0, "ml", "tsp"),

            // Area (base: square metre)
            new Unit("mm2", "mm²", 0.000001, 0, "in2", "mm2", "mm^2", "mm²"),
            new Unit("cm2", "cm²", 0.0001, 0, "in2", "cm2", "cm^2", "cm²"),
            new Unit("m2", "m²", 1, 0, "ft2", "m2", "m^2", "m²"),
            new Unit("km2", "km²", 1000000, 0, "mi2", "km2", "km^2", "km²"),
            new Unit("ha", "ha", 10000, 0, "acre", "ha"),
            new Unit("acre", "acre", 4046.8564224, 0, "ha", "acre"),
            new Unit("ft2", "ft²", 0.09290304, 0, "m2", "ft2", "ft^2", "ft²"),
            new Unit("in2", "in²", 0.00064516, 0, "cm2", "in2", "in^2", "in²"),
            new Unit("yd2", "yd²", 0.83612736, 0, "m2", "yd2", "yd^2", "yd²"),
            new Unit("mi2", "mi²", 2589988.110336, 0, "km2", "mi2", "mi^2", "mi²"),

            // Speed (base: metre per second)
            new Unit("m/s", "m/s", 1, 0, "km/h", "m/s"),
            new Unit("km/h", "km/h", 1.0 / 3.6, 0, "mph", "km/h", "kmh", "kph"),
            new Unit("mph", "mph", 0.44704, 0, "km/h", "mph"),
            new Unit("ft/s", "ft/s", 0.3048, 0, "m/s", "ft/s"),
            new Unit("kn", "kn", 1852.0 / 3600.0, 0, "km/h", "kn"),

            // Data (base: byte)
            new Unit("B", "B", 1, 0, "KB", "B"),
            new Unit("KB", "KB", 1000, 0, "KiB", "KB"),
            new Unit("MB", "MB", 1000000, 0, "MiB", "MB"),
            new Unit("GB", "GB", 1000000000, 0, "GiB", "GB"),
            new Unit("TB", "TB", 1000000000000.0, 0, "TiB", "TB"),
            new Unit("KiB", "KiB", 1024, 0, "KB", "KiB"),
            new Unit("MiB", "MiB", 1048576, 0, "MB", "MiB"),
            new Unit("GiB", "GiB", 1073741824, 0, "GB", "GiB"),
            new Unit("TiB", "TiB", 1099511627776.0, 0, "TB", "TiB"),

            // Time (base: second)
            new Unit("ms", "ms", 0.001, 0, "s", "ms"),
            new Unit("s", "s", 1, 0, "min", "s", "sec", "secs"),
            new Unit("min", "min", 60, 0, "h", "min", "mins"),
            new Unit("h", "h", 3600, 0, "min", "h", "hr", "hrs"),
            new Unit("day", "day", 86400, 0, "h", "day", "days"),
            new Unit("week", "week", 604800, 0, "day", "week", "weeks"),

            // Energy (base: joule)
            new Unit("J", "J", 1, 0, "cal", "J"),
            new Unit("kJ", "kJ", 1000, 0, "kcal", "kJ"),
            new Unit("MJ", "MJ", 1000000, 0, "kWh", "MJ"),
            new Unit("cal", "cal", 4.184, 0, "kJ", "cal"),
            new Unit("kcal", "kcal", 4184, 0, "kJ", "kcal"),
            new Unit("Wh", "Wh", 3600, 0, "kJ", "Wh"),
            new Unit("kWh", "kWh", 3600000, 0, "MJ", "kWh"),

            // Power (base: watt)
            new Unit("W", "W", 1, 0, "hp", "W"),
            new Unit("kW", "kW", 1000, 0, "hp", "kW"),
            new Unit("MW", "MW", 1000000, 0, "kW", "MW"),
            new Unit("hp", "hp", 745.6998715822702, 0, "kW", "hp"),

            // Pressure (base: pascal)
            new Unit("Pa", "Pa", 1, 0, "psi", "Pa"),
            new Unit("kPa", "kPa", 1000, 0, "psi", "kPa"),
            new Unit("bar", "bar", 100000, 0, "psi", "bar"),
            new Unit("atm", "atm", 101325, 0, "bar", "atm"),
            new Unit("psi", "psi", 6894.757293168, 0, "bar", "psi"),
            new Unit("mmHg", "mmHg", 133.322387415, 0, "kPa", "mmHg"),
    };

    private static final Map<String, Unit> BY_ALIAS = new HashMap<>();
    private static final Map<String, Unit> BY_ID = new HashMap<>();

    static {
        for (Unit unit : UNITS) {
            BY_ID.put(unit.id, unit);
            for (String alias : unit.aliases) {
                BY_ALIAS.put(alias, unit);
            }
        }
    }

    /** Signed decimal value, optional space, then the longest alias spelling that fits. */
    private static final Pattern TAIL_VALUE = buildTailPattern();

    private static Pattern buildTailPattern() {
        List<String> aliases = new ArrayList<>();
        for (Unit unit : UNITS) {
            for (String alias : unit.aliases) {
                aliases.add(Pattern.quote(alias));
            }
        }
        aliases.sort(Comparator.comparingInt(String::length).reversed());
        return Pattern.compile("([+-]?\\d+(?:[.,]\\d+)?)\\s*("
                + String.join("|", aliases)
                + ")(?![A-Za-z0-9])(?=\\s*\\z)");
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
        Matcher matcher = TAIL_VALUE.matcher(input.getTextBeforeCursor());
        if (!matcher.find()) {
            return List.of();
        }
        Unit source = BY_ALIAS.get(matcher.group(2));
        Unit target = source == null ? null : BY_ID.get(source.targetId);
        if (source == null || target == null) {
            return List.of();
        }
        double value;
        try {
            value = Double.parseDouble(matcher.group(1).replace(',', '.'));
        } catch (NumberFormatException ignored) {
            return List.of();
        }
        double base = value * source.factor + source.offset;
        double result = (base - target.offset) / target.factor;
        if (!Double.isFinite(result)) {
            return List.of();
        }
        String rendered = format(result) + " " + target.display;
        String matched = matcher.group();
        if (rendered.replace(" ", "").equalsIgnoreCase(matched.replace(" ", ""))) {
            return List.of();
        }
        return List.of(new GboardSmartSuggestionChip(
                "conversion:" + source.id + ":" + target.id,
                rendered,
                rendered,
                matched.length()));
    }

    /**
     * At most four significant digits, two decimal places for ordinary magnitudes, trailing
     * zeros stripped, plain notation only (never scientific, never grouped).
     */
    private static String format(double value) {
        if (value == 0d) {
            return "0";
        }
        int exponent = (int) Math.floor(Math.log10(Math.abs(value)));
        int decimals = exponent >= 0
                ? Math.min(2, 3 - exponent)
                : Math.min(6, 3 - exponent);
        String formatted;
        if (decimals >= 0) {
            formatted = String.format(Locale.ROOT, "%." + decimals + "f", value);
        } else {
            double scale = Math.pow(10, -decimals);
            formatted = String.format(Locale.ROOT, "%.0f", Math.rint(value / scale) * scale);
        }
        if (formatted.contains(".")) {
            formatted = formatted.replaceFirst("0+$", "").replaceFirst("\\.$", "");
        }
        return formatted.equals("-0") ? "0" : formatted;
    }
}
