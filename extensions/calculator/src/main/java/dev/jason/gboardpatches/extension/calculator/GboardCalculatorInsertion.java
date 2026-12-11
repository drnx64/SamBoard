package dev.jason.gboardpatches.extension.calculator;

/** Builds the text committed by the quick-insert chips. */
final class GboardCalculatorInsertion {
    private GboardCalculatorInsertion() {
    }

    static String compose(String symbol, String selectedText) {
        if (symbol == null) {
            return "";
        }
        if (selectedText == null || selectedText.isEmpty()) {
            return symbol;
        }
        if ("\u221a(".equals(symbol)) {
            return "\u221a(" + selectedText + ")";
        }
        if ("(".equals(symbol)) {
            return "(" + selectedText + ")";
        }
        if ("sin(".equals(symbol) || "cos(".equals(symbol) || "log(".equals(symbol)) {
            return symbol + selectedText + ")";
        }
        return symbol;
    }
}
