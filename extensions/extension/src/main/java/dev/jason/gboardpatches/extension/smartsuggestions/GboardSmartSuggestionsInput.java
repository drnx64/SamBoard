package dev.jason.gboardpatches.extension.smartsuggestions;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable snapshot of what a detector may look at: the text already typed before the
 * cursor plus the locale and the editing app. Detectors never receive the full buffer,
 * the InputConnection, or any other way to read or write the editor.
 */
public final class GboardSmartSuggestionsInput {
    private final String textBeforeCursor;
    private final Locale locale;
    private final String editorPackageName;

    public GboardSmartSuggestionsInput(String textBeforeCursor, Locale locale,
            String editorPackageName) {
        this.textBeforeCursor = textBeforeCursor != null ? textBeforeCursor : "";
        this.locale = locale != null ? locale : Locale.getDefault();
        this.editorPackageName = editorPackageName;
    }

    public String getTextBeforeCursor() {
        return textBeforeCursor;
    }

    public Locale getLocale() {
        return locale;
    }

    /** Package of the app being typed into, or null when unknown. */
    public String getEditorPackageName() {
        return editorPackageName;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GboardSmartSuggestionsInput that)) {
            return false;
        }
        return textBeforeCursor.equals(that.textBeforeCursor)
                && locale.equals(that.locale)
                && Objects.equals(editorPackageName, that.editorPackageName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(textBeforeCursor, locale, editorPackageName);
    }

    @Override
    public String toString() {
        return "GboardSmartSuggestionsInput{chars=" + textBeforeCursor.length() + "}";
    }
}
