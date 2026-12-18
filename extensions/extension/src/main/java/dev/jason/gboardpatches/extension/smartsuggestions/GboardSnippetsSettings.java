package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/** Snippet storage plus expansion of the five variable kinds. */
public final class GboardSnippetsSettings {
    public static final String PREF_FILE = "gboard_snippets";
    public static final String KEY_SNIPPETS = "snippets";
    public static final String KEY_VARIABLES = "variables";
    public static final int MAX_TRIGGER_LENGTH = 64;
    public static final int MAX_BODY_LENGTH = 4000;
    public static final int MAX_VARIABLES_LENGTH = 4000;

    private static final Pattern VARIABLE = Pattern.compile("\\{([^{}]+)\\}");

    private GboardSnippetsSettings() {
    }

    public static final class Snippet {
        public final String trigger;
        public final String body;
        public final boolean enabled;

        public Snippet(String trigger, String body, boolean enabled) {
            this.trigger = trigger;
            this.body = body;
            this.enabled = enabled;
        }

        String key() {
            return trigger;
        }

        boolean sameContent(Snippet other) {
            return other != null
                    && enabled == other.enabled
                    && trigger.equals(other.trigger)
                    && body.equals(other.body);
        }
    }

    public static SharedPreferences prefs(Context context) {
        return GboardPatchesSettings.openPreferences(context, PREF_FILE);
    }

    public static List<Snippet> readSnippets(Context context) {
        SharedPreferences preferences = prefs(context);
        if (preferences == null) {
            return Collections.emptyList();
        }
        return parse(preferences.getString(KEY_SNIPPETS, ""));
    }

    /** Insert or replace by trigger; {@code previous} may be null for add. */
    public static boolean saveSnippet(Context context, Snippet previous, Snippet snippet) {
        SharedPreferences preferences = prefs(context);
        if (preferences == null || !isValid(snippet)) {
            return false;
        }
        LinkedHashMap<String, Snippet> map = new LinkedHashMap<>();
        for (Snippet current : readSnippets(context)) {
            map.put(current.key(), current);
        }
        if (previous != null) {
            map.remove(previous.key());
        }
        map.put(snippet.key(), snippet);
        return preferences.edit().putString(KEY_SNIPPETS, encode(map.values())).commit();
    }

    public static boolean deleteSnippet(Context context, Snippet snippet) {
        SharedPreferences preferences = prefs(context);
        if (preferences == null || snippet == null) {
            return false;
        }
        List<Snippet> updated = new ArrayList<>();
        boolean removed = false;
        for (Snippet current : readSnippets(context)) {
            if (current.trigger.equals(snippet.trigger)) {
                removed = true;
            } else {
                updated.add(current);
            }
        }
        if (!removed) {
            return false;
        }
        return preferences.edit().putString(KEY_SNIPPETS, encode(updated)).commit();
    }

    public static boolean isValid(Snippet snippet) {
        return snippet != null
                && isValidTrigger(snippet.trigger)
                && snippet.body != null
                && !snippet.body.trim().isEmpty()
                && snippet.body.length() <= MAX_BODY_LENGTH;
    }

    public static boolean isValidTrigger(String trigger) {
        if (trigger == null || trigger.isEmpty() || trigger.length() > MAX_TRIGGER_LENGTH) {
            return false;
        }
        for (int i = 0; i < trigger.length(); i++) {
            if (Character.isWhitespace(trigger.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** Raw {@code name=value} lines backing the {@code {name}} placeholders. */
    public static String readVariablesRaw(Context context) {
        SharedPreferences preferences = prefs(context);
        return preferences == null ? "" : preferences.getString(KEY_VARIABLES, "");
    }

    public static boolean saveVariablesRaw(Context context, String raw) {
        SharedPreferences preferences = prefs(context);
        if (preferences == null) {
            return false;
        }
        String value = raw == null ? "" : raw;
        if (value.length() > MAX_VARIABLES_LENGTH) {
            return false;
        }
        return preferences.edit().putString(KEY_VARIABLES, value).commit();
    }

    private static Map<String, String> readVariables(Context context) {
        String raw = readVariablesRaw(context);
        if (raw.isEmpty()) {
            return Collections.emptyMap();
        }
        LinkedHashMap<String, String> variables = new LinkedHashMap<>();
        for (String line : raw.split("\n", -1)) {
            int equals = line.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            String name = line.substring(0, equals).trim();
            if (isVariableName(name)) {
                variables.put(name, line.substring(equals + 1));
            }
        }
        return variables;
    }

    private static boolean isVariableName(String name) {
        if (name.isEmpty() || name.length() > 32) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char character = name.charAt(i);
            boolean allowed = character == '_'
                    || (character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9');
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    /**
     * Resolves the five variable kinds: date/time, clipboard, app context, typed-text
     * context, and custom {@code name=value} pairs. Unknown names stay as written.
     */
    public static String expand(Context context, String body, GboardSmartSuggestionsInput input,
            String textBeforeTrigger) {
        if (body == null || body.indexOf('{') < 0) {
            return body == null ? "" : body;
        }
        Map<String, String> variables = readVariables(context);
        Matcher matcher = VARIABLE.matcher(body);
        StringBuffer out = new StringBuffer(body.length());
        while (matcher.find()) {
            String name = matcher.group(1);
            String replacement = resolve(context, name, input, textBeforeTrigger, variables);
            matcher.appendReplacement(out, Matcher.quoteReplacement(
                    replacement != null ? replacement : matcher.group()));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String resolve(Context context, String name,
            GboardSmartSuggestionsInput input, String textBeforeTrigger,
            Map<String, String> variables) {
        switch (name) {
            case "date":
                return DateFormat.getDateInstance(DateFormat.MEDIUM)
                        .format(new java.util.Date());
            case "time":
                return DateFormat.getTimeInstance(DateFormat.SHORT)
                        .format(new java.util.Date());
            case "clipboard":
                return clipboardText(context);
            case "app":
                return input != null && input.getEditorPackageName() != null
                        ? input.getEditorPackageName() : "";
            case "typed":
                return textBeforeTrigger != null ? textBeforeTrigger : "";
            default:
                return variables.get(name);
        }
    }

    private static String clipboardText(Context context) {
        if (context == null) {
            return "";
        }
        try {
            ClipboardManager manager =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null || !manager.hasPrimaryClip()) {
                return "";
            }
            ClipData clip = manager.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                return "";
            }
            CharSequence text = clip.getItemAt(0).coerceToText(context);
            return text != null ? text.toString() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static List<Snippet> parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<Snippet> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                Snippet snippet = new Snippet(
                        object.optString("t", ""),
                        object.optString("b", ""),
                        object.optBoolean("e", true));
                if (isValid(snippet)) {
                    out.add(snippet);
                }
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return out;
    }

    private static String encode(Iterable<Snippet> snippets) {
        JSONArray array = new JSONArray();
        for (Snippet snippet : snippets) {
            if (!isValid(snippet)) {
                continue;
            }
            try {
                array.put(new JSONObject()
                        .put("t", snippet.trigger)
                        .put("b", snippet.body)
                        .put("e", snippet.enabled));
            } catch (Throwable ignored) {
                // Skip malformed entry.
            }
        }
        return array.toString();
    }
}
