package dev.jason.gboardpatches.extension.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Small, deterministic arithmetic parser used by the keyboard calculator.
 *
 * <p>Supports four-function arithmetic, exponentiation, factorial and percentage postfix
 * operators, roots, constants, implicit multiplication, and the common trigonometry,
 * logarithm, and exponential functions.</p>
 */
public final class GboardCalculatorEngine {
    static final int MAX_EXPRESSION_LENGTH = 128;
    static final int MAX_BINARY_OPERATIONS = 63;
    private static final int MAX_PARENTHESES_DEPTH = 16;
    private static final int MAX_FACTORIAL_ARGUMENT = 170;
    private static final MathContext MATH_CONTEXT =
            new MathContext(16, RoundingMode.HALF_EVEN);
    private static final MathContext FUNCTION_CONTEXT =
            new MathContext(14, RoundingMode.HALF_EVEN);
    private static final BigDecimal ZERO_SNAP_THRESHOLD = new BigDecimal("1e-13");
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_INTEGER_EXPONENT = BigDecimal.valueOf(512);
    private static final int MAX_EXACT_POWER_DIGITS = 4000;
    private static final BigDecimal PI = BigDecimal.valueOf(Math.PI);
    private static final BigDecimal TAU = BigDecimal.valueOf(Math.PI * 2);
    private static final BigDecimal PHI = BigDecimal.valueOf((1 + Math.sqrt(5)) / 2);
    private static final BigDecimal EULER = BigDecimal.valueOf(Math.E);

    private GboardCalculatorEngine() {
    }

    public enum AngleMode {
        DEGREES,
        RADIANS
    }

    public static Evaluation evaluate(String rawExpression) {
        return evaluate(rawExpression, AngleMode.DEGREES);
    }

    public static Evaluation evaluate(String rawExpression, AngleMode angleMode) {
        if (rawExpression != null && rawExpression.length() > MAX_EXPRESSION_LENGTH) {
            return Evaluation.error("Expression is too long");
        }
        String expression = normalize(rawExpression);
        if (expression.isEmpty()) {
            return Evaluation.empty();
        }
        try {
            Parser parser = new Parser(
                    expression, angleMode == null ? AngleMode.DEGREES : angleMode);
            BigDecimal value = parser.parseExpression();
            parser.skipSpaces();
            if (!parser.isAtEnd()) {
                return Evaluation.error("Unexpected character");
            }
            return Evaluation.valid(format(value));
        } catch (ParseFailure failure) {
            return failure.incomplete
                    ? Evaluation.incomplete()
                    : Evaluation.error(failure.getMessage());
        } catch (ArithmeticException failure) {
            return Evaluation.error("Cannot divide by zero");
        }
    }

    static String normalize(String rawExpression) {
        if (rawExpression == null) {
            return "";
        }
        String trimmed = rawExpression.trim();
        StringBuilder result = new StringBuilder(trimmed.length() + 8);
        for (int index = 0; index < trimmed.length(); index++) {
            char value = trimmed.charAt(index);
            if (isSuperscript(value)) {
                StringBuilder digits = new StringBuilder(4);
                boolean negative = false;
                while (index < trimmed.length() && isSuperscript(trimmed.charAt(index))) {
                    char current = trimmed.charAt(index);
                    if (current == '\u207b') {
                        if (digits.length() == 0) {
                            negative = true;
                        }
                    } else {
                        digits.append((char) ('0' + superscriptDigit(current)));
                    }
                    index++;
                }
                index--;
                if (digits.length() > 0) {
                    result.append('^');
                    if (negative) {
                        result.append('-');
                    }
                    result.append(digits);
                }
                continue;
            }
            switch (value) {
                case '\u2212': result.append('-'); break;
                case '\u00d7': result.append('*'); break;
                case '\u00f7': result.append('/'); break;
                case '\uff08': result.append('('); break;
                case '\uff09': result.append(')'); break;
                case '\u221a': result.append("sqrt"); break;
                case '\u221b': result.append("cbrt"); break;
                case '\u03c0': result.append("pi"); break;
                case '\u03c4': result.append("tau"); break;
                case '\u03c6': result.append("phi"); break;
                default: result.append(value); break;
            }
        }
        return result.toString();
    }

    private static boolean isSuperscript(char value) {
        return value == '\u207b' || superscriptDigit(value) >= 0;
    }

    private static int superscriptDigit(char value) {
        switch (value) {
            case '\u2070': return 0;
            case '\u00b9': return 1;
            case '\u00b2': return 2;
            case '\u00b3': return 3;
            case '\u2074': return 4;
            case '\u2075': return 5;
            case '\u2076': return 6;
            case '\u2077': return 7;
            case '\u2078': return 8;
            case '\u2079': return 9;
            default: return -1;
        }
    }

    private static String format(BigDecimal value) {
        BigDecimal normalized = value.round(MATH_CONTEXT).stripTrailingZeros();
        if (normalized.abs().compareTo(ZERO_SNAP_THRESHOLD) < 0) {
            return "0";
        }
        return normalized.toPlainString();
    }

    public enum Status {
        EMPTY,
        INCOMPLETE,
        VALID,
        ERROR
    }

    public static final class Evaluation {
        private final Status status;
        private final String result;
        private final String message;

        private Evaluation(Status status, String result, String message) {
            this.status = status;
            this.result = result;
            this.message = message;
        }

        public Status getStatus() {
            return status;
        }

        public String getResult() {
            return result;
        }

        public String getMessage() {
            return message;
        }

        public boolean isValid() {
            return status == Status.VALID;
        }

        private static Evaluation empty() {
            return new Evaluation(Status.EMPTY, "", "");
        }

        private static Evaluation incomplete() {
            return new Evaluation(Status.INCOMPLETE, "", "");
        }

        private static Evaluation valid(String result) {
            return new Evaluation(Status.VALID, result, "");
        }

        private static Evaluation error(String message) {
            return new Evaluation(Status.ERROR, "",
                    message == null ? "Invalid expression" : message);
        }
    }

    private static final class Parser {
        private final String expression;
        private final AngleMode angleMode;
        private int index;
        private int depth;
        private int binaryOperations;

        private Parser(String expression, AngleMode angleMode) {
            this.expression = expression;
            this.angleMode = angleMode;
        }

        private BigDecimal parseExpression() throws ParseFailure {
            BigDecimal value = parseTerm();
            while (true) {
                skipSpaces();
                if (consume('+')) {
                    recordBinaryOperation();
                    value = value.add(parseTerm(), MATH_CONTEXT);
                } else if (consume('-')) {
                    recordBinaryOperation();
                    value = value.subtract(parseTerm(), MATH_CONTEXT);
                } else {
                    return value;
                }
            }
        }

        private BigDecimal parseTerm() throws ParseFailure {
            BigDecimal value = parseUnary();
            while (true) {
                skipSpaces();
                if (consume('*')) {
                    recordBinaryOperation();
                    value = value.multiply(parseUnary(), MATH_CONTEXT);
                } else if (consume('/')) {
                    recordBinaryOperation();
                    BigDecimal divisor = parseUnary();
                    if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                        throw new ArithmeticException("division by zero");
                    }
                    value = value.divide(divisor, MATH_CONTEXT);
                } else if (startsImplicitFactor()) {
                    recordBinaryOperation();
                    value = value.multiply(parseUnary(), MATH_CONTEXT);
                } else {
                    return value;
                }
            }
        }

        private boolean startsImplicitFactor() {
            if (isAtEnd()) {
                return false;
            }
            char value = expression.charAt(index);
            return Character.isDigit(value)
                    || value == '.'
                    || value == '('
                    || Character.isLetter(value)
                    || value == '\u221a'
                    || value == '\u221b';
        }

        private BigDecimal parseUnary() throws ParseFailure {
            skipSpaces();
            boolean negative = false;
            while (true) {
                if (consume('+')) {
                    skipSpaces();
                } else if (consume('-')) {
                    negative = !negative;
                    skipSpaces();
                } else {
                    break;
                }
            }
            BigDecimal value = parsePower();
            return negative ? value.negate(MATH_CONTEXT) : value;
        }

        private BigDecimal parsePower() throws ParseFailure {
            BigDecimal value = parsePostfix();
            skipSpaces();
            if (consume('^')) {
                recordBinaryOperation();
                return power(value, parseUnary());
            }
            return value;
        }

        private BigDecimal parsePostfix() throws ParseFailure {
            BigDecimal value = parsePrimary();
            while (true) {
                skipSpaces();
                if (consume('!')) {
                    recordBinaryOperation();
                    value = factorial(value);
                } else if (consume('%')) {
                    recordBinaryOperation();
                    value = value.divide(ONE_HUNDRED, MATH_CONTEXT);
                } else {
                    return value;
                }
            }
        }

        private BigDecimal parsePrimary() throws ParseFailure {
            skipSpaces();
            if (isAtEnd()) {
                throw ParseFailure.incomplete();
            }
            char value = expression.charAt(index);
            if (value == '(') {
                index++;
                return parseGrouped();
            }
            if (Character.isDigit(value) || value == '.') {
                return parseNumber();
            }
            if (Character.isLetter(value)) {
                return parseNamed();
            }
            throw ParseFailure.invalid("Number expected");
        }

        private BigDecimal parseGrouped() throws ParseFailure {
            depth++;
            if (depth > MAX_PARENTHESES_DEPTH) {
                throw ParseFailure.invalid("Too many parentheses");
            }
            BigDecimal value = parseExpression();
            skipSpaces();
            if (!consume(')')) {
                throw isAtEnd()
                        ? ParseFailure.incomplete()
                        : ParseFailure.invalid("Missing closing parenthesis");
            }
            depth--;
            return value;
        }

        private BigDecimal parseNamed() throws ParseFailure {
            int start = index;
            while (!isAtEnd() && Character.isLetter(expression.charAt(index))) {
                index++;
            }
            String name = expression.substring(start, index).toLowerCase(Locale.ROOT);
            switch (name) {
                case "pi": return PI;
                case "tau": return TAU;
                case "phi": return PHI;
                case "e": return EULER;
                default: break;
            }
            if (!isFunctionName(name)) {
                throw ParseFailure.invalid("Unknown symbol");
            }
            skipSpaces();
            BigDecimal argument;
            if (consume('(')) {
                argument = parseGrouped();
            } else {
                skipSpaces();
                if (isAtEnd()) {
                    throw ParseFailure.incomplete();
                }
                argument = parsePostfix();
            }
            return applyFunction(name, argument);
        }

        private BigDecimal parseNumber() throws ParseFailure {
            int start = index;
            boolean decimalSeen = false;
            boolean digitSeen = false;
            while (!isAtEnd()) {
                char value = expression.charAt(index);
                if (Character.isDigit(value)) {
                    digitSeen = true;
                    index++;
                } else if (value == '.' && !decimalSeen) {
                    decimalSeen = true;
                    index++;
                } else {
                    break;
                }
            }
            if (!digitSeen) {
                throw ParseFailure.invalid("Number expected");
            }
            // Scientific notation such as 1e3 or 2.5E-4; a trailing "e" stays Euler's number.
            if (!isAtEnd() && (expression.charAt(index) == 'e' || expression.charAt(index) == 'E')) {
                int exponentStart = index;
                index++;
                boolean signed = false;
                if (!isAtEnd() && (expression.charAt(index) == '+' || expression.charAt(index) == '-')) {
                    signed = true;
                    index++;
                }
                int digitStart = index;
                while (!isAtEnd() && Character.isDigit(expression.charAt(index))) {
                    index++;
                }
                if (digitStart == index || (signed && digitStart == index)) {
                    index = exponentStart;
                }
            }
            try {
                return new BigDecimal(expression.substring(start, index), MATH_CONTEXT);
            } catch (NumberFormatException failure) {
                throw ParseFailure.invalid("Invalid number");
            }
        }

        private BigDecimal applyFunction(String name, BigDecimal argument) throws ParseFailure {
            double input = argument.doubleValue();
            switch (name) {
                case "sqrt":
                    if (argument.signum() < 0) {
                        throw ParseFailure.invalid("Square root requires a non-negative value");
                    }
                    return fromDouble(Math.sqrt(input));
                case "cbrt":
                    return fromDouble(Math.cbrt(input));
                case "abs":
                    return argument.abs(MATH_CONTEXT);
                case "sin":
                    return fromDouble(Math.sin(toRadians(input)));
                case "cos":
                    return fromDouble(Math.cos(toRadians(input)));
                case "tan": {
                    double radians = toRadians(input);
                    double cosine = Math.cos(radians);
                    if (Math.abs(cosine) < 1e-12) {
                        throw ParseFailure.invalid("Tangent is undefined here");
                    }
                    return fromDouble(Math.sin(radians) / cosine);
                }
                case "asin":
                    if (input < -1 || input > 1) {
                        throw ParseFailure.invalid("Arcsine requires a value between -1 and 1");
                    }
                    return fromDouble(toAngle(Math.asin(input)));
                case "acos":
                    if (input < -1 || input > 1) {
                        throw ParseFailure.invalid("Arccosine requires a value between -1 and 1");
                    }
                    return fromDouble(toAngle(Math.acos(input)));
                case "atan":
                    return fromDouble(toAngle(Math.atan(input)));
                case "ln":
                    if (argument.signum() <= 0) {
                        throw ParseFailure.invalid("Logarithm requires a positive value");
                    }
                    return fromDouble(Math.log(input));
                case "log":
                    if (argument.signum() <= 0) {
                        throw ParseFailure.invalid("Logarithm requires a positive value");
                    }
                    return fromDouble(Math.log10(input));
                case "exp":
                    return fromDouble(Math.exp(input));
                default:
                    throw ParseFailure.invalid("Unknown function");
            }
        }

        private double toRadians(double value) {
            return angleMode == AngleMode.DEGREES ? Math.toRadians(value) : value;
        }

        private double toAngle(double radians) {
            return angleMode == AngleMode.DEGREES ? Math.toDegrees(radians) : radians;
        }

        private BigDecimal power(BigDecimal base, BigDecimal exponent) throws ParseFailure {
            BigDecimal stripped = exponent.stripTrailingZeros();
            if (stripped.scale() <= 0 && stripped.abs().compareTo(MAX_INTEGER_EXPONENT) <= 0) {
                int power;
                try {
                    power = stripped.intValueExact();
                } catch (ArithmeticException failure) {
                    power = 0;
                }
                long digits = (long) Math.max(base.precision(), 1) * Math.max(Math.abs(power), 1);
                if (digits <= MAX_EXACT_POWER_DIGITS) {
                    if (power >= 0) {
                        return base.pow(power, MATH_CONTEXT);
                    }
                    if (base.signum() == 0) {
                        throw new ArithmeticException("division by zero");
                    }
                    return BigDecimal.ONE.divide(
                            base.pow(-power, MATH_CONTEXT), MATH_CONTEXT);
                }
            }
            double baseValue = base.doubleValue();
            double exponentValue = exponent.doubleValue();
            if (baseValue < 0 && Double.isFinite(exponentValue)
                    && exponentValue != Math.rint(exponentValue)) {
                throw ParseFailure.invalid("Negative base requires a whole exponent");
            }
            return fromDouble(Math.pow(baseValue, exponentValue));
        }

        private BigDecimal factorial(BigDecimal value) throws ParseFailure {
            BigDecimal stripped = value.stripTrailingZeros();
            if (stripped.scale() > 0 || stripped.signum() < 0) {
                throw ParseFailure.invalid("Factorial requires a whole number");
            }
            if (stripped.compareTo(BigDecimal.valueOf(MAX_FACTORIAL_ARGUMENT)) > 0) {
                throw ParseFailure.invalid("Factorial argument is too large");
            }
            int limit = stripped.intValue();
            BigDecimal result = BigDecimal.ONE;
            for (int factor = 2; factor <= limit; factor++) {
                result = result.multiply(BigDecimal.valueOf(factor), MATH_CONTEXT);
            }
            return result;
        }

        private BigDecimal fromDouble(double value) throws ParseFailure {
            if (!Double.isFinite(value)) {
                throw ParseFailure.invalid("Result is undefined");
            }
            return BigDecimal.valueOf(value).round(FUNCTION_CONTEXT);
        }

        private void recordBinaryOperation() throws ParseFailure {
            binaryOperations++;
            if (binaryOperations > MAX_BINARY_OPERATIONS) {
                throw ParseFailure.invalid("Too many operations");
            }
        }

        private boolean consume(char expected) {
            if (!isAtEnd() && expression.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void skipSpaces() {
            while (!isAtEnd() && Character.isWhitespace(expression.charAt(index))) {
                index++;
            }
        }

        private boolean isAtEnd() {
            return index >= expression.length();
        }
    }

    private static boolean isFunctionName(String name) {
        switch (name) {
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

    private static final class ParseFailure extends Exception {
        private final boolean incomplete;

        private ParseFailure(String message, boolean incomplete) {
            super(message);
            this.incomplete = incomplete;
        }

        private static ParseFailure incomplete() {
            return new ParseFailure("", true);
        }

        private static ParseFailure invalid(String message) {
            return new ParseFailure(message, false);
        }
    }
}
