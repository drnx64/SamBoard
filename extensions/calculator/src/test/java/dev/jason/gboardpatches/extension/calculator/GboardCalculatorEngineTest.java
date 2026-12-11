package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorEngineTest {
    @Test
    public void appliesOperatorPrecedenceParenthesesAndUnicodeOperators() {
        assertResult("2+3*4", "14");
        assertResult("(2+3)*4", "20");
        assertResult("\uff082+3\uff09/5", "1");
        assertResult("12.5\u00d72\u22125\u00f72", "22.5");
    }

    @Test
    public void supportsUnarySignsAndSixteenDigitArithmeticPrecision() {
        assertResult("-2*-3", "6");
        assertResult("-(2+3)", "-5");
        assertResult("12345678901234567+0", "12345678901234570");
    }

    @Test
    public void distinguishesIncompleteInvalidAndOversizedExpressions() {
        Assert.assertEquals(GboardCalculatorEngine.Status.INCOMPLETE,
                GboardCalculatorEngine.evaluate("2+").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.INCOMPLETE,
                GboardCalculatorEngine.evaluate("(2+3").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("2+a").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("1/0").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate(" ".repeat(128) + "1+1").getStatus());
    }

    @Test
    public void enforcesOperatorAndParenthesesBudgets() {
        assertResult("1+".repeat(63) + "1", "64");
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("1+".repeat(64) + "1").getStatus());
        assertResult("(".repeat(16) + "1+1" + ")".repeat(16), "2");
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate(
                        "(".repeat(17) + "1+1" + ")".repeat(17)).getStatus());
    }

    @Test
    public void handlesMaximumLengthNumbersAndUnaryPrefixesWithinFixedBudgets() {
        String left = "1" + "0".repeat(62);
        String right = "1" + "0".repeat(63);
        assertResult(left + "*" + right, "1" + "0".repeat(125));
        assertResult("-".repeat(120) + "1+1", "2");
    }

    @Test
    public void evaluatesScientificOperatorsFunctionsAndConstants() {
        assertResult("\u221a(3/2)", "1.2247448713916");
        assertResult("\u221a9+2^3", "11");
        assertResult("2\u03c0", "6.283185307179586");
        assertResult("5!/10", "12");
        assertResult("3\u00b2+4\u00b2", "25");
        assertResult("50%", "0.5");
        assertResult("cbrt(27)", "3");
        assertResult("log(1000)+ln(e)", "4");
        assertResult("tan(45)", "1");
        assertResult("asin(1)", "90");
        assertResult("exp(0)", "1");
        assertResult("abs(-7)", "7");
        assertResult("\u03c4/2", "3.141592653589793");
    }

    @Test
    public void appliesAngleModeToTrigonometry() {
        assertResult("sin(30)", "0.5");
        Assert.assertEquals("0.5", GboardCalculatorEngine.evaluate(
                "sin(30)", GboardCalculatorEngine.AngleMode.DEGREES).getResult());
        Assert.assertEquals("-0.98803162409286", GboardCalculatorEngine.evaluate(
                "sin(30)", GboardCalculatorEngine.AngleMode.RADIANS).getResult());
        Assert.assertEquals("1", GboardCalculatorEngine.evaluate(
                "cos(0)", GboardCalculatorEngine.AngleMode.RADIANS).getResult());
        Assert.assertEquals("90", GboardCalculatorEngine.evaluate(
                "asin(1)", GboardCalculatorEngine.AngleMode.DEGREES).getResult());
        Assert.assertEquals("1.5707963267949", GboardCalculatorEngine.evaluate(
                "asin(1)", GboardCalculatorEngine.AngleMode.RADIANS).getResult());
    }

    @Test
    public void snapsFloatingNoiseToZeroAndRejectsUndefinedFunctions() {
        assertResult("sin(180)", "0");
        assertResult("cos(90)", "0");
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("tan(90)").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("\u221a(-1)").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("ln(0)").getStatus());
        Assert.assertEquals(GboardCalculatorEngine.Status.ERROR,
                GboardCalculatorEngine.evaluate("asin(2)").getStatus());
    }

    private static void assertResult(String expression, String expected) {
        GboardCalculatorEngine.Evaluation evaluation =
                GboardCalculatorEngine.evaluate(expression);
        Assert.assertEquals(GboardCalculatorEngine.Status.VALID, evaluation.getStatus());
        Assert.assertEquals(expected, evaluation.getResult());
    }
}
