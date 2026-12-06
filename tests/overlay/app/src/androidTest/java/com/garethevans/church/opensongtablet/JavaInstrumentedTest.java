package com.garethevans.church.opensongtablet;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.chords.ChordTapPopup;
import com.garethevans.church.opensongtablet.customviews.OnScreenInfo;
import com.garethevans.church.opensongtablet.preferences.Preferences;
import com.garethevans.church.opensongtablet.screensetup.Palette;
import com.garethevans.church.opensongtablet.songprocessing.Song;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class JavaInstrumentedTest {
    private Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private void awaitReady(ActivityScenario<MainActivity> scenario) {
        // MainActivity posts setupHelpers/setupViews asynchronously during onCreate.
        // Await the real app readiness flag; the timeout is an assertion, not a skipped test.
        AtomicReference<Boolean> ready = new AtomicReference<>(false);
        long deadline = SystemClock.uptimeMillis() + 30000;
        while (!ready.get() && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> ready.set(activity.getWaitingOnBootUpFragment()));
            if (!ready.get()) SystemClock.sleep(100);
        }
        assertTrue("Activity setup did not complete within 30 seconds", ready.get());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    @Test public void useAppContextAndLaunchMainActivity() {
        assertEquals("com.garethevans.church.opensongtablet.plus", context().getPackageName());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitReady(scenario);
            assertEquals(Lifecycle.State.RESUMED, scenario.getState());
            scenario.onActivity(activity -> {
                assertNotNull(activity.getWindow().getDecorView());
                assertNotNull(activity.getPreferences());
            });
        }
    }

    @Test public void ukrainianResourcesAreLoadedByAndroid() {
        Configuration config = new Configuration(context().getResources().getConfiguration());
        config.setLocale(new Locale("uk"));
        Context uk = context().createConfigurationContext(config);
        assertEquals("Графіт і бурштин", uk.getString(R.string.theme_graphite_amber));
        assertEquals("Наступна аплікатура", uk.getString(R.string.custom_chord_next));
        assertEquals("Нотатка", uk.getString(R.string.note));
    }

    @Test public void interfaceThemesPersistAndHaveDifferentPaletteColors() {
        Context c = context();
        SharedPreferences prefs = c.getSharedPreferences("theme_choice", Context.MODE_PRIVATE);
        String savedMode = prefs.getString("displayMode", null);
        boolean hadDark = prefs.contains("dark");
        boolean savedDark = prefs.getBoolean("dark", false);
        SharedPreferences songPrefs = c.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        String savedSongTheme = songPrefs.getString("appTheme", null);
        try {
            songPrefs.edit().putString("appTheme","charcoalSage").commit();
            prefs.edit().remove("displayMode").commit();
            Palette p = new Palette(c);
            assertEquals("graphiteAmber", p.theme);
            int amber = p.secondaryFixed;
            p.savePref(c, "midnightCyan");
            assertEquals("midnightCyan", new Palette(c).theme);
            assertNotEquals(amber, p.secondaryFixed);
            assertEquals("Interface theme must not change the song theme",
                    "charcoalSage", songPrefs.getString("appTheme", ""));
            int cyan = p.secondaryFixed;
            p.savePref(c, "charcoalSage");
            assertEquals("charcoalSage", new Palette(c).theme);
            assertNotEquals(cyan, p.secondaryFixed);
        } finally {
            SharedPreferences.Editor editor = prefs.edit();
            if (savedMode == null) editor.remove("displayMode"); else editor.putString("displayMode", savedMode);
            if (hadDark) editor.putBoolean("dark", savedDark); else editor.remove("dark");
            editor.commit();
            if (savedSongTheme == null) songPrefs.edit().remove("appTheme").commit();
            else songPrefs.edit().putString("appTheme",savedSongTheme).commit();
        }
    }

    // ActivityScenario.recreate() waits for the entire UI queue to become idle.
    // The app can continuously schedule draw/setup callbacks after RESUMED.
    // Observe the actual recreated instance and its readiness instead.
    private static <T> T onMainBounded(java.util.concurrent.Callable<T> action) throws Exception {
        java.util.concurrent.FutureTask<T> task = new java.util.concurrent.FutureTask<>(action);
        if (!new android.os.Handler(android.os.Looper.getMainLooper()).post(task)) {
            throw new AssertionError("Main thread rejected test action");
        }
        return task.get(10, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static MainActivity awaitResumedReady(
            AtomicReference<MainActivity> resumed, MainActivity previous) throws Exception {
        long deadline = SystemClock.uptimeMillis() + 30000;
        do {
            MainActivity candidate = onMainBounded(() -> {
                MainActivity activity = resumed.get();
                return activity != null && activity != previous && !activity.isDestroyed()
                        && activity.getWaitingOnBootUpFragment() ? activity : null;
            });
            if (candidate != null) return candidate;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("MainActivity did not reach RESUMED and helper readiness");
    }

    @Test public void preferencesPersistAfterActivityRecreation() throws Exception {
        android.app.Application application = (android.app.Application) context().getApplicationContext();
        SharedPreferences raw = context().getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        boolean exists = raw.contains("filterSections");
        boolean savedFilter = raw.getBoolean("filterSections", false);
        AtomicReference<MainActivity> resumed = new AtomicReference<>();
        android.app.Application.ActivityLifecycleCallbacks observer =
                new android.app.Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(android.app.Activity a, android.os.Bundle b) {}
            @Override public void onActivityStarted(android.app.Activity a) {}
            @Override public void onActivityResumed(android.app.Activity a) {
                if (a instanceof MainActivity) resumed.set((MainActivity) a);
            }
            @Override public void onActivityPaused(android.app.Activity a) {}
            @Override public void onActivityStopped(android.app.Activity a) {}
            @Override public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) {}
            @Override public void onActivityDestroyed(android.app.Activity a) {
                if (a instanceof MainActivity) resumed.compareAndSet((MainActivity) a, null);
            }
        };
        try {
            onMainBounded(() -> {
                application.registerActivityLifecycleCallbacks(observer);
                android.content.Intent intent = new android.content.Intent(application, MainActivity.class);
                intent.setAction(android.content.Intent.ACTION_MAIN);
                intent.addCategory(android.content.Intent.CATEGORY_LAUNCHER);
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK |
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                application.startActivity(intent);
                return null;
            });
            MainActivity original = awaitResumedReady(resumed, null);
            onMainBounded(() -> {
                original.getPreferences().setMyPreferenceBoolean("filterSections", !savedFilter);
                original.recreate();
                return null;
            });
            MainActivity recreated = awaitResumedReady(resumed, original);
            onMainBounded(() -> {
                assertNotSame("Must use a genuinely recreated Activity", original, recreated);
                assertTrue("Original Activity must be destroyed", original.isDestroyed());
                assertEquals(!savedFilter,
                        recreated.getPreferences().getMyPreferenceBoolean("filterSections", savedFilter));
                return null;
            });
        } finally {
            try {
                onMainBounded(() -> {
                    application.unregisterActivityLifecycleCallbacks(observer);
                    MainActivity activity = resumed.get();
                    if (activity != null && !activity.isDestroyed()) activity.finish();
                    return null;
                });
            } finally {
                if (exists) raw.edit().putBoolean("filterSections", savedFilter).commit();
                else raw.edit().remove("filterSections").commit();
            }
        }
    }

    @Test public void existingSongXmlCanBeReadFromLocalFile() throws Exception {
        File fixture = File.createTempFile("test-song-", ".xml", context().getCacheDir());
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><song>"
                + "<title>Тестова пісня</title><author>Автор</author><key>C</key>"
                + "<capo>3</capo><lyrics>[V1]\n.C G\n Текст</lyrics><presentation>V1</presentation>"
                + "<preferred_instrument>g</preferred_instrument></song>";
        try (FileOutputStream out = new FileOutputStream(fixture)) {
            out.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitReady(scenario);
            scenario.onActivity(activity -> {
                Song song = new Song();
                song.setFilename(fixture.getName());
                Song result = activity.getLoadSong().readFileAsXML(song, "", Uri.fromFile(fixture), "UTF-8");
                assertEquals("Тестова пісня",result.getTitle());
                assertEquals("Автор", result.getAuthor());
                assertEquals("C",result.getKey());
                assertEquals("3",result.getCapo());
                assertEquals("V1",result.getPresentationorder());
                assertEquals("g",result.getPreferredInstrument());
                assertTrue(result.getLyrics().contains("Текст"));
            });
        } finally {
            assertTrue(fixture.delete() || !fixture.exists());
        }
    }

    @Test public void tappingChordOpensPopupAndArrowsChangeVoicing() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitReady(scenario);
            AtomicReference<TextView> target = new AtomicReference<>();
            AtomicReference<Dialog> dialogRef = new AtomicReference<>();
            AtomicReference<Song> oldSong = new AtomicReference<>();
            SharedPreferences raw = context().getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
            boolean hadPopup = raw.contains("customChordPopup");
            boolean savedPopup = raw.getBoolean("customChordPopup", true);
            boolean hadFormat = raw.contains("chordFormatUsePreferred");
            boolean savedFormat = raw.getBoolean("chordFormatUsePreferred", true);
            try {
                scenario.onActivity(activity -> {
                    oldSong.set(activity.getSong());
                    Song song = new Song();
                    song.setPreferredInstrument("g");
                    song.setDetectedChordFormat(1);
                    activity.setSong(song);
                    activity.getPreferences().setMyPreferenceBoolean("customChordPopup", true);
                    activity.getPreferences().setMyPreferenceBoolean("chordFormatUsePreferred", false);
                    TextView chord = new TextView(activity);
                    chord.setText("C");
                    chord.setTextSize(30);
                    chord.setGravity(Gravity.TOP | Gravity.LEFT);
                    chord.setTag(R.id.custom_chord_popup_target, true);
                    // A dialog keeps this controlled fixture separate from first-run
                    // storage/setup showcases in the underlying Activity window.
                    Dialog dialog = new Dialog(activity);
                    dialog.setContentView(chord, new ViewGroup.LayoutParams(180,100));
                    dialog.show();
                    dialogRef.set(dialog);
                    target.set(chord);
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    TextView chord = target.get();
                    assertNotNull(chord.getLayout());
                    int[] xy = new int[2];
                    chord.getLocationOnScreen(xy);
                    float x = xy[0]+chord.getTotalPaddingLeft()+chord.getPaint().measureText("C")/2;
                    float y = xy[1]+chord.getTotalPaddingTop()+chord.getLayout().getLineBottom(0)/2f;
                    long time = SystemClock.uptimeMillis();
                    MotionEvent event = MotionEvent.obtain(time,time,MotionEvent.ACTION_UP,x,y,0);
                    try {
                        assertTrue(ChordTapPopup.tryOpen(chord,event,activity));
                    } finally { event.recycle(); }
                });
                onView(withText(startsWith("1 / "))).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_next)).perform(click());
                onView(withText(startsWith("2 / "))).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_previous)).perform(click());
                onView(withText(startsWith("1 / "))).check(matches(isDisplayed()));
                pressBack();
            } finally {
                scenario.onActivity(activity -> {
                    activity.setSong(oldSong.get());
                    if (dialogRef.get()!=null) dialogRef.get().dismiss();
                });
                SharedPreferences.Editor ed = raw.edit();
                if (hadPopup) ed.putBoolean("customChordPopup",savedPopup); else ed.remove("customChordPopup");
                if (hadFormat) ed.putBoolean("chordFormatUsePreferred",savedFormat); else ed.remove("chordFormatUsePreferred");
                ed.commit();
            }
        }
    }

    @Test public void capoReminderIndependentOfChordDisplayAndAutoHides() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitReady(scenario);
            AtomicReference<OnScreenInfo> infoRef = new AtomicReference<>();
            AtomicReference<Song> oldSong = new AtomicReference<>();
            AtomicReference<String> oldMode = new AtomicReference<>();
            SharedPreferences raw = context().getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
            boolean hadHide = raw.contains("onscreenCapoHide");
            boolean previousHide = raw.getBoolean("onscreenCapoHide", true);
            boolean hadDisplay = raw.contains("displayCapoChords");
            boolean previousDisplay = raw.getBoolean("displayCapoChords", true);
            boolean hadBoth = raw.contains("displayCapoAndNativeChords");
            boolean previousBoth = raw.getBoolean("displayCapoAndNativeChords", false);
            try {
                scenario.onActivity(activity -> {
                    oldSong.set(activity.getSong());
                    oldMode.set(activity.getMode());
                    activity.setMode(activity.getString(R.string.mode_performance));
                    Song song = new Song();
                    song.setCapo("3");
                    activity.setSong(song);
                    Preferences preferences = activity.getPreferences();
                    preferences.setMyPreferenceBoolean("displayCapoChords",false);
                    preferences.setMyPreferenceBoolean("displayCapoAndNativeChords",false);
                    preferences.setMyPreferenceBoolean("onscreenCapoHide",true);
                    OnScreenInfo info = new OnScreenInfo(activity,null);
                    activity.addContentView(info,new FrameLayout.LayoutParams(200,200, Gravity.CENTER));
                    infoRef.set(info);
                    info.setPreferences(activity,activity);
                    info.dealWithCapo(activity,activity);
                    assertEquals(View.VISIBLE,info.findViewById(R.id.capo).getVisibility());
                });
                long deadline = SystemClock.uptimeMillis()+9000;
                AtomicReference<Integer> visibility = new AtomicReference<>(View.VISIBLE);
                while (visibility.get()!=View.GONE && SystemClock.uptimeMillis()<deadline) {
                    SystemClock.sleep(100);
                    scenario.onActivity(activity -> visibility.set(infoRef.get().findViewById(R.id.capo).getVisibility()));
                }
                assertEquals(View.GONE, visibility.get().intValue());
                scenario.onActivity(activity -> {
                    activity.getSong().setCapo("0");
                    OnScreenInfo info = infoRef.get();
                    info.dealWithCapo(activity,activity);
                    assertEquals(View.GONE,info.findViewById(R.id.capo).getVisibility());
                });
            } finally {
                scenario.onActivity(activity -> {
                    activity.setSong(oldSong.get());
                    activity.setMode(oldMode.get());
                    if (infoRef.get()!=null && infoRef.get().getParent() instanceof FrameLayout) {
                        ((FrameLayout)infoRef.get().getParent()).removeView(infoRef.get());
                    }
                });
                SharedPreferences.Editor ed = raw.edit();
                if (hadHide) ed.putBoolean("onscreenCapoHide",previousHide); else ed.remove("onscreenCapoHide");
                if (hadDisplay) ed.putBoolean("displayCapoChords",previousDisplay); else ed.remove("displayCapoChords");
                if (hadBoth) ed.putBoolean("displayCapoAndNativeChords",previousBoth); else ed.remove("displayCapoAndNativeChords");
                ed.commit();
            }
        }
    }
}
