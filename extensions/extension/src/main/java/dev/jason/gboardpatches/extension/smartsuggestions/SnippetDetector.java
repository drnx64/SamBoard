package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;

import java.util.List;

/** Matches the trailing word against snippet triggers and expands its variables. */
final class SnippetDetector implements SuggestionDetector {
    static final String ID = "snippets";

    private static final int LABEL_LENGTH = 40;

    @Override
    public String id() {
        return ID;
    }

    /** No per-detector pref: the Smart Suggestions master switch gates snippets. */
    @Override
    public boolean isEnabled(Context context) {
        return true;
    }

    @Override
    public List<GboardSmartSuggestionChip> detect(Context context,
            GboardSmartSuggestionsInput input) {
        String text = input.getTextBeforeCursor();
        int tokenStart = text.length();
        while (tokenStart > 0 && !Character.isWhitespace(text.charAt(tokenStart - 1))) {
            tokenStart--;
        }
        if (tokenStart == text.length()) {
            return List.of();
        }
        String token = text.substring(tokenStart);
        String beforeTrigger = text.substring(0, tokenStart);
        for (GboardSnippetsSettings.Snippet snippet
                : GboardSnippetsSettings.readSnippets(context)) {
            if (!snippet.enabled || !snippet.trigger.equals(token)) {
                continue;
            }
            String body = GboardSnippetsSettings.expand(
                    context, snippet.body, input, beforeTrigger);
            if (body.isEmpty()) {
                return List.of();
            }
            return List.of(new GboardSmartSuggestionChip(
                    "snippet:" + snippet.trigger, label(body), body, token.length()));
        }
        return List.of();
    }

    private static String label(String body) {
        String single = body.replace('\n', ' ').replace('\r', ' ').trim();
        return single.length() > LABEL_LENGTH
                ? single.substring(0, LABEL_LENGTH - 1) + "…" : single;
    }
}
