package dev.jason.gboardpatches.extension.textshortcuts;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Persistent storage for Samsung Keyboard-style case-sensitive Text Shortcuts (trigger -> replacement).
 * Literal and regex triggers share one JSON list; regex patterns are compiled once per preference change.
 */
public final class GboardTextShortcutsSettings {
    public static final String PREF_FILE = "gboard_text_shortcuts";
    public static final String KEY_ENABLED = "pref_text_shortcuts_enabled";
    public static final String KEY_EXPANSION_MODE = "pref_text_shortcuts_mode";
    public static final String KEY_ENTRIES_JSON = "pref_text_shortcuts_entries";
    public static final String KEY_AUTO_PAIR = "pref_text_shortcuts_auto_pair";
    public static final String KEY_AUTO_SPACE_IMMEDIATE =
            "pref_text_shortcuts_auto_space_immediate";
    public static final String KEY_BULK_SNAPSHOT = "pref_text_shortcuts_bulk_snapshot";

    /** Show clickable Samsung-style chip in suggestion strip (default). */
    public static final int MODE_SUGGESTION = 0;
    /** Auto-expand shortcut when Space or punctuation is pressed. */
    public static final int MODE_AUTO_SPACE = 1;
    /** Both: show clickable suggestion chip AND auto-expand on Space/punctuation. */
    public static final int MODE_BOTH = 2;

    public static final boolean DEFAULT_ENABLED = true;
    public static final int DEFAULT_MODE = MODE_SUGGESTION;
    public static final boolean DEFAULT_AUTO_SPACE_IMMEDIATE = false;
    public static final int MAX_SHORTCUT_LENGTH = 64;
    public static final int MAX_PHRASE_LENGTH = 4000;
    public static final int MAX_REGEX_LENGTH = 256;
    public static final int MAX_REGEX_INPUT_LENGTH = 128;

    // shortcut: heuristic nested/double quantifier guard, upgrade to a regex timeout only if a
    // real invalid-regex report appears; input tokens are also capped at MAX_REGEX_INPUT_LENGTH.
    private static final Pattern PATTERN_NESTED_QUANTIFIER = Pattern.compile(
            "[+*}]\\s*\\)\\s*(?:[+*]|\\{\\s*\\d+\\s*,\\s*(?:\\d+\\s*)?\\})");
    private static final Pattern PATTERN_DOUBLE_QUANTIFIER =
            Pattern.compile("[+*?}]\\s*[+*]");
    private static final Pattern PATTERN_DYNAMIC_TOKEN =
            Pattern.compile("\\{(rand|dup):([^{}]*)\\}");
    private static final int MAX_DYNAMIC_TOKEN_REPEAT = 64;

    private static volatile Snapshot cachedSnapshot;
    private static volatile String cachedEntriesJson;

    private GboardTextShortcutsSettings() {
    }

    public static final class Entry {
        /** Trigger text; alias kept for pre-regex callers. */
        public final String shortcut;
        /** Replacement text; alias kept for pre-regex callers. */
        public final String phrase;
        public final String trigger;
        public final String replacement;
        public final boolean isRegex;
        public final boolean enabled;
        public final boolean expandImmediately;

        public Entry(String shortcut, String phrase) {
            this(shortcut, phrase, false, true, false);
        }

        public Entry(String shortcut, String phrase, boolean isRegex, boolean enabled,
                boolean expandImmediately) {
            this.shortcut = shortcut;
            this.phrase = phrase;
            this.trigger = shortcut;
            this.replacement = phrase;
            this.isRegex = isRegex;
            this.enabled = enabled;
            this.expandImmediately = expandImmediately;
        }

        public String trigger() {
            return shortcut;
        }

        public String replacement() {
            return phrase;
        }

        /** Stable identity: literal and regex triggers with the same text stay distinct. */
        public String key() {
            return (isRegex ? "r:" : "l:") + shortcut;
        }

        public boolean sameContent(Entry other) {
            return other != null
                    && isRegex == other.isRegex
                    && enabled == other.enabled
                    && expandImmediately == other.expandImmediately
                    && shortcut.equals(other.shortcut)
                    && phrase.equals(other.phrase);
        }
    }

    /** A regex trigger with its pattern compiled once when the preference list changes. */
    public static final class RegexRule {
        public final Entry entry;
        public final Pattern pattern;

        RegexRule(Entry entry, Pattern pattern) {
            this.entry = entry;
            this.pattern = pattern;
        }

        String expand(String token) {
            Matcher matcher = pattern.matcher(token);
            if (!matcher.matches()) {
                return null;
            }
            // Substitute $1..$99 manually: a literal "$5" must not throw like Matcher.replaceFirst.
            String template = entry.phrase;
            StringBuilder out = new StringBuilder(template.length() + 8);
            for (int i = 0; i < template.length(); i++) {
                char c = template.charAt(i);
                if (c == '\\' && i + 1 < template.length() && template.charAt(i + 1) == '$') {
                    out.append('$');
                    i++;
                } else if (c == '$' && i + 1 < template.length()
                        && Character.isDigit(template.charAt(i + 1))) {
                    int end = i + 1;
                    while (end < template.length() && end - i <= 2
                            && Character.isDigit(template.charAt(end))) {
                        end++;
                    }
                    int group = Integer.parseInt(template.substring(i + 1, end));
                    if (group <= matcher.groupCount()) {
                        String value = matcher.group(group);
                        out.append(value == null ? "" : value);
                        i = end - 1;
                    } else {
                        out.append(c);
                    }
                } else {
                    out.append(c);
                }
            }
            // Tokens resolve after group substitution so $1 can feed them.
            return expandDynamicTokens(out.toString());
        }
    }

    /** {@code {rand:char,min,max}} repeats char, {@code {dup:min,max}} repeats the trailing char. */
    private static String expandDynamicTokens(String text) {
        if (text == null || text.indexOf('{') < 0) {
            return text;
        }
        Matcher matcher = PATTERN_DYNAMIC_TOKEN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        int last = 0;
        do {
            out.append(text, last, matcher.start());
            out.append(resolveDynamicToken(matcher.group(1), matcher.group(2), out));
            last = matcher.end();
        } while (matcher.find());
        out.append(text, last, text.length());
        return out.toString();
    }

    /** Out-of-range or malformed tokens are left as written so the typo stays visible. */
    private static String resolveDynamicToken(String kind, String args, StringBuilder prefix) {
        String token = "{" + kind + ":" + args + "}";
        String[] parts = args.split(",", -1);
        if ("rand".equals(kind)) {
            if (parts.length != 3 || parts[0].isEmpty()) {
                return token;
            }
            int min = parseTokenBound(parts[1]);
            int max = parseTokenBound(parts[2]);
            if (min < 0 || max < min || max > MAX_DYNAMIC_TOKEN_REPEAT) {
                return token;
            }
            int count = ThreadLocalRandom.current().nextInt(min, max + 1);
            StringBuilder repeats = new StringBuilder(parts[0].length() * count);
            for (int i = 0; i < count; i++) {
                repeats.append(parts[0]);
            }
            return repeats.toString();
        }
        if (!"dup".equals(kind) || parts.length != 2 || prefix.length() == 0) {
            return token;
        }
        int min = parseTokenBound(parts[0]);
        int max = parseTokenBound(parts[1]);
        if (min < 0 || max < min || max > MAX_DYNAMIC_TOKEN_REPEAT) {
            return token;
        }
        char trailing = prefix.charAt(prefix.length() - 1);
        int present = 0;
        for (int i = prefix.length() - 1; i >= 0 && prefix.charAt(i) == trailing; i--) {
            present++;
        }
        int wanted = Math.max(min, present);
        int total = wanted <= max
                ? ThreadLocalRandom.current().nextInt(wanted, max + 1) : present;
        StringBuilder repeats = new StringBuilder(total - present);
        for (int i = present; i < total; i++) {
            repeats.append(trailing);
        }
        return repeats.toString();
    }

    private static int parseTokenBound(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static final class Snapshot {
        public final boolean enabled;
        public final int expansionMode;
        public final boolean autoSpaceImmediate;
        public final Map<String, String> shortcutToPhrase;
        public final int maxShortcutLength;
        public final List<RegexRule> regexRules;
        private final int lookbackLength;

        Snapshot(boolean enabled, int expansionMode, boolean autoSpaceImmediate,
                Map<String, String> shortcutToPhrase,
                int maxShortcutLength, List<RegexRule> regexRules) {
            this.enabled = enabled;
            this.expansionMode = expansionMode;
            this.autoSpaceImmediate = autoSpaceImmediate;
            this.shortcutToPhrase = shortcutToPhrase;
            this.maxShortcutLength = maxShortcutLength;
            this.regexRules = regexRules;
            int maxRule = 0;
            for (RegexRule rule : regexRules) {
                if (rule.entry.shortcut.length() > maxRule) {
                    maxRule = rule.entry.shortcut.length();
                }
            }
            this.lookbackLength = Math.max(Math.max(maxShortcutLength, maxRule) + 2, 16);
        }

        public boolean showsSuggestionChip() {
            return expansionMode == MODE_SUGGESTION || expansionMode == MODE_BOTH;
        }

        public boolean autoExpandsOnSpace() {
            return expansionMode == MODE_AUTO_SPACE || expansionMode == MODE_BOTH;
        }

        public boolean isEmpty() {
            return shortcutToPhrase.isEmpty() && regexRules.isEmpty();
        }

        public int lookbackLength() {
            return lookbackLength;
        }

        public String expand(String token) {
            if (token == null || token.isEmpty()) {
                return null;
            }
            String literal = shortcutToPhrase.get(token);
            if (literal != null) {
                return literal;
            }
            return regexReplacement(token);
        }

        public String regexReplacement(String token) {
            if (token == null || token.isEmpty() || token.length() > MAX_REGEX_INPUT_LENGTH) {
                return null;
            }
            for (RegexRule rule : regexRules) {
                String expanded = rule.expand(token);
                if (expanded != null) {
                    return expanded;
                }
            }
            return null;
        }

        public boolean hasImmediateRegex() {
            for (RegexRule rule : regexRules) {
                if (rule.entry.expandImmediately) {
                    return true;
                }
            }
            return false;
        }

        public String immediateRegexReplacement(String token) {
            if (token == null || token.isEmpty() || token.length() > MAX_REGEX_INPUT_LENGTH) {
                return null;
            }
            for (RegexRule rule : regexRules) {
                if (!rule.entry.expandImmediately) {
                    continue;
                }
                String expanded = rule.expand(token);
                if (expanded != null) {
                    return expanded;
                }
            }
            return null;
        }
    }

    public static SharedPreferences prefs(Context context) {
        return GboardPatchesSettings.openPreferences(context, PREF_FILE);
    }

    public static boolean isEnabled(Context context) {
        SharedPreferences p = prefs(context);
        return p == null ? DEFAULT_ENABLED : p.getBoolean(KEY_ENABLED, DEFAULT_ENABLED);
    }

    public static void setEnabled(Context context, boolean enabled) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return;
        }
        p.edit().putBoolean(KEY_ENABLED, enabled).apply();
        invalidateCache();
    }

    public static boolean isAutoPairEnabled(Context context) {
        SharedPreferences p = prefs(context);
        return p != null && p.getBoolean(KEY_AUTO_PAIR, false);
    }

    public static void setAutoPairEnabled(Context context, boolean enabled) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return;
        }
        p.edit().putBoolean(KEY_AUTO_PAIR, enabled).apply();
    }

    public static boolean isAutoSpaceImmediateEnabled(Context context) {
        SharedPreferences p = prefs(context);
        return p != null && p.getBoolean(KEY_AUTO_SPACE_IMMEDIATE, DEFAULT_AUTO_SPACE_IMMEDIATE);
    }

    public static void setAutoSpaceImmediateEnabled(Context context, boolean enabled) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return;
        }
        p.edit().putBoolean(KEY_AUTO_SPACE_IMMEDIATE, enabled).apply();
        invalidateCache();
    }

    public static int getExpansionMode(Context context) {
        SharedPreferences p = prefs(context);
        int raw = p == null ? DEFAULT_MODE : p.getInt(KEY_EXPANSION_MODE, DEFAULT_MODE);
        return clampMode(raw);
    }

    public static void setExpansionMode(Context context, int mode) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return;
        }
        p.edit().putInt(KEY_EXPANSION_MODE, clampMode(mode)).apply();
        invalidateCache();
    }

    public static int clampMode(int mode) {
        if (mode < MODE_SUGGESTION || mode > MODE_BOTH) {
            return DEFAULT_MODE;
        }
        return mode;
    }

    public static List<Entry> readEntries(Context context) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return Collections.emptyList();
        }
        return parseEntriesJson(p.getString(KEY_ENTRIES_JSON, ""));
    }

    public static Snapshot readSnapshot(Context context) {
        SharedPreferences p = prefs(context);
        if (p == null) {
            return emptySnapshot(DEFAULT_ENABLED, DEFAULT_MODE);
        }
        String raw = p.getString(KEY_ENTRIES_JSON, "");
        boolean enabled = p.getBoolean(KEY_ENABLED, DEFAULT_ENABLED);
        int mode = clampMode(p.getInt(KEY_EXPANSION_MODE, DEFAULT_MODE));
        boolean autoSpaceImmediate = p.getBoolean(
                KEY_AUTO_SPACE_IMMEDIATE, DEFAULT_AUTO_SPACE_IMMEDIATE);
        Snapshot cached = cachedSnapshot;
        if (cached != null && raw.equals(cachedEntriesJson)
                && cached.enabled == enabled && cached.expansionMode == mode
                && cached.autoSpaceImmediate == autoSpaceImmediate) {
            return cached;
        }

        LinkedHashMap<String, String> literals = new LinkedHashMap<>();
        List<RegexRule> rules = new ArrayList<>();
        int maxLen = 0;
        for (Entry entry : parseEntriesJson(raw)) {
            if (!entry.enabled) {
                continue;
            }
            if (entry.isRegex) {
                Pattern pattern = compileRegex(entry.shortcut);
                if (pattern != null) {
                    rules.add(new RegexRule(entry, pattern));
                }
                continue;
            }
            literals.put(entry.shortcut, entry.phrase);
            if (entry.shortcut.length() > maxLen) {
                maxLen = entry.shortcut.length();
            }
        }
        Snapshot built = new Snapshot(enabled, mode, autoSpaceImmediate,
                Collections.unmodifiableMap(literals),
                maxLen, Collections.unmodifiableList(rules));
        cachedEntriesJson = raw;
        cachedSnapshot = built;
        return built;
    }

    private static Snapshot emptySnapshot(boolean enabled, int mode) {
        return new Snapshot(enabled, mode, DEFAULT_AUTO_SPACE_IMMEDIATE,
                Collections.emptyMap(), 0, Collections.emptyList());
    }

    public static void invalidateCache() {
        cachedSnapshot = null;
        cachedEntriesJson = null;
    }

    public static boolean isValidShortcut(String shortcut) {
        if (shortcut == null || shortcut.isEmpty() || shortcut.length() > MAX_SHORTCUT_LENGTH) {
            return false;
        }
        for (int i = 0; i < shortcut.length(); i++) {
            if (Character.isWhitespace(shortcut.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static boolean isValidRegex(String pattern) {
        return compileRegex(pattern) != null;
    }

    private static Pattern compileRegex(String pattern) {
        if (pattern == null || pattern.isEmpty() || pattern.length() > MAX_REGEX_LENGTH) {
            return null;
        }
        if (PATTERN_NESTED_QUANTIFIER.matcher(pattern).find()
                || PATTERN_DOUBLE_QUANTIFIER.matcher(pattern).find()) {
            return null;
        }
        try {
            return Pattern.compile("^(?:" + pattern + ")$");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isValidPhrase(String phrase) {
        return phrase != null && !phrase.trim().isEmpty() && phrase.length() <= MAX_PHRASE_LENGTH;
    }

    public static boolean isValidEntry(Entry entry) {
        if (entry == null || !isValidPhrase(entry.phrase)) {
            return false;
        }
        return entry.isRegex ? isValidRegex(entry.shortcut) : isValidShortcut(entry.shortcut);
    }

    public static boolean upsertEntry(Context context, String previousShortcut,
            String newShortcut, String phrase) {
        Entry previous = previousShortcut == null
                ? null
                : new Entry(previousShortcut, phrase);
        return saveEntry(context, previous, new Entry(newShortcut, phrase));
    }

    /** Insert or replace an entry, keyed by {@link Entry#key()}; {@code previous} may be null. */
    public static boolean saveEntry(Context context, Entry previous, Entry entry) {
        SharedPreferences p = prefs(context);
        if (p == null || !isValidEntry(entry)) {
            return false;
        }
        LinkedHashMap<String, Entry> map = new LinkedHashMap<>();
        for (Entry current : readEntries(context)) {
            map.put(current.key(), current);
        }
        if (previous != null) {
            map.remove(previous.key());
        }
        map.put(entry.key(), entry);
        p.edit().putString(KEY_ENTRIES_JSON, encodeEntriesJson(new ArrayList<>(map.values()))).apply();
        invalidateCache();
        return true;
    }

    public static boolean deleteEntry(Context context, String shortcut) {
        return shortcut != null && deleteEntry(context, new Entry(shortcut, ""));
    }

    public static boolean deleteEntry(Context context, Entry entry) {
        SharedPreferences p = prefs(context);
        if (p == null || entry == null) {
            return false;
        }
        List<Entry> updated = new ArrayList<>();
        boolean removed = false;
        for (Entry current : readEntries(context)) {
            if (entry.key().equals(current.key())) {
                removed = true;
            } else {
                updated.add(current);
            }
        }
        if (!removed) {
            return false;
        }
        p.edit().putString(KEY_ENTRIES_JSON, encodeEntriesJson(updated)).apply();
        invalidateCache();
        return true;
    }

    /** Replace the whole list, keeping the previous list for a one-tap undo. */
    public static boolean saveAllEntries(Context context, List<Entry> entries) {
        SharedPreferences p = prefs(context);
        if (p == null || entries == null) {
            return false;
        }
        for (Entry entry : entries) {
            if (!isValidEntry(entry)) {
                return false;
            }
        }
        String previous = p.getString(KEY_ENTRIES_JSON, "");
        p.edit()
                .putString(KEY_BULK_SNAPSHOT, previous)
                .putString(KEY_ENTRIES_JSON, encodeEntriesJson(entries))
                .apply();
        invalidateCache();
        return true;
    }

    public static boolean hasBulkSnapshot(Context context) {
        SharedPreferences p = prefs(context);
        return p != null && p.contains(KEY_BULK_SNAPSHOT);
    }

    public static boolean restoreBulkSnapshot(Context context) {
        SharedPreferences p = prefs(context);
        if (p == null || !p.contains(KEY_BULK_SNAPSHOT)) {
            return false;
        }
        String previous = p.getString(KEY_BULK_SNAPSHOT, "");
        p.edit()
                .putString(KEY_ENTRIES_JSON, previous)
                .remove(KEY_BULK_SNAPSHOT)
                .apply();
        invalidateCache();
        return true;
    }

    public static List<Entry> parseEntriesJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    continue;
                }
                String s = obj.optString("s", "");
                String p = obj.optString("p", "");
                boolean isRegex = obj.optBoolean("r", false);
                boolean enabled = obj.optBoolean("e", true);
                boolean immediate = obj.optBoolean("i", false);
                Entry entry = new Entry(s, p, isRegex, enabled, immediate);
                if (isValidEntry(entry)) {
                    out.add(entry);
                }
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return out;
    }

    public static String encodeEntriesJson(List<Entry> entries) {
        JSONArray array = new JSONArray();
        if (entries != null) {
            for (Entry e : entries) {
                if (!isValidEntry(e)) {
                    continue;
                }
                try {
                    JSONObject obj = new JSONObject()
                            .put("s", e.shortcut)
                            .put("p", e.phrase);
                    if (e.isRegex) {
                        obj.put("r", true);
                    }
                    if (!e.enabled) {
                        obj.put("e", false);
                    }
                    if (e.expandImmediately) {
                        obj.put("i", true);
                    }
                    array.put(obj);
                } catch (Throwable ignored) {
                    // Skip malformed entry.
                }
            }
        }
        return array.toString();
    }
}
