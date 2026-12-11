package dev.jason.gboardpatches.extension.calculator;

/** Tracks the active editor session without depending on Android types. */
final class GboardCalculatorSessionState {
    private long generation;
    private boolean inputViewActive;
    private boolean selectionCollapsed;
    private int selectionStart;
    private int selectionEnd;

    long beginInputView() {
        generation++;
        inputViewActive = true;
        selectionCollapsed = false;
        selectionStart = 0;
        selectionEnd = 0;
        return generation;
    }

    void updateSelection(boolean collapsed) {
        updateSelection(collapsed ? 0 : -1, collapsed ? 0 : -2);
    }

    void updateSelection(int start, int end) {
        selectionStart = inputViewActive ? start : 0;
        selectionEnd = inputViewActive ? end : 0;
        selectionCollapsed = inputViewActive && start >= 0 && start == end;
    }

    void endInputView() {
        generation++;
        inputViewActive = false;
        selectionCollapsed = false;
        selectionStart = 0;
        selectionEnd = 0;
    }

    long currentGeneration() {
        return generation;
    }

    boolean canAccept(long expectedGeneration) {
        return inputViewActive
                && selectionCollapsed
                && generation == expectedGeneration;
    }

    boolean hasSelection(long expectedGeneration) {
        return inputViewActive
                && generation == expectedGeneration
                && selectionStart >= 0
                && selectionEnd > selectionStart;
    }

    int selectionLength(long expectedGeneration) {
        return hasSelection(expectedGeneration) ? selectionEnd - selectionStart : 0;
    }
}
