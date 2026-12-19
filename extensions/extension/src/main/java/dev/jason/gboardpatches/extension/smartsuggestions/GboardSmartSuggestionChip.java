package dev.jason.gboardpatches.extension.smartsuggestions;

import java.util.Objects;

/**
 * One suggestion chip. Tapping it replaces {@link #getReplaceLength()} characters before
 * the cursor with {@link #getInsertText()}, so a detector can offer both a plain insert
 * and a tidy-up of the text it matched.
 */
public final class GboardSmartSuggestionChip {
    private final String id;
    private final String label;
    private final String insertText;
    private final int replaceLength;
    private final boolean replaceSelection;

    public GboardSmartSuggestionChip(String id, String label, String insertText,
            int replaceLength) {
        this(id, label, insertText, replaceLength, false);
    }

    /**
     * @param replaceSelection when true the chip replaces the editor selection instead of
     *     deleting text before the cursor; {@code replaceLength} is then unused.
     */
    public GboardSmartSuggestionChip(String id, String label, String insertText,
            int replaceLength, boolean replaceSelection) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Chip id is required");
        }
        if (label == null || label.isEmpty()) {
            throw new IllegalArgumentException("Chip label is required");
        }
        if (insertText == null) {
            throw new IllegalArgumentException("Chip insert text is required");
        }
        if (replaceLength < 0) {
            throw new IllegalArgumentException("Chip replace length must be >= 0");
        }
        this.id = id;
        this.label = label;
        this.insertText = insertText;
        this.replaceLength = replaceLength;
        this.replaceSelection = replaceSelection;
    }

    /** Chip that only inserts text after the cursor. */
    public static GboardSmartSuggestionChip insert(String id, String label, String insertText) {
        return new GboardSmartSuggestionChip(id, label, insertText, 0);
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public String getInsertText() {
        return insertText;
    }

    public int getReplaceLength() {
        return replaceLength;
    }

    /** True when the chip replaces the current selection rather than text before the cursor. */
    public boolean isReplaceSelection() {
        return replaceSelection;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GboardSmartSuggestionChip that)) {
            return false;
        }
        return replaceLength == that.replaceLength
                && replaceSelection == that.replaceSelection
                && id.equals(that.id)
                && label.equals(that.label)
                && insertText.equals(that.insertText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, label, insertText, replaceLength, replaceSelection);
    }

    @Override
    public String toString() {
        return "GboardSmartSuggestionChip{id=" + id + "}";
    }
}
