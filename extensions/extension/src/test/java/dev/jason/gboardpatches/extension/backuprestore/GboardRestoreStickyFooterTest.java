package dev.jason.gboardpatches.extension.backuprestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Collections;
import java.util.stream.Stream;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsTestHost;

/** Restore Preview and Restore Result pin their primary card to the sticky footer. */
@RunWith(RobolectricTestRunner.class)
public final class GboardRestoreStickyFooterTest {
    @Test
    public void previewFooterEnablesRestoreOnlyWhenDifferencesExist() {
        Context context = RuntimeEnvironment.getApplication();
        GboardPatchesSettingsTestHost host = new GboardPatchesSettingsTestHost(context);

        GboardPatchesBackupManager.RestorePreview unchanged =
                new GboardPatchesBackupManager.RestorePreview(
                        Collections.emptyList(), 0, 0, 0, 0);
        GboardPatchesSettingsContract.Screen unchangedScreen =
                new GboardPatchesRestorePreviewFeature(
                        context, "{}", Collections.emptySet(), unchanged).buildScreen(host);
        GboardPatchesSettingsContract.Row unchangedFooter = unchangedScreen.getFooterAction();
        assertNotNull(unchangedFooter);
        assertFalse("Restore must stay disabled with no differences",
                footerCard(unchangedFooter, host).isClickable());
        assertFalse("The restore card must not repeat inside the content",
                hasContentActionCard(unchangedScreen));

        GboardPatchesBackupManager.ModuleChange module =
                new GboardPatchesBackupManager.ModuleChange(
                        "editing",
                        "Editing",
                        Collections.singletonList(
                                new GboardPatchesBackupManager.KeyChange(
                                        "pref_long_press_quick_actions_enabled",
                                        GboardPatchesBackupManager.ChangeStatus.CHANGED,
                                        "false",
                                        "true")));
        GboardPatchesBackupManager.RestorePreview changed =
                new GboardPatchesBackupManager.RestorePreview(
                        Collections.singletonList(module), 0, 1, 0, 0);
        GboardPatchesSettingsContract.Screen changedScreen =
                new GboardPatchesRestorePreviewFeature(
                        context, "{}", Collections.emptySet(), changed).buildScreen(host);
        GboardPatchesSettingsContract.Row changedFooter = changedScreen.getFooterAction();
        assertNotNull(changedFooter);
        assertTrue("Restore must be tappable when differences exist",
                footerCard(changedFooter, host).isClickable());
    }

    @Test
    public void resultFooterRestartsGboardWhileDetailsStayInContent() {
        Context context = RuntimeEnvironment.getApplication();
        RestartCapturingHost host = new RestartCapturingHost(context);

        GboardPatchesBackupManager.RestoreResult result =
                new GboardPatchesBackupManager.RestoreResult(
                        true, false, 1, 0, 2, true, null,
                        Collections.singletonList(new GboardPatchesBackupManager.ModuleResult(
                                "editing",
                                "Editing",
                                GboardPatchesBackupManager.ModuleStatus.SUCCESS,
                                null,
                                Collections.singletonList(
                                        new GboardPatchesBackupManager.KeyResult(
                                                "pref_long_press_quick_actions_enabled",
                                                GboardPatchesBackupManager.KeyStatus.RESTORED)))));
        GboardPatchesSettingsContract.Screen screen =
                new GboardPatchesRestoreResultFeature(context, result).buildScreen(host);
        GboardPatchesSettingsContract.Row footer = screen.getFooterAction();
        assertNotNull(footer);
        assertTrue("The details toggle stays a content row",
                hasContentActionCard(screen));

        footerCard(footer, host).performClick();
        assertEquals(1, host.restartCount);

        GboardPatchesBackupManager.RestoreResult empty =
                new GboardPatchesBackupManager.RestoreResult(
                        true, false, 0, 0, 0, true, null, Collections.emptyList());
        GboardPatchesSettingsContract.Screen emptyScreen =
                new GboardPatchesRestoreResultFeature(context, empty).buildScreen(host);
        assertNotNull(emptyScreen.getFooterAction());
        assertFalse("An empty report must not render an empty action section",
                hasContentActionCard(emptyScreen));
        footerCard(emptyScreen.getFooterAction(), host).performClick();
        assertEquals(2, host.restartCount);
    }

    /** The accented action card the footer and details toggle are both built from. */
    private static boolean hasContentActionCard(GboardPatchesSettingsContract.Screen screen) {
        return rows(screen).anyMatch(
                row -> row instanceof GboardPatchesSettingsContract.CustomViewRow);
    }

    private static Stream<GboardPatchesSettingsContract.Row> rows(
            GboardPatchesSettingsContract.Screen screen) {
        return screen.getSections().stream()
                .flatMap(section -> section.getItems().stream());
    }

    /** Builds the footer card view and returns its inner clickable card. */
    private static View footerCard(GboardPatchesSettingsContract.Row footer,
            GboardPatchesSettingsContract.FeatureHost host) {
        assertTrue(footer instanceof GboardPatchesSettingsContract.CustomViewRow);
        View wrapper = ((GboardPatchesSettingsContract.CustomViewRow) footer)
                .getViewFactory().create(host);
        assertTrue(wrapper instanceof ViewGroup);
        View card = ((ViewGroup) wrapper).getChildAt(0);
        assertNotNull(card);
        return card;
    }

    private static final class RestartCapturingHost extends GboardPatchesSettingsTestHost {
        private int restartCount;

        RestartCapturingHost(Context context) {
            super(context);
        }

        @Override
        public void requestTargetRestart() {
            restartCount++;
        }
    }
}
