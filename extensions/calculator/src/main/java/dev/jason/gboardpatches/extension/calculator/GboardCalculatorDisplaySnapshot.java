package dev.jason.gboardpatches.extension.calculator;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;

/** Immutable identity of one displayed calculator suggestion. */
final class GboardCalculatorDisplaySnapshot {
    private final WeakReference<InputMethodService> service;
    private final WeakReference<FrameLayout> host;
    private final WeakReference<InputConnection> connection;
    private final long sessionGeneration;
    private final GboardCalculatorSuggestion.Candidate candidate;
    private final GboardCalculatorEngine.AngleMode angleMode;
    private final boolean selectionActive;

    GboardCalculatorDisplaySnapshot(InputMethodService service, FrameLayout host,
            InputConnection connection, long sessionGeneration,
            GboardCalculatorSuggestion.Candidate candidate,
            GboardCalculatorEngine.AngleMode angleMode, boolean selectionActive) {
        this.service = new WeakReference<>(service);
        this.host = new WeakReference<>(host);
        this.connection = new WeakReference<>(connection);
        this.sessionGeneration = sessionGeneration;
        this.candidate = candidate;
        this.angleMode = angleMode;
        this.selectionActive = selectionActive;
    }

    boolean matchesCurrent(InputMethodService currentService, View currentView,
            InputConnection currentConnection, long currentGeneration,
            GboardCalculatorSuggestion.Candidate currentCandidate,
            GboardCalculatorEngine.AngleMode currentAngleMode,
            boolean currentSelectionActive) {
        return matchesCurrent(
                currentService, currentView, currentConnection, currentGeneration)
                && matchesCandidate(currentCandidate)
                && matchesAngleMode(currentAngleMode)
                && selectionActive == currentSelectionActive;
    }

    boolean matchesCurrent(InputMethodService currentService, View currentView,
            InputConnection currentConnection, long currentGeneration) {
        return currentService != null
                && service.get() == currentService
                && host.get() == currentView
                && currentConnection != null
                && connection.get() == currentConnection
                && sessionGeneration == currentGeneration;
    }

    boolean matchesCandidate(GboardCalculatorSuggestion.Candidate currentCandidate) {
        if (candidate == null || currentCandidate == null) {
            return candidate == null && currentCandidate == null;
        }
        return candidate.getExpression().equals(currentCandidate.getExpression())
                && candidate.getResult().equals(currentCandidate.getResult())
                && candidate.getDeleteBeforeCursorCount()
                == currentCandidate.getDeleteBeforeCursorCount();
    }

    boolean matchesAngleMode(GboardCalculatorEngine.AngleMode currentAngleMode) {
        return angleMode == currentAngleMode;
    }

    InputMethodService service() {
        return service.get();
    }

    long sessionGeneration() {
        return sessionGeneration;
    }

    GboardCalculatorSuggestion.Candidate candidate() {
        return candidate;
    }
}
