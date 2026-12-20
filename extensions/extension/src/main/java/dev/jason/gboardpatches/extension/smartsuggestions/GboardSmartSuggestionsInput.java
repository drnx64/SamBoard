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
    private final String selectedText;
    private final boolean selectionActive;

    public GboardSmartSuggestionsInput(String textBeforeCursor, Locale locale,
            String editorPackageName) {
        this(textBeforeCursor, locale, editorPackageName, "", false);
    }

    public GboardSmartSuggestionsInput(String textBeforeCursor, Locale locale,
            String editorPackageName, String selectedText, boolean selectionActive) {
        this.textBeforeCursor = textBeforeCursor != null ? textBeforeCursor : "";
        this.locale = locale != null ? locale : Locale.getDefault();
        this.editorPackageName = editorPackageName;
        this.selectedText = selectedText != null ? selectedText : "";
        this.selectionActive = selectionActive;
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

    /** Text between the selection bounds, empty while nothing (or too much) is selected. */
    public String getSelectedText() {
        return selectedText;
    }

    /** True while the editor holds a non-collapsed selection. */
    public boolean hasSelection() {
        return selectionActive;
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
                && Objects.equals(editorPackageName, that.editorPackageName)
                && selectedText.equals(that.selectedText)
                && selectionActive == that.selectionActive;
    }

    @Override
    public int hashCode() {
        return Objects.hash(textBeforeCursor, locale, editorPackageName,
                selectedText, selectionActive);
    }

    @Override
    public String toString() {
        return "GboardSmartSuggestionsInput{chars=" + textBeforeCursor.length()
                + ", selected=" + selectedText.length() + "}";
    }
}
