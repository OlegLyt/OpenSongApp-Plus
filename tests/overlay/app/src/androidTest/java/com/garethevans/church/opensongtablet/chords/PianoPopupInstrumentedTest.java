package com.garethevans.church.opensongtablet.chords;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.TextView;
import android.webkit.WebView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.songprocessing.Song;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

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

    // Look at the actual visible popup, rather than asking the production voicing
    // generator what it would return. This keeps the integration assertions independent.
    private static boolean visible(View view) {
        return view.isAttachedToWindow() && view.isShown()
                && view.getWindowVisibility() == View.VISIBLE
                && view.getGlobalVisibleRect(new Rect());
    }

    private static View find(View view, Predicate<View> predicate) {
        if (visible(view) && predicate.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View result = find(group.getChildAt(i), predicate);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static View popupRoot() {
        String listen = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getString(R.string.custom_chord_listen);
        for (View root : WindowInspector.getGlobalWindowViews()) {
            if (find(root, view -> listen.contentEquals(
                    view.getContentDescription() == null ? "" : view.getContentDescription())) != null) {
                return root;
            }
        }
        throw new AssertionError("Chord popup is not visible");
    }

    private static String text(View view) {
        return view instanceof TextView ? ((TextView) view).getText().toString() : "";
    }

    private static final class FrettedState {
        final String shape;
        final int index, count;

        FrettedState(String shape, String counter) {
            this.shape = shape;
            String[] numbers = counter.split(" / ");
            index = Integer.parseInt(numbers[0]);
            count = Integer.parseInt(numbers[1]);
        }
    }

    private static FrettedState assertFretted(int index, int[] tuning) throws Exception {
        BoundedMainActivity.assertText(index + " / ", true);
        return BoundedMainActivity.onMain(() -> {
            View root = popupRoot();
            assertNotNull("A visible fretboard must be used", find(root,
                    view -> view.getClass().getSimpleName().equals("Fretboard")));
            assertNull("A fretted instrument must not display a piano keyboard",
                    find(root, view -> view instanceof PianoKeyboard));
            View title = find(root, view -> text(view).equals("Am"));
            View summary = find(root, view -> text(view).matches("[x0-9]+(?:\\s+[x0-9]+)+"));
            View counter = find(root, view -> text(view).matches("[0-9]+ / [0-9]+"));
            assertNotNull("Actual chord title", title);
            assertNotNull("Actual variant counter", counter);
            assertNotNull("Fingering summary", summary);
            assertHeaderLayout((TextView) title, (TextView) summary);
            FrettedState result = new FrettedState(text(summary), text(counter));
            assertEquals(index, result.index);
            assertTrue("There must be multiple playable Am fingerings", result.count >= 2);
            String[] strings = result.shape.trim().split("\\s+");
            assertEquals("Displayed string count must match the selected instrument", tuning.length, strings.length);
            int actualMask = 0;
            for (int i = 0; i < strings.length; i++) {
                if (strings[i].equals("x")) continue;
                int fret = Integer.parseInt(strings[i]);
                assertTrue("Displayed fret must be nonnegative", fret >= 0);
                actualMask |= 1 << ((tuning[i] + fret) % 12);
            }
            int expectedMask = (1 << 9) | (1 << 0) | (1 << 4); // A, C, E
            assertEquals("Displayed fingering must sound the actual Am notes", expectedMask, actualMask);
            return result;
        });
    }

    private static void assertHeaderLayout(TextView title, TextView summary) {
        assertTrue("Chord name is bold", title.getTypeface().isBold());
        assertTrue("Summary retains regular typeface", summary.getTypeface() == null || !summary.getTypeface().isBold());
        assertSame("Title and summary share the header row", title.getParent(), summary.getParent());
        android.widget.LinearLayout row = (android.widget.LinearLayout) title.getParent();
        android.widget.LinearLayout.LayoutParams params =
                (android.widget.LinearLayout.LayoutParams) summary.getLayoutParams();
        assertEquals(1f, params.weight, 0f);
        assertEquals(Gravity.CENTER, summary.getGravity());
        assertTrue("Summary follows chord name", summary.getLeft() >= title.getRight());
        assertEquals("Summary fills remaining header width", row.getWidth() - row.getPaddingRight(), summary.getRight());
    }

    private static void assertFrettedAlternatives(int[] tuning, String firstShape) throws Exception {
        BoundedMainActivity.assertDescription(R.string.custom_chord_listen);
        FrettedState first = assertFretted(1, tuning);
        assertEquals("Expected familiar first Am fingering", firstShape, first.shape);
        BoundedMainActivity.clickDescription(R.string.custom_chord_next);
        FrettedState second = assertFretted(2, tuning);
        assertEquals(first.count, second.count);
        assertNotEquals("Next must display a distinct fingering", first.shape, second.shape);
        BoundedMainActivity.clickDescription(R.string.custom_chord_previous);
        assertEquals("Previous restores initial fingering", first.shape, assertFretted(1, tuning).shape);
        BoundedMainActivity.clickDescription(R.string.custom_chord_previous);
        FrettedState last = assertFretted(first.count, tuning);
        assertNotEquals("Wrap-back must show a distinct last fingering", first.shape, last.shape);
        BoundedMainActivity.clickDescription(R.string.custom_chord_next);
        assertEquals("Wrap-forward restores initial fingering", first.shape, assertFretted(1, tuning).shape);
    }

    // Draw a known opaque pixel through each actual ImageView color filter.
    // This compares their rendered tint without relying on ColorFilter identity
    // or on filter getter methods unavailable on some Android versions.
    private static int renderedTint(android.widget.ImageView image) {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(1,1,
                android.graphics.Bitmap.Config.ARGB_8888);
        try {
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setColor(android.graphics.Color.WHITE);
            paint.setColorFilter(image.getColorFilter());
            new android.graphics.Canvas(bitmap).drawRect(0,0,1,1,paint);
            return bitmap.getPixel(0,0);
        } finally {
            bitmap.recycle();
        }
    }

    private static void assertInstrumentIcon(int name) throws Exception {
        BoundedMainActivity.onMain(() -> {
            View root = popupRoot();
            String description=root.getContext().getString(name);
            View icon=find(root, view -> view instanceof android.widget.ImageView &&
                    description.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription()));
            assertNotNull("Visible instrument icon: "+description,icon);
            android.widget.ImageView image=(android.widget.ImageView)icon;
            assertNotNull("Instrument drawable",image.getDrawable());
            assertNotNull("Instrument icon must be theme-tinted",image.getColorFilter());
            String listenDescription=root.getContext().getString(R.string.custom_chord_listen);
            View speaker=find(root, view -> view instanceof android.widget.ImageView &&
                    listenDescription.contentEquals(view.getContentDescription() == null ? "" : view.getContentDescription()));
            assertNotNull("Visible speaker icon",speaker);
            android.widget.ImageView speakerImage=(android.widget.ImageView)speaker;
            assertNotNull("Speaker icon must be theme-tinted",speakerImage.getColorFilter());
            assertEquals("Instrument icon must use exactly the same tint as the speaker",
                    renderedTint(speakerImage),renderedTint(image));
            return null;
        });
    }

    private static void assertPianoRoot() throws Exception {
        BoundedMainActivity.assertText("1 / 3", false);
        BoundedMainActivity.assertDescription("A 3, C 4, E 4");
        BoundedMainActivity.onMain(() -> {
            View root = popupRoot();
            View title=find(root, view -> text(view).equals("Am"));
            View summary=find(root, view -> text(view).equals("A C E"));
            assertNotNull(title);
            assertNotNull(summary);
            assertHeaderLayout((TextView) title, (TextView) summary);
            assertNotNull("A piano keyboard must be displayed", find(root, view -> view instanceof PianoKeyboard));
            assertNull("Piano must not display a fretboard", find(root,
                    view -> view.getClass().getSimpleName().equals("Fretboard")));
            return null;
        });
    }

    private static WebView pianoPlayer(View view) {
        if (view instanceof WebView && view.getTag() instanceof ChordPianoAudio) return (WebView)view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i=0;i<group.getChildCount();i++) {
                WebView player = pianoPlayer(group.getChildAt(i));
                if (player != null) return player;
            }
        }
        return null;
    }

    private static String evaluate(WebView player, String script) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> value = new AtomicReference<>();
        BoundedMainActivity.onMain(() -> {
            player.evaluateJavascript(script, result -> { value.set(result); done.countDown(); });
            return null;
        });
        assertTrue("WebView evaluation timed out", done.await(10, TimeUnit.SECONDS));
        return value.get();
    }

    private static int[] displayedPitches(FrettedState state, int[] tuning) {
        String[] frets=state.shape.trim().split("\\s+");
        int[] notes=new int[tuning.length];
        int count=0;
        for(int i=0;i<frets.length;i++) {
            if(!"x".equals(frets[i])) notes[count++]=tuning[i]+Integer.parseInt(frets[i]);
        }
        return java.util.Arrays.copyOf(notes,count);
    }

    private static void assertSampledFrettedPlayback(int[] notes) throws Exception {
        assertSampledFrettedPlayback(notes, false);
    }

    private static void assertSampledFrettedPlayback(int[] notes, boolean steel) throws Exception {
        ChordPianoAudio audio = BoundedMainActivity.onMain(() -> {
            View root = popupRoot();
            WebView player = pianoPlayer(root);
            assertNotNull("Sampled instrument must have a player", player);
            ChordPianoAudio preview = (ChordPianoAudio)player.getTag();
            player.getSettings().setBlockNetworkLoads(true);
            String listen = player.getContext().getString(R.string.custom_chord_listen);
            View button = find(root, view -> listen.contentEquals(
                    view.getContentDescription() == null ? "" : view.getContentDescription()));
            assertNotNull(button);
            button.performClick();
            assertArrayEquals(notes, preview.lastRequestedPitches());
            if (steel) assertTrue("Guitar speaker uses the shared native sampled player",
                    com.garethevans.church.opensongtablet.songprocessing.GuitarStrumPlayback.isPlaying(preview));
            return preview;
        });
        BoundedMainActivity.clickDescription(R.string.custom_chord_next);
        assertNull(BoundedMainActivity.onMain(audio::lastRequestedPitches));
        if (steel) assertFalse(com.garethevans.church.opensongtablet.songprocessing.GuitarStrumPlayback.isPlaying(audio));
    }

    private static void awaitPianoReady(ChordPianoAudio audio) throws Exception {
        long deadline = SystemClock.uptimeMillis()+15000;
        while (SystemClock.uptimeMillis()<deadline) {
            if (BoundedMainActivity.onMain(audio::isReady)) return;
            SystemClock.sleep(100);
        }
        fail("Local piano player did not initialize");
    }

    private static ChordPianoAudio assertPianoPlayback() throws Exception {
        WebView player = BoundedMainActivity.onMain(() -> pianoPlayer(popupRoot()));
        assertNotNull("Piano must use the score sample player", player);
        ChordPianoAudio audio = BoundedMainActivity.onMain(() -> (ChordPianoAudio)player.getTag());
        awaitPianoReady(audio);
        // Exercise actual MP3 decoding and Web Audio scheduling without requiring
        // network access or judging acoustic timbre on an emulator.
        BoundedMainActivity.onMain(() -> { player.getSettings().setBlockNetworkLoads(true); return null; });
        assertEquals("true", evaluate(player, "window.__testChordResult=null;"+
                "(function(){var original=window.playChord;window.playChord=function(notes){"+
                "return original(notes).then(function(result){window.__testChordResult=result;return result;});};})();true;"));
        BoundedMainActivity.clickDescription(R.string.custom_chord_listen);
        assertArrayEquals(new int[]{57,60,64}, BoundedMainActivity.onMain(audio::lastRequestedPitches));
        long deadline=SystemClock.uptimeMillis()+15000;
        String result="null";
        while (SystemClock.uptimeMillis()<deadline && "null".equals(result)) {
            result=evaluate(player,"window.__testChordResult");
            if ("null".equals(result)) SystemClock.sleep(100);
        }
        assertEquals("The bundled score piano samples must decode and schedule", "true",result);
        return audio;
    }

    @Test public void preferredInstrumentControlsVoicingsAndDefaultSelection() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        boolean hadPopup = raw.contains("customChordPopup");
        boolean savedPopup = raw.getBoolean("customChordPopup", true);
        boolean hadFormat = raw.contains("chordFormatUsePreferred");
        boolean savedFormat = raw.getBoolean("chordFormatUsePreferred", true);
        String savedDefault = raw.getString("chordInstrument", null);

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
                    // A song-specific selection must override this global default.
                    activity.getPreferences().setMyPreferenceString("chordInstrument", "u");
                    TextView chord = new TextView(activity);
                    chord.setText("Am");
                    chord.setTextSize(30);
                    // Make the chord text deliberately differ from the speaker's
                    // palette text color, so using chordColor by mistake fails.
                    chord.setTextColor(activity.getPalette().textColor ^ 0x00ffffff);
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
                assertInstrumentIcon(R.string.piano);
                assertPianoRoot();
                ChordPianoAudio audio=assertPianoPlayback();
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                assertNull(BoundedMainActivity.onMain(audio::lastRequestedPitches));
                BoundedMainActivity.assertText("2 / 3", false);
                BoundedMainActivity.assertDescription("C 3, E 3, A 3");
                BoundedMainActivity.clickDescription(R.string.custom_chord_listen);
                assertArrayEquals(new int[]{48,52,57},BoundedMainActivity.onMain(audio::lastRequestedPitches));
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertText("3 / 3", false);
                BoundedMainActivity.assertDescription("E 3, A 3, C 4");
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                BoundedMainActivity.assertText("1 / 3", false);
                BoundedMainActivity.clickDescription(R.string.custom_chord_previous);
                BoundedMainActivity.assertText("3 / 3", false);
                BoundedMainActivity.assertDescription(R.string.custom_chord_listen);
                BoundedMainActivity.dismissPopup();
                assertNull(BoundedMainActivity.onMain(audio::lastRequestedPitches));
                assertFalse(BoundedMainActivity.onMain(audio::isReady));

                int[] guitar = {40, 45, 50, 55, 59, 64};
                int[] ukulele = {67, 60, 64, 69};
                openPopup(scenario, chordRef.get(), "g");
                assertInstrumentIcon(R.string.guitar);
                assertFrettedAlternatives(guitar, "x 0 2 2 1 0");
                assertSampledFrettedPlayback(new int[]{45,52,57,60,64}, true);
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "u");
                assertInstrumentIcon(R.string.ukulele);
                assertFrettedAlternatives(ukulele, "2 0 0 0");
                assertSampledFrettedPlayback(new int[]{69,60,64,69});
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "m");
                assertInstrumentIcon(R.string.mandolin);
                assertSampledFrettedPlayback(displayedPitches(assertFretted(1, new int[]{55,62,69,76}), new int[]{55,62,69,76}));
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "c");
                assertInstrumentIcon(R.string.cavaquinho);
                assertSampledFrettedPlayback(displayedPitches(assertFretted(1, new int[]{50,55,59,62}), new int[]{50,55,59,62}));
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "b");
                assertInstrumentIcon(R.string.banjo4);
                BoundedMainActivity.dismissPopup();

                openPopup(scenario, chordRef.get(), "B");
                assertInstrumentIcon(R.string.banjo5);
                BoundedMainActivity.dismissPopup();

                // "Use default" is stored as an empty song preference in the app.
                openPopup(scenario, chordRef.get(), "");
                assertInstrumentIcon(R.string.ukulele);
                assertFrettedAlternatives(ukulele, "2 0 0 0");
                BoundedMainActivity.dismissPopup();

                // The specified fallback is piano when the instrument cannot be determined.
                openPopup(scenario, chordRef.get(), "unsupported");
                assertInstrumentIcon(R.string.piano);
                assertPianoRoot();
                BoundedMainActivity.dismissPopup();

                scenario.onActivity(activity -> activity.getPreferences()
                        .setMyPreferenceString("chordInstrument", "unsupported"));
                openPopup(scenario, chordRef.get(), "");
                assertInstrumentIcon(R.string.piano);
                assertPianoRoot();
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
                if (savedDefault == null) editor.remove("chordInstrument");
                else editor.putString("chordInstrument", savedDefault);
                editor.commit();
            }
        }
    }
}
