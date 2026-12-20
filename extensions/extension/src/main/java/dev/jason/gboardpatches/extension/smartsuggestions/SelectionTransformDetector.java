package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Pure transforms offered while the user has a selection: case changes, whitespace
 * tidy-up, URL escaping, and JSON formatting. Transforms run in priority order
 * (JSON, URL, case, whitespace), never emit a no-op or empty result, and are capped
 * so the overlay stays readable.
 */
final class SelectionTransformDetector implements SuggestionDetector {
    static final String ID = "selection_transform";

    private static final int MAX_CHIPS = 4;

    private static final class Transform {
        final String key;
        final String label;
        final BiFunction<String, Locale, String> apply;

        Transform(String key, String label, BiFunction<String, Locale, String> apply) {
            this.key = key;
            this.label = label;
            this.apply = apply;
        }
    }

    /** Declared in priority order: JSON, URL, case, whitespace. */
    private static final List<Transform> TRANSFORMS = List.of(
            new Transform("pretty_json", "Pretty JSON",
                    SelectionTransformDetector::prettyJson),
            new Transform("minify_json", "Minify JSON",
                    SelectionTransformDetector::minifyJson),
            new Transform("url_encode", "URL encode",
                    SelectionTransformDetector::urlEncode),
            new Transform("url_decode", "URL decode",
                    SelectionTransformDetector::urlDecode),
            new Transform("upper", "UPPER",
                    (text, locale) -> text.toUpperCase(locale)),
            new Transform("lower", "lower",
                    (text, locale) -> text.toLowerCase(locale)),
            new Transform("title", "Title Case",
                    SelectionTransformDetector::titleCase),
            new Transform("sentence", "Sentence case",
                    SelectionTransformDetector::sentenceCase),
            new Transform("collapse_spaces", "Collapse spaces",
                    (text, locale) -> text.replaceAll("[ \\t]+", " ")),
            new Transform("strip_line_breaks", "Strip line breaks",
                    (text, locale) -> text.replaceAll("\\r\\n|\\r|\\n", "")),
            new Transform("join_lines", "Join lines",
                    (text, locale) -> text.replaceAll("\\r\\n|\\r|\\n", " ")),
            new Transform("trim", "Trim",
                    (text, locale) -> text.trim()));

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
    public boolean runsWithSelection() {
        return true;
    }

    @Override
    public List<GboardSmartSuggestionChip> detect(Context context,
            GboardSmartSuggestionsInput input) {
        if (!input.hasSelection() || input.getSelectedText().isEmpty()) {
            return List.of();
        }
        String selected = input.getSelectedText();
        List<GboardSmartSuggestionChip> chips = new ArrayList<>();
        Set<String> seenResults = new HashSet<>();
        for (Transform transform : TRANSFORMS) {
            if (chips.size() >= MAX_CHIPS) {
                break;
            }
            String result;
            try {
                result = transform.apply.apply(selected, input.getLocale());
            } catch (Throwable ignored) {
                // Malformed input (bad percent escapes, broken JSON) simply yields nothing.
                continue;
            }
            // No-op outputs and duplicate results are both suppressed: Title Case and
            // Sentence case often agree, and a second chip with the same text helps nobody.
            if (result == null || result.isEmpty() || result.equals(selected)
                    || !seenResults.add(result)) {
                continue;
            }
            chips.add(new GboardSmartSuggestionChip(
                    ID + ":" + transform.key, transform.label, result, 0, true));
        }
        return chips;
    }

    private static String prettyJson(String text, Locale locale) {
        try {
            Object parsed = new JSONTokener(text).nextValue();
            if (parsed instanceof JSONObject object) {
                return object.toString(4);
            }
            if (parsed instanceof JSONArray array) {
                return array.toString(4);
            }
        } catch (JSONException malformed) {
            // Not JSON; the whitespace transforms still get their turn.
        }
        return null;
    }

    private static String minifyJson(String text, Locale locale) {
        try {
            Object parsed = new JSONTokener(text).nextValue();
            if (parsed instanceof JSONObject object) {
                return object.toString();
            }
            if (parsed instanceof JSONArray array) {
                return array.toString();
            }
        } catch (JSONException malformed) {
            // Not JSON; nothing to minify.
        }
        return null;
    }

    private static String urlEncode(String text, Locale locale) {
        try {
            return URLEncoder.encode(text, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException impossible) {
            // UTF-8 is always available.
            return null;
        }
    }

    private static String urlDecode(String text, Locale locale) {
        try {
            return URLDecoder.decode(text, StandardCharsets.UTF_8.name());
        } catch (Exception malformed) {
            return null;
        }
    }

    /** Lowercases everything, then raises the first letter of every word. */
    private static String titleCase(String text, Locale locale) {
        String lower = text.toLowerCase(locale);
        StringBuilder out = new StringBuilder(lower.length());
        boolean atWordStart = true;
        for (int index = 0; index < lower.length(); index++) {
            char character = lower.charAt(index);
            if (Character.isLetterOrDigit(character)) {
                out.append(atWordStart ? Character.toUpperCase(character) : character);
                atWordStart = false;
            } else {
                out.append(character);
                atWordStart = true;
            }
        }
        return out.toString();
    }

    /** Lowercases everything, then raises the first letter after . ! ? or a line break. */
    private static String sentenceCase(String text, Locale locale) {
        String lower = text.toLowerCase(locale);
        StringBuilder out = new StringBuilder(lower.length());
        boolean atSentenceStart = true;
        for (int index = 0; index < lower.length(); index++) {
            char character = lower.charAt(index);
            if (atSentenceStart && Character.isLetter(character)) {
                out.append(Character.toUpperCase(character));
                atSentenceStart = false;
            } else {
                out.append(character);
                if (character == '.' || character == '!' || character == '?'
                        || character == '\n' || character == '\r') {
                    atSentenceStart = true;
                }
            }
        }
        return out.toString();
    }
}
