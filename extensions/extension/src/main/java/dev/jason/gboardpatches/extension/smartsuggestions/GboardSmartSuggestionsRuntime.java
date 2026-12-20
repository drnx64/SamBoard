package dev.jason.gboardpatches.extension.smartsuggestions;

import android.content.Context;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;

import dev.jason.gboardpatches.extension.manualincognito.GboardManualIncognitoRuntime;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Coordinates bounded detector runs with the active editor session and owns the chip
 * overlay lifecycle. Detection only ever sees a bounded text window, and nothing typed
 * leaves the device.
 */
public final class GboardSmartSuggestionsRuntime {
    private static final int TEXT_LOOKBACK = 256;
    private static final int MAX_SELECTION = 4000;
    private static final int MAX_CHIPS = 6;
    private static final Object LOCK = new Object();
    private static WeakReference<InputMethodService> activeService = new WeakReference<>(null);
    private static WeakReference<View> activeInputView = new WeakReference<>(null);
    private static WeakReference<GboardSmartSuggestionsOverlay.Handle> activeOverlay =
            new WeakReference<>(null);
    private static List<GboardSmartSuggestionChip> renderedChips = Collections.emptyList();
    private static String lastAppliedInsertText;
    private static boolean enabledForInputView;
    private static boolean sensitiveField;
    private static boolean selectionActive;

    private GboardSmartSuggestionsRuntime() {
    }

    static void onInputViewStarted(Object receiver, boolean enabled) {
        if (!(receiver instanceof InputMethodService service)) {
            hideOverlay();
            return;
        }
        synchronized (LOCK) {
            activeService = new WeakReference<>(service);
            activeInputView.clear();
            enabledForInputView = enabled;
            sensitiveField = enabled && isSensitiveField(service);
            selectionActive = false;
            lastAppliedInsertText = null;
        }
        GboardSmartSuggestionsRegistry.resetTransientState();
        hideOverlay();
    }

    static void onSelectionUpdated(Object receiver, View inputView,
            int selectionStart, int selectionEnd) {
        if (!(receiver instanceof InputMethodService service) || inputView == null) {
            hideOverlay();
            return;
        }
        synchronized (LOCK) {
            activeService = new WeakReference<>(service);
            activeInputView = new WeakReference<>(inputView);
            // A live selection is a valid detection state now: the selection transform
            // detector needs it, and clearing it must refresh back to tail detectors.
            selectionActive = selectionStart != selectionEnd;
            if (skipDetection(enabledForInputView, sensitiveField, incognitoActive())) {
                hideOverlay();
                return;
            }
        }
        postToMain(() -> refresh(service, inputView));
    }

    static void onInputWindowHidden() {
        hideOverlay();
        synchronized (LOCK) {
            activeService.clear();
            activeInputView.clear();
            enabledForInputView = false;
            sensitiveField = false;
            selectionActive = false;
            lastAppliedInsertText = null;
        }
        GboardSmartSuggestionsRegistry.resetTransientState();
    }

    /** True while the text we just inserted still sits at the cursor, so no chip re-offers it. */
    static boolean suppressForAppliedText(String appliedInsertText, String textBeforeCursor) {
        return appliedInsertText != null
                && textBeforeCursor != null
                && textBeforeCursor.endsWith(appliedInsertText);
    }

    /** Private fields and incognito sessions are never scanned. */
    static boolean skipDetection(boolean enabled, boolean sensitiveField,
            boolean incognitoActive) {
        return !enabled || sensitiveField || incognitoActive;
    }

    /** Manual incognito state; an unreadable session fails closed as private. */
    private static boolean incognitoActive() {
        try {
            return GboardManualIncognitoRuntime.applyIncognitoPredicate(false);
        } catch (Throwable ignored) {
            return true;
        }
    }

    static void refresh(InputMethodService service, View inputView) {
        try {
            synchronized (LOCK) {
                if (skipDetection(enabledForInputView, sensitiveField, incognitoActive())
                        || activeService.get() != service
                        || activeInputView.get() != inputView) {
                    hideOverlayNow();
                    return;
                }
            }
            InputConnection connection = service.getCurrentInputConnection();
            GboardSmartSuggestionsInput input = readInput(service, connection);
            if (input == null) {
                hideOverlayNow();
                return;
            }
            // Detection stays quiet until the user edits the text we just inserted.
            if (suppressForAppliedText(lastAppliedInsertText, input.getTextBeforeCursor())) {
                hideOverlayNow();
                return;
            }
            List<GboardSmartSuggestionChip> chips =
                    detect(service, input, GboardSmartSuggestionsRegistry.detectors());
            synchronized (LOCK) {
                if (!enabledForInputView || activeService.get() != service
                        || activeInputView.get() != inputView) {
                    hideOverlayNow();
                    return;
                }
                if (chips.equals(renderedChips) && overlayAttached(inputView)) {
                    return;
                }
            }
            hideOverlayNow();
            if (chips.isEmpty()) {
                return;
            }
            GboardSmartSuggestionsOverlay.Placement placement =
                    GboardSmartSuggestionsOverlay.resolvePlacement(inputView);
            if (placement == null) {
                return;
            }
            GboardSmartSuggestionsOverlay.Handle handle = GboardSmartSuggestionsOverlay.show(
                    placement,
                    chips,
                    chip -> applyChip(service, inputView, chip));
            if (handle == null) {
                return;
            }
            synchronized (LOCK) {
                activeOverlay = new WeakReference<>(handle);
                renderedChips = chips;
            }
        } catch (Throwable ignored) {
            // Detector and overlay failures must never escape into Gboard.
            hideOverlayNow();
        }
    }

    /**
     * Runs the enabled detectors over one input snapshot. Kept static and side-effect
     * free so the pipeline can be unit tested with fake detectors.
     */
    static List<GboardSmartSuggestionChip> detect(Context context,
            GboardSmartSuggestionsInput input, List<SuggestionDetector> detectors) {
        if (context == null || input == null || detectors == null || detectors.isEmpty()) {
            return Collections.emptyList();
        }
        List<GboardSmartSuggestionChip> chips = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (SuggestionDetector detector : detectors) {
            if (chips.size() >= MAX_CHIPS) {
                break;
            }
            try {
                if (detector == null || !detector.isEnabled(context)) {
                    continue;
                }
                // With a selection active only selection-aware detectors may run.
                if (input.hasSelection() && !detector.runsWithSelection()) {
                    continue;
                }
                List<GboardSmartSuggestionChip> found = detector.detect(context, input);
                if (found == null) {
                    continue;
                }
                for (GboardSmartSuggestionChip chip : found) {
                    if (chip != null && seenIds.add(chip.getId())) {
                        chips.add(chip);
                    }
                    if (chips.size() >= MAX_CHIPS) {
                        break;
                    }
                }
            } catch (Throwable ignored) {
                // One misbehaving detector must not silence the rest.
            }
        }
        return chips;
    }

    private static void applyChip(InputMethodService service, View inputView,
            GboardSmartSuggestionChip tapped) {
        try {
            if (service == null || tapped == null) {
                hideOverlayNow();
                return;
            }
            InputConnection connection = service.getCurrentInputConnection();
            GboardSmartSuggestionsInput input = readInput(service, connection);
            if (input == null) {
                hideOverlayNow();
                return;
            }
            // Re-run detection so a tap can never apply a chip against changed text.
            GboardSmartSuggestionChip fresh = null;
            for (GboardSmartSuggestionChip chip : detect(
                    service, input, GboardSmartSuggestionsRegistry.detectors())) {
                if (chip.getId().equals(tapped.getId())) {
                    fresh = chip;
                    break;
                }
            }
            if (fresh == null || connection == null) {
                hideOverlayNow();
                return;
            }
            commitChip(connection, fresh);
            lastAppliedInsertText = nextAppliedText(fresh);
            GboardSmartSuggestionsRegistry.onChipApplied(fresh);
            hideOverlayNow();
        } catch (Throwable ignored) {
            hideOverlayNow();
        }
    }

    /**
     * Text the runtime must stay quiet about after a tap. A selection replacement leaves
     * no text at the cursor, so nothing is remembered; kept static for unit testing.
     */
    static String nextAppliedText(GboardSmartSuggestionChip applied) {
        if (applied == null || applied.isReplaceSelection()) {
            return null;
        }
        return applied.getInsertText();
    }

    /**
     * Writes one chip to the editor. Selection chips replace the selection through
     * {@code commitText} alone; tail chips delete their matched text first. Kept static
     * and side-effect free on purpose so the path can be unit tested with a fake
     * {@link InputConnection}.
     */
    static void commitChip(InputConnection connection, GboardSmartSuggestionChip chip) {
        connection.beginBatchEdit();
        try {
            if (chip.isReplaceSelection()) {
                connection.commitText(chip.getInsertText(), 1);
            } else {
                if (chip.getReplaceLength() > 0) {
                    connection.deleteSurroundingText(chip.getReplaceLength(), 0);
                }
                connection.commitText(chip.getInsertText(), 1);
            }
        } finally {
            connection.endBatchEdit();
        }
    }

    private static GboardSmartSuggestionsInput readInput(InputMethodService service,
            InputConnection connection) {
        if (service == null) {
            return null;
        }
        CharSequence beforeCursor = connection != null
                ? connection.getTextBeforeCursor(TEXT_LOOKBACK, 0) : null;
        String text = beforeCursor != null ? beforeCursor.toString() : "";
        String selectedText = "";
        boolean hasSelection;
        synchronized (LOCK) {
            hasSelection = selectionActive;
        }
        if (hasSelection) {
            CharSequence selected = null;
            try {
                selected = connection != null ? connection.getSelectedText(0) : null;
            } catch (Throwable ignored) {
                // Some editors refuse selection reads; detection then sees an empty one.
            }
            selectedText = selected != null ? selected.toString() : "";
            if (selectedText.length() > MAX_SELECTION) {
                // Too large to transform safely: committing a chip would replace the whole
                // selection with a transform of only its head. Apply re-detects before writing.
                selectedText = "";
            }
        }
        EditorInfo editorInfo = null;
        try {
            editorInfo = service.getCurrentInputEditorInfo();
        } catch (Throwable ignored) {
            // Editor info is optional context; detection still works without it.
        }
        return new GboardSmartSuggestionsInput(
                text,
                resolveLocale(service),
                editorInfo != null ? editorInfo.packageName : null,
                selectedText,
                hasSelection);
    }

    /** Password, number-password, and filtered fields are never scanned. */
    private static boolean isSensitiveField(InputMethodService service) {
        try {
            EditorInfo editorInfo = service.getCurrentInputEditorInfo();
            if (editorInfo == null) {
                return false;
            }
            int inputType = editorInfo.inputType;
            int variation = inputType & EditorInfo.TYPE_MASK_VARIATION;
            if (variation == EditorInfo.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD
                    || variation == EditorInfo.TYPE_TEXT_VARIATION_FILTER
                    || variation == EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD) {
                return true;
            }
        } catch (Throwable ignored) {
            // Fail closed: a field we cannot inspect is not scanned.
            return true;
        }
        return false;
    }

    private static Locale resolveLocale(Context context) {
        try {
            Configuration configuration = context.getResources().getConfiguration();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                    && configuration.getLocales() != null
                    && !configuration.getLocales().isEmpty()) {
                Locale locale = configuration.getLocales().get(0);
                if (locale != null) {
                    return locale;
                }
            }
            if (configuration.locale != null) {
                return configuration.locale;
            }
        } catch (Throwable ignored) {
            // Fall through to the default locale.
        }
        return Locale.getDefault();
    }

    private static boolean overlayAttached(View inputView) {
        GboardSmartSuggestionsOverlay.Handle handle = activeOverlay.get();
        return handle != null && inputView instanceof FrameLayout host
                && handle.isAttachedTo(host);
    }

    private static void hideOverlay() {
        postToMain(GboardSmartSuggestionsRuntime::hideOverlayNow);
    }

    private static void hideOverlayNow() {
        GboardSmartSuggestionsOverlay.Handle handle;
        synchronized (LOCK) {
            handle = activeOverlay.get();
            activeOverlay.clear();
            renderedChips = Collections.emptyList();
        }
        if (handle != null) {
            handle.close();
        }
        View inputView;
        synchronized (LOCK) {
            inputView = activeInputView.get();
        }
        if (inputView instanceof FrameLayout host) {
            GboardSmartSuggestionsOverlay.removeFrom(host);
        }
    }

    private static void postToMain(Runnable action) {
        if (action == null) {
            return;
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
            return;
        }
        new Handler(Looper.getMainLooper()).post(action);
    }
}
