package dev.jason.gboardpatches.extension.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Finds a complete mathematical expression immediately before the editor cursor. */
public final class GboardCalculatorSuggestion {
    private static final int MAX_FRACTION_DIGITS = 3;
    private static final int SCIENTIFIC_EXPONENT_THRESHOLD = 12;
    private static final Set<String> KNOWN_IDENTIFIERS = new HashSet<>(Arrays.asList(
            "sqrt", "cbrt", "sin", "cos", "tan", "asin", "acos", "atan",
            "ln", "log", "exp", "abs", "pi", "tau", "phi", "e"));

    private GboardCalculatorSuggestion() {
    }

    public static Candidate fromTextBeforeCursor(CharSequence textBeforeCursor) {
        return fromTextBeforeCursor(textBeforeCursor, GboardCalculatorEngine.AngleMode.DEGREES);
    }

    public static Candidate fromTextBeforeCursor(CharSequence textBeforeCursor,
            GboardCalculatorEngine.AngleMode angleMode) {
        if (textBeforeCursor == null || textBeforeCursor.length() == 0) {
            return null;
        }
        int originalEnd = textBeforeCursor.length();
        int end = originalEnd;
        int trailingSpaceCount = 0;
        while (end > 0 && Character.isWhitespace(textBeforeCursor.charAt(end - 1))) {
            if (textBeforeCursor.charAt(end - 1) != ' ') {
                return null;
            }
            trailingSpaceCount++;
            end--;
        }
        if (trailingSpaceCount > 1) {
            return null;
        }
        if (end > 0 && isEquals(textBeforeCursor.charAt(end - 1))) {
            end--;
        }
        int start = end;
        int lowerBound = Math.max(
                0, end - GboardCalculatorEngine.MAX_EXPRESSION_LENGTH);
        while (start > lowerBound && isExpressionCharacter(textBeforeCursor.charAt(start - 1))) {
            start--;
        }
        if (start == lowerBound && lowerBound > 0
                && isExpressionCharacter(textBeforeCursor.charAt(lowerBound - 1))) {
            return null;
        }
        while (start < end && Character.isWhitespace(textBeforeCursor.charAt(start))) {
            start++;
        }
        start = trimProsePrefix(textBeforeCursor, start, end);
        if (start >= end
                || originalEnd - start > GboardCalculatorEngine.MAX_EXPRESSION_LENGTH
                || hasInvalidWhitespace(textBeforeCursor, start, originalEnd)) {
            return null;
        }
        String expression = textBeforeCursor.subSequence(start, end).toString();
        if (!hasMathContent(expression)) {
            return null;
        }
        GboardCalculatorEngine.Evaluation evaluation =
                GboardCalculatorEngine.evaluate(expression, angleMode);
        if (!evaluation.isValid()) {
            return null;
        }
        String result = formatSuggestionResult(evaluation.getResult());
        return result.isEmpty()
                ? null
                : new Candidate(expression, result, originalEnd - start);
    }

    /**
     * Strips leading prose words from the scanned slice while keeping math identifiers such as
     * {@code sqrt}, {@code sin}, and {@code pi}. "result is √(3/2)" becomes "√(3/2)".
     */
    private static int trimProsePrefix(CharSequence value, int start, int end) {
        int cursor = start;
        while (cursor < end) {
            while (cursor < end && value.charAt(cursor) == ' ') {
                cursor++;
            }
            if (cursor >= end) {
                return end;
            }
            char current = value.charAt(cursor);
            if (!Character.isLetter(current) || isUnicodeConstant(current)) {
                return cursor;
            }
            int wordEnd = cursor;
            while (wordEnd < end && Character.isLetter(value.charAt(wordEnd))) {
                wordEnd++;
            }
            String token = value.subSequence(cursor, wordEnd).toString().toLowerCase(Locale.ROOT);
            if (KNOWN_IDENTIFIERS.contains(token)) {
                return cursor;
            }
            cursor = wordEnd;
        }
        return cursor;
    }

    private static boolean hasInvalidWhitespace(CharSequence value, int start, int end) {
        boolean previousWasSpace = false;
        for (int index = start; index < end; index++) {
            char current = value.charAt(index);
            if (Character.isWhitespace(current) && current != ' ') {
                return true;
            }
            boolean currentIsSpace = current == ' ';
            if (currentIsSpace && previousWasSpace) {
                return true;
            }
            previousWasSpace = currentIsSpace;
        }
        return false;
    }

    private static boolean isEquals(char value) {
        return value == '=' || value == '\uff1d';
    }

    private static boolean isLineBreak(char value) {
        return value == '\n'
                || value == '\r'
                || value == '\u0085'
                || value == '\u2028'
                || value == '\u2029';
    }

    private static boolean isExpressionCharacter(char value) {
        return Character.isDigit(value)
                || Character.isLetter(value)
                || (Character.isWhitespace(value) && !isLineBreak(value))
                || value == '.'
                || value == '+'
                || value == '-'
                || value == '*'
                || value == '/'
                || value == '\u2212'
                || value == '\u00d7'
                || value == '\u00f7'
                || value == '^'
                || value == '%'
                || value == '!'
                || value == '\u221a'
                || value == '\u221b'
                || value == '\u03c0'
                || value == '\u03c4'
                || value == '\u03c6'
                || isSuperscript(value)
                || value == '('
                || value == ')'
                || value == '\uff08'
                || value == '\uff09';
    }

    private static boolean isSuperscript(char value) {
        return value == '\u207b'
                || value == '\u2070'
                || value == '\u00b9'
                || value == '\u00b2'
                || value == '\u00b3'
                || (value >= '\u2074' && value <= '\u2079');
    }

    /**
     * Accepts expressions with at least one operand plus an operator, function, root, postfix
     * marker, superscript, or math constant. Standalone numbers and plain prose stay ignored.
     */
    private static boolean hasMathContent(String expression) {
        boolean operand = false;
        boolean marker = false;
        boolean sawValue = false;
        for (int index = 0; index < expression.length(); index++) {
            char value = expression.charAt(index);
            if (Character.isDigit(value)) {
                operand = true;
                sawValue = true;
            } else if (value == '.') {
                // Part of a number; parseNumber validates it.
            } else if (isUnicodeConstant(value)) {
                // A constant multiplies a preceding operand (2π) and counts as its own operand.
                if (sawValue) {
                    marker = true;
                }
                operand = true;
                sawValue = true;
            } else if (Character.isLetter(value)) {
                int wordEnd = index + 1;
                while (wordEnd < expression.length()
                        && Character.isLetter(expression.charAt(wordEnd))) {
                    wordEnd++;
                }
                String token = expression.substring(index, wordEnd)
                        .toLowerCase(Locale.ROOT);
                if (isFunctionIdentifier(token)) {
                    operand = true;
                    marker = true;
                    sawValue = true;
                } else if (KNOWN_IDENTIFIERS.contains(token)) {
                    // A constant after an operand means implicit multiplication (2pi, 2e).
                    if (sawValue) {
                        marker = true;
                    }
                    operand = true;
                    sawValue = true;
                } else {
                    return false;
                }
                index = wordEnd - 1;
            } else if (value == '\u221a' || value == '\u221b') {
                marker = true;
            } else if (value == '^' || value == '!' || value == '%' || isSuperscript(value)) {
                marker = true;
            } else if (value == '*' || value == '/') {
                marker = true;
            } else if (value == '+' || value == '-') {
                if (sawValue) {
                    marker = true;
                }
            } else if (value == ')') {
                sawValue = true;
            }
        }
        return operand && marker;
    }

    private static boolean isUnicodeConstant(char value) {
        return value == '\u03c0' || value == '\u03c4' || value == '\u03c6';
    }

    private static boolean isFunctionIdentifier(String token) {
        switch (token) {
            case "sqrt":
            case "cbrt":
            case "sin":
            case "cos":
            case "tan":
            case "asin":
            case "acos":
            case "atan":
            case "ln":
            case "log":
            case "exp":
            case "abs":
                return true;
            default:
                return false;
        }
    }

    /** Adds readable spacing around binary operators while leaving unary signs and names intact. */
    private static String formatForDisplay(String expression) {
        StringBuilder output = new StringBuilder(expression.length() + 8);
        for (int index = 0; index < expression.length(); index++) {
            char value = expression.charAt(index);
            if (Character.isWhitespace(value)) {
                continue;
            }
            char operator = value == '\u2212' ? '-' : value == '\u00d7' ? '*' :
                    value == '\u00f7' ? '/' : value;
            if (operator == '+' || operator == '-' || operator == '*'
                    || operator == '/' || operator == '^') {
                boolean unary = (operator == '+' || operator == '-')
                        && isUnarySign(output);
                if (unary) {
                    output.append(value);
                } else {
                    appendSpace(output);
                    output.append(value).append(' ');
                }
            } else {
                output.append(value);
            }
        }
        while (output.length() > 0 && output.charAt(output.length() - 1) == ' ') {
            output.setLength(output.length() - 1);
        }
        return output.toString();
    }

    private static boolean isUnarySign(StringBuilder output) {
        int length = output.length();
        while (length > 0 && output.charAt(length - 1) == ' ') {
            length--;
        }
        if (length == 0) {
            return true;
        }
        char previous = output.charAt(length - 1);
        if (previous == '(' || previous == '\uff08' || previous == '\u221a'
                || previous == '\u221b' || previous == '+' || previous == '-'
                || previous == '*' || previous == '/' || previous == '^') {
            return true;
        }
        // Exponent signs such as 1e-3 stay attached to the number.
        return (previous == 'e' || previous == 'E') && length >= 2
                && (Character.isDigit(output.charAt(length - 2))
                        || output.charAt(length - 2) == '.');
    }

    private static void appendSpace(StringBuilder output) {
        if (output.length() > 0 && output.charAt(output.length() - 1) != ' ') {
            output.append(' ');
        }
    }

    private static String formatSuggestionResult(String rawResult) {
        try {
            BigDecimal value = new BigDecimal(rawResult);
            if (value.compareTo(BigDecimal.ZERO) == 0) {
                return "0";
            }
            BigDecimal normalized = value.stripTrailingZeros();
            int exponent = normalized.precision() - normalized.scale() - 1;
            if (exponent >= SCIENTIFIC_EXPONENT_THRESHOLD) {
                return formatScientific(normalized, exponent);
            }
            BigDecimal rounded = value.scale() > MAX_FRACTION_DIGITS
                    ? value.setScale(MAX_FRACTION_DIGITS, RoundingMode.HALF_UP)
                    : value;
            return rounded.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException ignored) {
            return "";
        }
    }

    private static String formatScientific(BigDecimal value, int exponent) {
        BigDecimal coefficient = value.movePointLeft(exponent);
        if (coefficient.scale() > MAX_FRACTION_DIGITS) {
            coefficient = coefficient.setScale(MAX_FRACTION_DIGITS, RoundingMode.HALF_UP);
        }
        coefficient = coefficient.stripTrailingZeros();
        if (coefficient.abs().compareTo(BigDecimal.TEN) >= 0) {
            coefficient = coefficient.movePointLeft(1).stripTrailingZeros();
            exponent++;
        }
        return coefficient.toPlainString() + "\u00d710" + superscript(exponent);
    }

    private static String superscript(int value) {
        String plain = Integer.toString(value);
        StringBuilder result = new StringBuilder(plain.length());
        for (int index = 0; index < plain.length(); index++) {
            switch (plain.charAt(index)) {
                case '-': result.append('\u207b'); break;
                case '0': result.append('\u2070'); break;
                case '1': result.append('\u00b9'); break;
                case '2': result.append('\u00b2'); break;
                case '3': result.append('\u00b3'); break;
                case '4': result.append('\u2074'); break;
                case '5': result.append('\u2075'); break;
                case '6': result.append('\u2076'); break;
                case '7': result.append('\u2077'); break;
                case '8': result.append('\u2078'); break;
                case '9': result.append('\u2079'); break;
                default: throw new IllegalArgumentException("Unsupported exponent");
            }
        }
        return result.toString();
    }

    public static final class Candidate {
        private final String expression;
        private final String result;
        private final int deleteBeforeCursorCount;

        private Candidate(String expression, String result, int deleteBeforeCursorCount) {
            this.expression = expression;
            this.result = result;
            this.deleteBeforeCursorCount = deleteBeforeCursorCount;
        }

        public String getExpression() {
            return expression;
        }

        public String getEquation() {
            return formatForDisplay(expression) + " = " + result;
        }

        public String getResult() {
            return result;
        }

        public int getDeleteBeforeCursorCount() {
            return deleteBeforeCursorCount;
        }
    }
}
