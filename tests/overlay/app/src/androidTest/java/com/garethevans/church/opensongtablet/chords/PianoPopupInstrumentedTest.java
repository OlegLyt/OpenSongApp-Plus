package com.garethevans.church.opensongtablet.chords;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.MainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.songprocessing.Song;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PianoPopupInstrumentedTest {
    private void awaitReady(ActivityScenario<MainActivity> scenario) {
        AtomicReference<Boolean> ready = new AtomicReference<>(false);
        long deadline = SystemClock.uptimeMillis() + 30000;
        while (!ready.get() && SystemClock.uptimeMillis() < deadline) {
            scenario.onActivity(activity -> ready.set(activity.getWaitingOnBootUpFragment()));
            if (!ready.get()) SystemClock.sleep(100);
        }
        assertTrue("Activity setup did not complete within 30 seconds", ready.get());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private void openPopup(ActivityScenario<MainActivity> scenario, TextView chord, String instrument) {
        scenario.onActivity(activity -> {
            activity.getSong().setPreferredInstrument(instrument);
            assertNotNull(chord.getLayout());
            int[] xy = new int[2];
            chord.getLocationOnScreen(xy);
            float x = xy[0] + chord.getTotalPaddingLeft() + chord.getPaint().measureText("Am") / 2;
            float y = xy[1] + chord.getTotalPaddingTop() + chord.getLayout().getLineBottom(0) / 2f;
            long time = SystemClock.uptimeMillis();
            MotionEvent event = MotionEvent.obtain(time, time, MotionEvent.ACTION_UP, x, y, 0);
            try {
                assertTrue(ChordTapPopup.tryOpen(chord, event, activity));
            } finally {
                event.recycle();
            }
        });
    }

    @Test public void pianoAndNonGuitarInstrumentUseSamePianoInversions() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        boolean hadPopup = raw.contains("customChordPopup");
        boolean savedPopup = raw.getBoolean("customChordPopup", true);
        boolean hadFormat = raw.contains("chordFormatUsePreferred");
        boolean savedFormat = raw.getBoolean("chordFormatUsePreferred", true);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            awaitReady(scenario);
            AtomicReference<TextView> chordRef = new AtomicReference<>();
            AtomicReference<Dialog> dialogRef = new AtomicReference<>();
            AtomicReference<Song> oldSong = new AtomicReference<>();
            try {
                scenario.onActivity(activity -> {
                    oldSong.set(activity.getSong());
                    Song song = new Song();
                    song.setPreferredInstrument("p");
                    song.setDetectedChordFormat(1);
                    activity.setSong(song);
                    activity.getPreferences().setMyPreferenceBoolean("customChordPopup", true);
                    activity.getPreferences().setMyPreferenceBoolean("chordFormatUsePreferred", false);
                    TextView chord = new TextView(activity);
                    chord.setText("Am");
                    chord.setTextSize(30);
                    chord.setGravity(Gravity.TOP | Gravity.LEFT);
                    chord.setTag(R.id.custom_chord_popup_target, true);
                    // Match the existing chord tap test: a separate dialog avoids
                    // the underlying first-run storage/setup UI.
                    Dialog dialog = new Dialog(activity);
                    dialog.setContentView(chord, new ViewGroup.LayoutParams(240, 140));
                    dialog.show();
                    dialogRef.set(dialog);
                    chordRef.set(chord);
                });
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();

                openPopup(scenario, chordRef.get(), "p");
                onView(withText("1 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription("A 3, C 4, E 4")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_next)).perform(click());
                onView(withText("2 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription("C 3, E 3, A 3")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_next)).perform(click());
                onView(withText("3 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription("E 3, A 3, C 4")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_next)).perform(click());
                onView(withText("1 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_previous)).perform(click());
                onView(withText("3 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_listen)).check(matches(isDisplayed()));
                pressBack();

                openPopup(scenario, chordRef.get(), "u");
                onView(withText("1 / 3")).check(matches(isDisplayed()));
                onView(withContentDescription("A 3, C 4, E 4")).check(matches(isDisplayed()));
                onView(withContentDescription(R.string.custom_chord_next)).perform(click());
                onView(withContentDescription("C 3, E 3, A 3")).check(matches(isDisplayed()));
                pressBack();
            } finally {
                scenario.onActivity(activity -> {
                    activity.setSong(oldSong.get());
                    if (dialogRef.get() != null) dialogRef.get().dismiss();
                });
                SharedPreferences.Editor editor = raw.edit();
                if (hadPopup) editor.putBoolean("customChordPopup", savedPopup);
                else editor.remove("customChordPopup");
                if (hadFormat) editor.putBoolean("chordFormatUsePreferred", savedFormat);
                else editor.remove("chordFormatUsePreferred");
                editor.commit();
            }
        }
    }
}
