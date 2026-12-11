package dev.jason.gboardpatches.extension.textshortcuts;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-text bulk format for Text Shortcuts:
 *
 * <pre>
 * === trigger ===
 * replacement
 *
 * === regex: ^(\d+);deg$ ===
 * $1°
 * </pre>
 *
 * Blank lines inside a replacement are preserved. Append {@code !immediate} to a header trigger
 * to expand regex rules on every keystroke instead of waiting for Space/punctuation.
 */
public final class GboardTextShortcutsBulk {
    private static final String HEADER = "===";
    private static final String REGEX_PREFIX = "regex:";
    private static final String IMMEDIATE_SUFFIX = "!immediate";

    private GboardTextShortcutsBulk() {
    }

    public static final class Problem {
        public final int line;
        public final String message;

        Problem(int line, String message) {
            this.line = line;
            this.message = message;
        }
    }

    public static final class ParseResult {
        public final List<GboardTextShortcutsSettings.Entry> entries;
        public final List<Problem> problems;

        ParseResult(List<GboardTextShortcutsSettings.Entry> entries, List<Problem> problems) {
            this.entries = entries;
            this.problems = problems;
        }

        public boolean hasProblems() {
            return !problems.isEmpty();
        }
    }

    public static final class Diff {
        public final List<GboardTextShortcutsSettings.Entry> added;
        public final List<GboardTextShortcutsSettings.Entry> updated;
        public final List<GboardTextShortcutsSettings.Entry> deleted;

        Diff(List<GboardTextShortcutsSettings.Entry> added,
                List<GboardTextShortcutsSettings.Entry> updated,
                List<GboardTextShortcutsSettings.Entry> deleted) {
            this.added = added;
            this.updated = updated;
            this.deleted = deleted;
        }
    }

    public static ParseResult parse(String text) {
        List<GboardTextShortcutsSettings.Entry> entries = new ArrayList<>();
        List<Problem> problems = new ArrayList<>();
        Map<String, Integer> seen = new LinkedHashMap<>();
        if (text == null || text.trim().isEmpty()) {
            return new ParseResult(entries, problems);
        }
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        int index = 0;
        while (index < lines.length) {
            String line = lines[index];
            if (line.trim().isEmpty()) {
                index++;
                continue;
            }
            if (!isHeader(line)) {
                problems.add(new Problem(index + 1, "expected === header ==="));
                index++;
                continue;
            }
            int headerLine = index + 1;
            String header = line.trim().substring(HEADER.length(), line.trim().length() - HEADER.length()).trim();
            boolean isRegex = false;
            boolean immediate = false;
            if (header.toLowerCase().endsWith(IMMEDIATE_SUFFIX)) {
                immediate = true;
                header = header.substring(0, header.length() - IMMEDIATE_SUFFIX.length()).trim();
            }
            if (header.regionMatches(true, 0, REGEX_PREFIX, 0, REGEX_PREFIX.length())) {
                isRegex = true;
                header = header.substring(REGEX_PREFIX.length()).trim();
            }
            if (header.isEmpty()) {
                problems.add(new Problem(headerLine, "empty trigger"));
            }

            index++;
            StringBuilder body = new StringBuilder();
            while (index < lines.length && !isHeader(lines[index])) {
                body.append(lines[index]).append('\n');
                index++;
            }
            String replacement = body.toString().trim();

            GboardTextShortcutsSettings.Entry entry = new GboardTextShortcutsSettings.Entry(
                    header, replacement, isRegex, true, immediate);
            if (header.isEmpty()) {
                continue;
            }
            if (replacement.isEmpty()) {
                problems.add(new Problem(headerLine, "empty replacement"));
                continue;
            }
            if (!GboardTextShortcutsSettings.isValidEntry(entry)) {
                problems.add(new Problem(headerLine, isRegex
                        ? "invalid regex pattern"
                        : "invalid trigger"));
                continue;
            }
            if (seen.put(entry.key(), headerLine) != null) {
                problems.add(new Problem(headerLine, "duplicate trigger"));
                continue;
            }
            entries.add(entry);
        }
        return new ParseResult(entries, problems);
    }

    public static String format(List<GboardTextShortcutsSettings.Entry> entries) {
        if (entries == null || entries.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (GboardTextShortcutsSettings.Entry entry : entries) {
            if (entry == null) {
                continue;
            }
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(HEADER).append(' ');
            if (entry.isRegex) {
                out.append(REGEX_PREFIX).append(' ');
            }
            out.append(entry.shortcut);
            if (entry.expandImmediately) {
                out.append(' ').append(IMMEDIATE_SUFFIX);
            }
            out.append(' ').append(HEADER).append('\n');
            out.append(entry.phrase).append('\n');
        }
        return out.toString();
    }

    public static Diff diff(List<GboardTextShortcutsSettings.Entry> before,
            List<GboardTextShortcutsSettings.Entry> after) {
        Map<String, GboardTextShortcutsSettings.Entry> oldMap = keyed(before);
        Map<String, GboardTextShortcutsSettings.Entry> newMap = keyed(after);
        List<GboardTextShortcutsSettings.Entry> added = new ArrayList<>();
        List<GboardTextShortcutsSettings.Entry> updated = new ArrayList<>();
        List<GboardTextShortcutsSettings.Entry> deleted = new ArrayList<>();
        for (GboardTextShortcutsSettings.Entry entry : newMap.values()) {
            GboardTextShortcutsSettings.Entry previous = oldMap.get(entry.key());
            if (previous == null) {
                added.add(entry);
            } else if (!previous.sameContent(entry)) {
                updated.add(entry);
            }
        }
        for (GboardTextShortcutsSettings.Entry entry : oldMap.values()) {
            if (!newMap.containsKey(entry.key())) {
                deleted.add(entry);
            }
        }
        return new Diff(added, updated, deleted);
    }

    private static Map<String, GboardTextShortcutsSettings.Entry> keyed(
            List<GboardTextShortcutsSettings.Entry> entries) {
        Map<String, GboardTextShortcutsSettings.Entry> out = new LinkedHashMap<>();
        if (entries != null) {
            for (GboardTextShortcutsSettings.Entry entry : entries) {
                if (entry != null) {
                    out.put(entry.key(), entry);
                }
            }
        }
        return out;
    }

    private static boolean isHeader(String line) {
        String trimmed = line.trim();
        return trimmed.length() >= HEADER.length() * 2
                && trimmed.startsWith(HEADER)
                && trimmed.endsWith(HEADER);
    }
}
