package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorSuggestionTest {
    @Test
    public void exposesEquationAndAnswerWithOrWithoutTrailingEquals() {
        GboardCalculatorSuggestion.Candidate plain = candidate("1+1");
        GboardCalculatorSuggestion.Candidate equals = candidate("1+1=");
        GboardCalculatorSuggestion.Candidate fullWidthEquals = candidate("1+1\uff1d");

        Assert.assertEquals("1 + 1 = 2", plain.getEquation());
        Assert.assertEquals("2", plain.getResult());
        Assert.assertEquals("1 + 1 = 2", equals.getEquation());
        Assert.assertEquals(4, equals.getDeleteBeforeCursorCount());
        Assert.assertEquals("1 + 1 = 2", fullWidthEquals.getEquation());
    }

    @Test
    public void roundsDisplayAndUsesPortableScientificNotation() {
        Assert.assertEquals("8987 + 865.73883 = 9852.739",
                candidate("8987+865.73883").getEquation());
        Assert.assertEquals("1.54\u00d710\u00b2\u00b9",
                candidate("1540000000000*1000000000").getResult());
        Assert.assertEquals("999999999999",
                candidate("999999999999+0").getResult());
    }

    @Test
    public void acceptsSingleSpacesAndFullWidthParenthesesButRejectsInvalidWhitespace() {
        Assert.assertEquals("1 + 1 = 2", candidate("1 + 1 ").getEquation());
        Assert.assertEquals("\uff082 + 3\uff09 / 5 = 1",
                candidate("\uff082+3\uff09/5").getEquation());
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+1  "));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1  +1"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+\t1"));
    }

    @Test
    public void lineBreaksAreHardBoundariesAndEarlierExpressionsDoNotInterfere() {
        GboardCalculatorSuggestion.Candidate candidate = candidate(
                "8.44-67755877785543678=\n\n\n"
                        + "\uff081+2\uff09\u00f71+-*\n\n\n\n1+11");
        Assert.assertEquals("1 + 11 = 12", candidate.getEquation());
        Assert.assertEquals(4, candidate.getDeleteBeforeCursorCount());
        Assert.assertEquals("2 + 3 = 5", candidate("1+\n2+3").getEquation());
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("1+11\n"));
    }

    @Test
    public void rejectsIncompleteInvalidAndTruncatedExpressions() {
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("42"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("2+"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("2+a"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor(
                "1+".repeat(70) + "1"));
    }

    @Test
    public void acceptsScientificExpressionsAndRoundsResults() {
        Assert.assertEquals("\u221a(3 / 2) = 1.225",
                candidate("\u221a(3/2)").getEquation());
        Assert.assertEquals("\u221a9 + 2 ^ 3 = 11",
                candidate("\u221a9 + 2^3").getEquation());
        Assert.assertEquals("2\u03c0 = 6.283", candidate("2\u03c0").getEquation());
        Assert.assertEquals("sin(30) = 0.5", candidate("sin(30)").getEquation());
        Assert.assertEquals("log(1000) + ln(e) = 4",
                candidate("log(1000) + ln(e)").getEquation());
        Assert.assertEquals("5! / 10 = 12", candidate("5! / 10").getEquation());
        Assert.assertEquals("3\u00b2 + 4\u00b2 = 25",
                candidate("3\u00b2 + 4\u00b2").getEquation());
        Assert.assertEquals("\u03c0\u00b2 = 9.87", candidate("\u03c0\u00b2").getEquation());
    }

    @Test
    public void displaySpacingKeepsUnarySignsAndExponentsAttached() {
        Assert.assertEquals("-2 * -3 = 6", candidate("-2*-3").getEquation());
        Assert.assertEquals("1e-3 + 2 = 2.001", candidate("1e-3+2").getEquation());
        Assert.assertEquals("\u221a9 = 3", candidate("\u221a9").getEquation());
        Assert.assertEquals("(2 + 3) * 4 = 20", candidate("(2+3)*4").getEquation());
    }

    @Test
    public void trimsProsePrefixButKeepsLoneConstantsIgnored() {
        Assert.assertEquals("\u221a(3 / 2) = 1.225",
                candidate("the result is \u221a(3/2)").getEquation());
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("\u03c0"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("tau"));
        Assert.assertNull(GboardCalculatorSuggestion.fromTextBeforeCursor("e"));
        Assert.assertEquals("2\u03c0 = 6.283",
                candidate("2\u03c0").getEquation());
    }

    @Test
    public void respectsRequestedAngleMode() {
        Assert.assertEquals("sin(30) = -0.988", GboardCalculatorSuggestion
                .fromTextBeforeCursor("sin(30)",
                        GboardCalculatorEngine.AngleMode.RADIANS).getEquation());
        Assert.assertEquals("1.571", GboardCalculatorSuggestion
                .fromTextBeforeCursor("asin(1)",
                        GboardCalculatorEngine.AngleMode.RADIANS).getResult());
    }

    private static GboardCalculatorSuggestion.Candidate candidate(String value) {
        GboardCalculatorSuggestion.Candidate candidate =
                GboardCalculatorSuggestion.fromTextBeforeCursor(value);
        Assert.assertNotNull(candidate);
        return candidate;
    }
}
