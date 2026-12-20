package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offers one copied verification code as a tap-to-insert chip.
 *
 * <p>Privacy contract: the clipboard is read in memory only. The code never leaves the
 * device, is never logged, never written to preferences, and never written back to the
 * clipboard. An applied clipboard value is remembered by an in-memory hash so the same
 * content is not re-offered; the bounded set is cleared with the input window. Password
 * fields and incognito sessions are already excluded by the runtime gate upstream.</p>
 */
public final class OtpDetector implements SuggestionDetector {
    static final String ID = "otp";

    /** Reads the primary clip; implementations must be null and denial safe. */
    interface ClipboardSource {
        String read(Context context);
    }

    private static final int MAX_SUPPRESSED = 16;
    private static final int MAX_CLIPBOARD_CHARS = 4096;

    private static final String KEYWORD =
            "code|otp|pin|password|passcode|verification|verify|auth|2fa|tfa|one[- ]time";
    private static final String VALUE = "(\\d{4,8}|\\d{3}[ -]\\d{3})";

    /** Clipboard with the keyword first: "your verification code is 482913". */
    private static final Pattern KEYWORD_FIRST = Pattern.compile(
            "(?i)\\b(?:" + KEYWORD + ")\\b[^0-9]{0,20}" + VALUE + "(?![A-Za-z0-9])");

    /** Clipboard with the value first: "456 789 is your password". */
    private static final Pattern VALUE_FIRST = Pattern.compile(
            "(?i)(?<![A-Za-z0-9])" + VALUE + "(?![A-Za-z0-9])[^0-9]{0,20}"
                    + "(?:is\\s+your|your)\\s+(?:code|otp|pin|password|passcode)");

    /** Clipboard with the sender prefix: "G-654321". */
    private static final Pattern SENDER_CODE = Pattern.compile(
            "(?i)\\bG-(\\d{4,8})(?![A-Za-z0-9])");

    /** Clipboard holding nothing but the code. */
    private static final Pattern BARE = Pattern.compile("^\\s*(\\d{4,8})\\s*$");

    /** Typed tail: "my code is 123456" is cleaned to "123456". */
    private static final Pattern TAIL = Pattern.compile(
            "(?i)(?<![A-Za-z0-9])((?:" + KEYWORD + ")\\b[^0-9]{0,20}" + VALUE
                    + "(?![A-Za-z0-9]))\\z");

    private final ClipboardSource clipboard;
    private final Map<String, Boolean> suppressed =
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > MAX_SUPPRESSED;
                }
            };

    OtpDetector() {
        this(OtpDetector::readSystemClipboard);
    }

    /** Clipboard source injection keeps tests free of a real clipboard. */
    OtpDetector(ClipboardSource clipboard) {
        this.clipboard = clipboard;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isEnabled(Context context) {
        return GboardSmartSuggestionsSettings.readDetectorEnabled(
                context, ID, GboardSmartSuggestionsSettings.defaultDetectorEnabled(ID));
    }

    @Override
    public List<GboardSmartSuggestionChip> detect(Context context,
            GboardSmartSuggestionsInput input) {
        String text = input.getTextBeforeCursor();
        // The typed phrase sits at the cursor, so it wins over anything on the clipboard.
        GboardSmartSuggestionChip typed = typedChip(text);
        if (typed != null) {
            return List.of(typed);
        }
        String content = clipboard.read(context);
        if (content == null || content.isEmpty()) {
            return List.of();
        }
        String code = extractCode(content);
        if (code == null || text.trim().endsWith(code)) {
            // No code in the clipboard, or it already sits at the cursor.
            return List.of();
        }
        String key = hash(content);
        if (suppressed.get(key) != null) {
            return List.of();
        }
        return List.of(new GboardSmartSuggestionChip("otp:clip:" + key, code, code, 0));
    }

    @Override
    public void onChipApplied(GboardSmartSuggestionChip chip) {
        if (chip != null && chip.getId().startsWith("otp:clip:")) {
            suppressed.put(chip.getId().substring("otp:clip:".length()), Boolean.TRUE);
        }
    }

    @Override
    public void resetTransientState() {
        suppressed.clear();
    }

    /** Cleans a typed phrase such as "my code is 123456" down to the bare code. */
    private static GboardSmartSuggestionChip typedChip(String text) {
        if (text.isEmpty()) {
            return null;
        }
        Matcher matcher = TAIL.matcher(text);
        if (!matcher.find() || !plausible(text, matcher.start(2), matcher.end(2),
                matcher.group(2), true)) {
            return null;
        }
        String code = normalize(matcher.group(2));
        int replaceLength = text.length() - matcher.start(1);
        return new GboardSmartSuggestionChip("otp:typed:" + code, code, code, replaceLength);
    }

    /** First plausible value in the clipboard, or null when it holds no code. */
    private static String extractCode(String content) {
        String text = content.length() > MAX_CLIPBOARD_CHARS
                ? content.substring(0, MAX_CLIPBOARD_CHARS)
                : content;
        Matcher matcher = KEYWORD_FIRST.matcher(text);
        if (matcher.find() && plausible(text, matcher.start(1), matcher.end(1),
                matcher.group(1), true)) {
            return normalize(matcher.group(1));
        }
        matcher = VALUE_FIRST.matcher(text);
        if (matcher.find() && plausible(text, matcher.start(1), matcher.end(1),
                matcher.group(1), true)) {
            return normalize(matcher.group(1));
        }
        matcher = SENDER_CODE.matcher(text);
        if (matcher.find() && plausible(text, matcher.start(1), matcher.end(1),
                matcher.group(1), true)) {
            return normalize(matcher.group(1));
        }
        matcher = BARE.matcher(text);
        if (matcher.find() && plausible(text, matcher.start(1), matcher.end(1),
                matcher.group(1), false)) {
            return matcher.group(1);
        }
        return null;
    }

    /**
     * Rejects values that look like phone numbers, prices, years, order numbers, or URL
     * fragments instead of a verification code.
     */
    private static boolean plausible(String text, int start, int end, String value,
            boolean keywordContext) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("http://") || lower.contains("https://")
                || lower.contains("www.")) {
            return false;
        }
        if (start > 0) {
            char before = text.charAt(start - 1);
            if ("+.,$/\u20ac\u00a3\u00a5\u20b9".indexOf(before) >= 0) {
                return false;
            }
            int window = Math.max(0, start - 25);
            if (lower.substring(window, start).contains("order")) {
                return false;
            }
        }
        if (end < text.length()) {
            char after = text.charAt(end);
            if ((after == '.' || after == ',')
                    && end + 1 < text.length()
                    && Character.isDigit(text.charAt(end + 1))) {
                return false;
            }
        }
        if (!keywordContext && value.length() == 4) {
            int number = Integer.parseInt(value);
            if (number >= 1900 && number <= 2099) {
                // A bare four-digit clipboard value is a year, not a code.
                return false;
            }
        }
        return true;
    }

    /** Spaced or hyphenated groups collapse: "456 789" becomes "456789". */
    private static String normalize(String value) {
        return value.replace(" ", "").replace("-", "");
    }

    /** In-memory identity for one clipboard content; never leaves the process. */
    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder(16);
            for (int index = 0; index < 8; index++) {
                key.append(Character.forDigit((hashed[index] >>> 4) & 0xf, 16));
                key.append(Character.forDigit(hashed[index] & 0xf, 16));
            }
            return key.toString();
        } catch (Exception unavailable) {
            return String.format(Locale.ROOT, "%08x", value.hashCode());
        }
    }

    /** Reads the primary clip; a denied or missing clipboard simply reads as null. */
    private static String readSystemClipboard(Context context) {
        try {
            ClipboardManager manager = (ClipboardManager)
                    context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null) {
                return null;
            }
            ClipData clip = manager.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) {
                return null;
            }
            CharSequence text = clip.getItemAt(0).coerceToText(context);
            return text != null ? text.toString() : null;
        } catch (Throwable denied) {
            return null;
        }
    }
}
