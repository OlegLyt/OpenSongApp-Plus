package com.garethevans.church.opensongtablet.chords;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.songprocessing.Song;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PianoPopupInstrumentedTest {
    private void openPopup(BoundedMainActivity scenario, TextView chord, String instrument) throws Exception {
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

    @Test public void pianoAndNonGuitarInstrumentUseSamePianoInversions() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        boolean hadPopup = raw.contains("customChordPopup");
        boolean savedPopup = raw.getBoolean("customChordPopup", true);
        boolean hadFormat = raw.contains("chordFormatUsePreferred");
        boolean savedFormat = raw.getBoolean("chordFormatUsePreferred", true);

        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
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
                BoundedMainActivity.awaitLayout(chordRef.get());

                openPopup(scenario, chordRef.get(), "p");
                BoundedMainActivity.assertText("1 / 3", false);
                BoundedMainActivity.assertDescription("A 3, C 4, E 4");
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertText("2 / 3", false);
                BoundedMainActivity.assertDescription("C 3, E 3, A 3");
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertText("3 / 3", false);
                BoundedMainActivity.assertDescription("E 3, A 3, C 4");
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertText("1 / 3", false);
                BoundedMainActivity.clickDescription(R.string.custom_chord_previous);
                BoundedMainActivity.assertText("3 / 3", false);
                BoundedMainActivity.assertDescription(R.string.custom_chord_listen);
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "u");
                BoundedMainActivity.assertText("1 / 3", false);
                BoundedMainActivity.assertDescription("A 3, C 4, E 4");
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertDescription("C 3, E 3, A 3");
                BoundedMainActivity.dismissPopup();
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
