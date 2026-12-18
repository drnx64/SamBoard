package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tail matches that tidy a typed phone number, lowercase an email address, or strip
 * tracking parameters from a URL. Each tidy is idempotent: once applied the pattern
 * no longer matches, so the chip cannot reappear.
 */
final class ContactTidyDetector implements SuggestionDetector {
    static final String ID = "contact_tidy";

    private static final Set<String> TRACKING_PARAMS = Set.of(
            "fbclid", "gclid", "gclsrc", "dclid", "igshid", "mc_cid", "mc_eid",
            "ref", "ref_src", "referrer", "spm", "si", "mkt_tok", "yclid",
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
            "utm_id", "utm_name");

    private static final Pattern TAIL_URL = Pattern.compile("https?://[^\\s<>\"']+\\z",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern TAIL_EMAIL = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\z");

    private static final Pattern TAIL_PHONE = Pattern.compile(
            "\\+?\\d[\\d\\s().-]{6,}\\d\\z");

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
        List<GboardSmartSuggestionChip> chips = new ArrayList<>(2);
        Matcher url = TAIL_URL.matcher(text);
        if (url.find()) {
            String cleaned = stripTracking(url.group());
            if (!cleaned.equals(url.group())) {
                chips.add(new GboardSmartSuggestionChip(
                        "contact_tidy:url", cleaned, cleaned, url.group().length()));
            }
            return chips;
        }
        Matcher email = TAIL_EMAIL.matcher(text);
        if (email.find()) {
            String lower = email.group().toLowerCase(Locale.ROOT);
            if (!lower.equals(email.group())) {
                chips.add(new GboardSmartSuggestionChip(
                        "contact_tidy:email", lower, lower, email.group().length()));
            }
            return chips;
        }
        Matcher phone = TAIL_PHONE.matcher(text);
        if (phone.find()) {
            String compact = compactPhone(phone.group());
            if (!compact.equals(phone.group())) {
                chips.add(new GboardSmartSuggestionChip(
                        "contact_tidy:phone", compact, compact, phone.group().length()));
            }
        }
        return chips;
    }

    private static String stripTracking(String url) {
        int query = url.indexOf('?');
        if (query < 0) {
            return url;
        }
        String base = url.substring(0, query);
        String fragment = "";
        int hash = url.indexOf('#', query);
        if (hash >= 0) {
            fragment = url.substring(hash);
            url = url.substring(0, hash);
        }
        String queryPart = url.substring(query + 1);
        List<String> kept = new ArrayList<>();
        for (String pair : queryPart.split("&", -1)) {
            int equals = pair.indexOf('=');
            String name = equals < 0 ? pair : pair.substring(0, equals);
            if (name.isEmpty() || TRACKING_PARAMS.contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            kept.add(pair);
        }
        if (kept.size() == queryPart.split("&", -1).length) {
            return url + fragment;
        }
        return kept.isEmpty() ? base + fragment : base + "?" + String.join("&", kept) + fragment;
    }

    private static String compactPhone(String phone) {
        boolean plus = phone.startsWith("+");
        StringBuilder digits = new StringBuilder(phone.length());
        for (int i = 0; i < phone.length(); i++) {
            char character = phone.charAt(i);
            if (character >= '0' && character <= '9') {
                digits.append(character);
            }
        }
        return (plus ? "+" : "") + digits;
    }
}
