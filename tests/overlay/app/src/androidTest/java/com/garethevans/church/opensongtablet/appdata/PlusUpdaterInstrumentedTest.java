package com.garethevans.church.opensongtablet.appdata;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.widget.Button;
import android.widget.ProgressBar;
import androidx.core.graphics.ColorUtils;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.screensetup.Palette;
import com.garethevans.church.opensongtablet.screensetup.CustomDarkThemes;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class PlusUpdaterInstrumentedTest {
    private Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    @Test public void automaticCheckPreferencePersistsWithoutDownloading() {
        Context context = context();
        SharedPreferences preferences = context.getSharedPreferences("plus_updates", Context.MODE_PRIVATE);
        boolean hadAutomatic = preferences.contains("automatic");
        boolean savedAutomatic = preferences.getBoolean("automatic", true);
        try {
            PlusUpdater.setEnabled(context, false);
            assertFalse(PlusUpdater.enabled(context));
            PlusUpdater.setEnabled(context, true);
            assertTrue(PlusUpdater.enabled(context));
        } finally {
            SharedPreferences.Editor editor = preferences.edit();
            if (hadAutomatic) editor.putBoolean("automatic", savedAutomatic);
            else editor.remove("automatic");
            editor.commit();
        }
    }

    @Test public void localizedUpdateDetailsFormatOnAndroid() {
        Configuration configuration = new Configuration(context().getResources().getConfiguration());
        configuration.setLocale(new Locale("uk"));
        Context uk = context().createConfigurationContext(configuration);

        assertEquals("Поточна версія: 7.0.5-plus.25\nНова версія: 7.0.5-plus.27",
                uk.getString(R.string.plus_update_versions, "7.0.5-plus.25", "7.0.5-plus.27"));
        assertEquals("Що нового\nЗміни", uk.getString(R.string.plus_update_changelog, "Зміни"));
        assertEquals("54%", uk.getString(R.string.plus_update_progress, 54));
        assertEquals("Пізніше", uk.getString(R.string.plus_update_later));
        assertEquals("Оновити", uk.getString(R.string.plus_update_download));
    }
    @Test public void releaseJsonFiltersDraftAndInstalledVersionAndMergesNextRelease() throws Exception {
        Map<String, String> notes = new LinkedHashMap<>();
        JSONObject latest = new JSONObject("{\"tag_name\":\"v7.0.5-plus.27\",\"draft\":false,"
                + "\"prerelease\":false,\"body\":\"Latest release changes\"}");
        JSONObject older = new JSONObject("{\"tag_name\":\"v7.0.5-plus.26\",\"body\":\"Previous release changes\"}");
        JSONObject installed = new JSONObject("{\"tag_name\":\"v7.0.5-plus.25\",\"body\":\"Installed changes\"}");
        JSONObject draft = new JSONObject("{\"tag_name\":\"v7.0.5-plus.27\",\"draft\":true,\"body\":\"Draft changes\"}");
        JSONObject prerelease = new JSONObject("{\"tag_name\":\"v7.0.5-plus.27\",\"prerelease\":true,\"body\":\"Preview changes\"}");

        PlusUpdater.collectNotes(draft, "en", "7.0.5-plus.25", "7.0.5-plus.27", notes);
        PlusUpdater.collectNotes(prerelease, "en", "7.0.5-plus.25", "7.0.5-plus.27", notes);
        PlusUpdater.collectNotes(installed, "en", "7.0.5-plus.25", "7.0.5-plus.27", notes);
        assertTrue(notes.isEmpty());

        PlusUpdater.collectNotes(latest, "en", "7.0.5-plus.25", "7.0.5-plus.27", notes);
        PlusUpdater.collectNotes(older, "en", "7.0.5-plus.25", "7.0.5-plus.27", notes);
        assertEquals(2, notes.size());
        assertEquals("Latest release changes", notes.get("7.0.5-plus.27"));
        assertEquals("Previous release changes", notes.get("7.0.5-plus.26"));
    }
    @Test public void releaseJsonRequiresExpectedApkAndChecksum() throws Exception {
        String tag = "v7.0.5-plus.27";
        String apk = "OpenSongApp-Plus-7.0.5-plus.27.apk";
        String base = "https://github.com/OlegLyt/OpenSongApp-Plus/releases/download/" + tag + "/";
        JSONObject release = new JSONObject().put("tag_name", tag).put("assets", new org.json.JSONArray()
                .put(new JSONObject().put("name", apk + "-source.zip").put("browser_download_url", base + apk + "-source.zip").put("size", 100))
                .put(new JSONObject().put("name", apk).put("browser_download_url", base + apk).put("size", 34306116))
                .put(new JSONObject().put("name", "SHA256SUMS.txt").put("browser_download_url", base + "SHA256SUMS.txt")));
        assertEquals(34306116L, PlusUpdater.releaseAssetSize(release, tag, apk));
        release.put("draft", true);
        try {
            PlusUpdater.releaseAssetSize(release, tag, apk);
            org.junit.Assert.fail("Draft release accepted");
        } catch (java.io.IOException expected) {
            // Correct: a draft must never be offered for public updates.
        }
    }
    @Test public void updateActionAndProgressAreReadableInEveryInterfaceTheme() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context c = context();
            String[] themes = {"graphiteAmber", "midnightCyan", "charcoalSage", "dark", "light", "amoled", "custom1", "custom2"};
            for (String theme : themes) {
                // Set theme flags without writing shared preferences, then use the real resources.
                Palette palette = new Palette(null);
                palette.savePref(null, theme);
                palette.setColors(c);
                Button action = new Button(c);
                ProgressBar indicator = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
                PlusUpdater.applyUpdateAccent(palette, action, indicator);
                int accent = action.getCurrentTextColor();
                assertTrue(theme + " action contrast", ColorUtils.calculateContrast(accent, palette.background) >= 4.5);
                if (CustomDarkThemes.isCustom(theme)) assertEquals(theme, palette.secondaryFixed, accent);
                assertEquals(theme, accent, indicator.getProgressTintList().getDefaultColor());
                assertEquals(theme, accent, indicator.getIndeterminateTintList().getDefaultColor());
                int track = indicator.getProgressBackgroundTintList().getDefaultColor();
                assertTrue(theme + " progress contrast", ColorUtils.calculateContrast(accent, track) >= 3.0);
                assertTrue(theme + " track contrast", ColorUtils.calculateContrast(track, palette.background) >= 3.0);
                assertTrue(theme + " action remains enabled", action.isEnabled());
            }
        });
    }
}
