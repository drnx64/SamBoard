package dev.jason.gboardpatches.extension.calculator;

import org.junit.Assert;
import org.junit.Test;

public final class GboardCalculatorSessionStateTest {
    @Test
    public void acceptsOnlyCollapsedSelectionFromTheCurrentInputViewSession() {
        GboardCalculatorSessionState state = new GboardCalculatorSessionState();

        long firstSession = state.beginInputView();
        Assert.assertFalse(state.canAccept(firstSession));
        state.updateSelection(true);
        Assert.assertTrue(state.canAccept(firstSession));
        state.updateSelection(false);
        Assert.assertFalse(state.canAccept(firstSession));

        long secondSession = state.beginInputView();
        state.updateSelection(true);
        Assert.assertFalse(state.canAccept(firstSession));
        Assert.assertTrue(state.canAccept(secondSession));
        state.endInputView();
        Assert.assertFalse(state.canAccept(secondSession));
    }

    @Test
    public void tracksSelectedRangeAndRejectsItForAcceptance() {
        GboardCalculatorSessionState state = new GboardCalculatorSessionState();

        long session = state.beginInputView();
        state.updateSelection(1, 5);
        Assert.assertTrue(state.hasSelection(session));
        Assert.assertEquals(4, state.selectionLength(session));
        Assert.assertFalse(state.canAccept(session));

        state.updateSelection(5, 5);
        Assert.assertFalse(state.hasSelection(session));
        Assert.assertTrue(state.canAccept(session));

        state.updateSelection(-1, -2);
        Assert.assertFalse(state.hasSelection(session));
        Assert.assertFalse(state.canAccept(session));

        state.endInputView();
        Assert.assertFalse(state.hasSelection(session));
    }
}
