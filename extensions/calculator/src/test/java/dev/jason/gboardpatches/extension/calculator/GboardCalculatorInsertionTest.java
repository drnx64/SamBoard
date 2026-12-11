package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorInsertionTest {
    @Test
    public void insertsSymbolAloneWhenNothingIsSelected() {
        Assert.assertEquals("\u221a(", GboardCalculatorInsertion.compose("\u221a(", null));
        Assert.assertEquals("^", GboardCalculatorInsertion.compose("^", ""));
    }

    @Test
    public void wrapsSelectedTextForGroupingSymbols() {
        Assert.assertEquals("\u221a(3/2)", GboardCalculatorInsertion.compose("\u221a(", "3/2"));
        Assert.assertEquals("(3/2)", GboardCalculatorInsertion.compose("(", "3/2"));
        Assert.assertEquals("sin(30)", GboardCalculatorInsertion.compose("sin(", "30"));
        Assert.assertEquals("cos(30)", GboardCalculatorInsertion.compose("cos(", "30"));
        Assert.assertEquals("log(10)", GboardCalculatorInsertion.compose("log(", "10"));
    }

    @Test
    public void leavesSelectedTextReplacedByPlainSymbols() {
        Assert.assertEquals("^", GboardCalculatorInsertion.compose("^", "3/2"));
        Assert.assertEquals(")", GboardCalculatorInsertion.compose(")", "3/2"));
        Assert.assertEquals("", GboardCalculatorInsertion.compose(null, "3/2"));
    }
}
