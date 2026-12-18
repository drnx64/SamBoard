package dev.jason.gboardpatches.extension.textshortcuts;

import android.content.Context;
import android.os.Bundle;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;

import java.lang.reflect.Field;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Covers the destructive bulk-undo row and the inline shortcut search. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class GboardTextShortcutsSettingsFeatureTest {
    private Context context;
    private GboardTextShortcutsSettingsFeature feature;
    private GboardPatchesSettingsContract.FeatureHost host;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        GboardPatchesSettings.preferences(context).edit().clear()
                .putString("pref_settings_ui_language", "en").commit();
        GboardTextShortcutsSettings.prefs(context).edit().clear().commit();
        context.getApplicationInfo().metaData = new Bundle();
        feature = new GboardTextShortcutsSettingsFeature(context);
        host = new GboardPatchesSettingsContract.FeatureHost() {
            public Context getContext() {
                return context;
            }

            public void submit(GboardPatchesSettingsContract.Intent intent) {
            }
        };
    }

    @Test
    public void bulkUndoRowIsDangerousAndRequiresConfirmation() {
        assertFalse(
                "No undo row without a bulk snapshot",
                findDangerRow(feature.buildScreen(host)) != null);

        assertTrue(GboardTextShortcutsSettings.saveAllEntries(context,
                List.of(new GboardTextShortcutsSettings.Entry("brb", "be right back"))));

        GboardPatchesSettingsContract.DangerRow undo =
                findDangerRow(feature.buildScreen(host));
        assertNotNull("Undo row must exist after a bulk save", undo);
        assertNotNull("Undo row must carry a confirm title", undo.getConfirmTitle());
        assertFalse("Confirm title must not be empty",
                undo.getConfirmTitle().trim().isEmpty());
        assertNotNull("Undo row must carry a confirm message", undo.getConfirmMessage());
        assertFalse("Confirm message must not be empty",
                undo.getConfirmMessage().trim().isEmpty());
        assertTrue("Undo row stays enabled", undo.isEnabled());
    }

    @Test
    public void searchFiltersByShortcutAndPhrase() throws Exception {
        assertTrue(GboardTextShortcutsSettings.saveAllEntries(context, List.of(
                new GboardTextShortcutsSettings.Entry("brb", "be right back"),
                new GboardTextShortcutsSettings.Entry("omw", "on my way"),
                new GboardTextShortcutsSettings.Entry("addr", "123 Main Street"))));

        GboardPatchesSettingsContract.Screen screen = feature.buildScreen(host);
        GboardPatchesSettingsContract.Section list = screen.getSections().get(1);
        assertTrue("Search row leads the list",
                list.getItems().get(0) instanceof GboardPatchesSettingsContract.SearchRow);
        assertEquals("Empty query shows every shortcut",
                4, list.getItems().size());

        setQuery("BRB");
        list = feature.buildScreen(host).getSections().get(1);
        assertEquals("Shortcut match narrows to one row", 2, list.getItems().size());
        assertEquals("brb", list.getItems().get(1).getTitle().toString());
        assertTrue("Filtered header shows matched/total",
                feature.buildScreen(host).getSections().get(1).getTitle()
                        .endsWith("(1/3)"));

        setQuery("right back");
        list = feature.buildScreen(host).getSections().get(1);
        assertEquals("Phrase match narrows to one row", 2, list.getItems().size());
        assertEquals("brb", list.getItems().get(1).getTitle().toString());

        setQuery("zzzz");
        list = feature.buildScreen(host).getSections().get(1);
        assertEquals("No match keeps search row plus an info row",
                2, list.getItems().size());
        assertTrue("No-match row is informational",
                list.getItems().get(1) instanceof GboardPatchesSettingsContract.InfoRow);

        setQuery("");
        list = feature.buildScreen(host).getSections().get(1);
        assertEquals("Clearing the query restores every shortcut",
                4, list.getItems().size());
    }

    private static GboardPatchesSettingsContract.DangerRow findDangerRow(
            GboardPatchesSettingsContract.Screen screen) {
        for (GboardPatchesSettingsContract.Row row : screen.getRows()) {
            if (row instanceof GboardPatchesSettingsContract.DangerRow dangerRow) {
                return dangerRow;
            }
        }
        return null;
    }

    private void setQuery(String value) throws Exception {
        Field field = GboardTextShortcutsSettingsFeature.class.getDeclaredField("query");
        field.setAccessible(true);
        field.set(feature, value);
    }
}
