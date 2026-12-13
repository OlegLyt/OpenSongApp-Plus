package com.garethevans.church.opensongtablet.songprocessing;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.TextView;
import android.widget.LinearLayout;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.chords.ChordTapPopup;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GuitarStrumPlaybackInstrumentedTest {
    private static final String LOG_TAG = "GuitarStrumPlaybackTest";
    private static final long COLD_START_TIMEOUT_MS = 30_000L;
    private static final long NORMAL_WAIT_MS = 8_000L;
    private static final String DEFAULT = "D - D U - U D U";
    private static final String LOCAL = "BD - D U - U D U";
    private static final String CHORUS = "D U X U D U X U";
    private static final String[] KEYS = {"plusStrumMode", "plusStrumSizeSp", "displayChords",
            "displayLyrics", "filterSections", "filterShow", "filterText", "chordDisplay",
            "customChordPopup", "chordFormatUsePreferred"};

    private static Song song(String lyrics, String order) {
        Song song = new Song();
        song.setTitle("Rhythm context fixture");
        song.setLyrics(lyrics);
        song.setKey("Am");
        song.setTimesig("4/4");
        song.setTempo("125");
        song.setPreferredInstrument("g");
        song.setDetectedChordFormat(1);
        song.setPresentationorder(order);
        return song;
    }

    private static SharedPreferences prefs() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        return c.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
    }

    private static void restore(SharedPreferences raw, Map<String, ?> snapshot) {
        SharedPreferences.Editor editor = raw.edit();
        for (String key : KEYS) {
            Object value = snapshot.get(key);
            if (value instanceof String) editor.putString(key, (String) value);
            else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else if (value instanceof Integer) editor.putInt(key, (Integer) value);
            else editor.remove(key);
        }
        assertTrue(editor.commit());
    }

    private static void enable(SharedPreferences raw, String mode) {
        assertTrue(raw.edit().putString("plusStrumMode", mode)
                .putInt("plusStrumSizeSp", 14)
                .putBoolean("displayChords", true).putBoolean("displayLyrics", true)
                .putBoolean("filterSections", false).putString("chordDisplay", "standard")
                .putBoolean("customChordPopup", true)
                .putBoolean("chordFormatUsePreferred", false).commit());
    }

    private static void collectChords(View root, List<TextView> result) {
        if (root instanceof TextView && Boolean.TRUE.equals(root.getTag(R.id.custom_chord_popup_target))) {
            TextView text = (TextView) root;
            // Ignore cells that contain only the spaces used to align chord and lyric rows.
            if (text.getText().toString().trim().matches("[A-G][a-z]?")) result.add(text);
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) collectChords(group.getChildAt(i), result);
        }
    }

    private static List<TextView> chords(List<View> roots) {
        List<TextView> result = new ArrayList<>();
        for (View root : roots) collectChords(root, result);
        return result;
    }

    private static void collectCues(View root, List<FixedStrumLayout> result) {
        if (root instanceof FixedStrumLayout) result.add((FixedStrumLayout) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) collectCues(group.getChildAt(i), result);
        }
    }

    private static List<FixedStrumLayout> cues(List<View> roots) {
        List<FixedStrumLayout> result = new ArrayList<>();
        for (View root : roots) collectCues(root, result);
        return result;
    }

    private static void assertChordContexts(List<View> roots, String[] names, String[] patterns) {
        List<TextView> found = chords(roots);
        assertEquals("One chord context per actually rendered chord in the ordered song", names.length, found.size());
        for (int i = 0; i < names.length; i++) {
            TextView chord = found.get(i);
            assertEquals("Correct chord in rendering order", names[i], chord.getText().toString().trim());
            GuitarStrumContext context = GuitarStrumContext.from(chord);
            if (patterns[i] == null) {
                assertNull("OFF must not retain the previous chord's context", context);
            } else {
                assertNotNull("Displayed chord has a context even if cues are hidden", context);
                assertEquals("The effective marker must follow this chord, not the global setting",
                        patterns[i], context.pattern);
                assertEquals("4/4", context.timeSig);
                assertEquals(125, context.bpm);
            }
        }
    }

    private static void await(String description, Callable<Boolean> condition) throws Exception {
        long deadline = SystemClock.uptimeMillis() + NORMAL_WAIT_MS;
        do {
            if (BoundedMainActivity.onMain(condition)) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Timed out waiting for " + description);
    }

    /**
     * The first actual PCM preparation/AudioTrack setup is a cold start on CI.
     * Keep cancellation and progression checks strict: an enqueued session
     * or a static initial highlight is not sufficient.
     */
    private static void awaitColdPlaybackHighlight(String description, Object owner, View root)
            throws Exception {
        long started = SystemClock.uptimeMillis();
        long deadline = started + COLD_START_TIMEOUT_MS;
        boolean reportedSlow = false;
        while (SystemClock.uptimeMillis() < deadline) {
            int slot = BoundedMainActivity.onMain(() -> {
                assertTrue(description + ": session stopped before the first active slot",
                        GuitarStrumPlayback.isPlaying(owner));
                return GuitarStrumView.activeSlot(root.findViewWithTag(GuitarStrumView.TAG));
            });
            long elapsed = SystemClock.uptimeMillis() - started;
            if (!reportedSlow && elapsed >= NORMAL_WAIT_MS) {
                Log.w(LOG_TAG, description + ": exceeded the original 8-second startup threshold ("
                        + elapsed + " ms)");
                reportedSlow = true;
            }
            if (elapsed >= COLD_START_TIMEOUT_MS) break;
            if (slot >= 0) {
                Log.i(LOG_TAG, description + ": first active slot " + slot + " after "
                        + elapsed + " ms");
                await(description + ": active slot advances", () -> {
                    assertTrue(description + ": session stopped before the next active slot",
                            GuitarStrumPlayback.isPlaying(owner));
                    int next = GuitarStrumView.activeSlot(root.findViewWithTag(GuitarStrumView.TAG));
                    return next >= 0 && next != slot;
                });
                return;
            }
            SystemClock.sleep(Math.min(50L, Math.max(0L, deadline - SystemClock.uptimeMillis())));
        }
        fail("Timed out waiting for " + description + " after "
                + (SystemClock.uptimeMillis() - started) + " ms (cold-start limit 30 s)");
    }

    private static boolean visible(View view) {
        return view != null && view.isAttachedToWindow() && view.isShown()
                && view.getWindowVisibility() == View.VISIBLE && view.getGlobalVisibleRect(new Rect());
    }

    private static MotionEvent tap(View view, float relativeX, float relativeY) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        long time = SystemClock.uptimeMillis();
        return MotionEvent.obtain(time, time, MotionEvent.ACTION_UP,
                xy[0] + relativeX, xy[1] + relativeY, 0);
    }

    @Test public void actualChordContextsAndSongBlockPlaybackFollowOrderFilteringAndHiddenMode() throws Exception {
        SharedPreferences raw = prefs();
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        AtomicReference<Dialog> dialog = new AtomicReference<>();
        AtomicReference<FixedStrumLayout> owner = new AtomicReference<>();
        AtomicReference<FixedStrumLayout> otherOwner = new AtomicReference<>();
        AtomicReference<LinearLayout> cueContainer = new AtomicReference<>();
        AtomicReference<Song> previousSong = new AtomicReference<>();
        AtomicReference<String> previousMode = new AtomicReference<>();
        AtomicReference<Boolean> previousOrder = new AtomicReference<>();
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            try {
                scenario.onActivity(activity -> {
                    previousMode.set(activity.getMode());
                    previousSong.set(activity.getSong());
                    previousOrder.set(activity.getPresenterSettings().getUsePresentationOrder());
                    activity.setMode(activity.modePerformanceString());
                    enable(raw, "off");
                    ProcessSong processor = activity.getProcessSong();
                    processor.updateProcessingPreferences();
                    activity.getPresenterSettings().setUsePresentationOrder(true);
                    String lyrics = ";STRUM: " + DEFAULT + "\n[V1]\n.Am\n Verse\n"
                            + ";STRUM: " + LOCAL + "\n.C\n Fragment\n"
                            + "[C]\n;STRUM: " + CHORUS + "\n.G\n Chorus\n"
                            + "[V2]\n.Dm\n Second verse\n;STRUM: OFF\n.E\n No rhythm";
                    Song fixture = song(lyrics, "C V1 V2 C");
                    activity.setSong(fixture);
                    List<View> hidden = processor.setSongInLayout(fixture, false, false);
                    String[] names = {"G", "Am", "C", "Dm", "E", "G"};
                    String[] patterns = {CHORUS, DEFAULT, LOCAL, DEFAULT, null, CHORUS};
                    assertChordContexts(hidden, names, patterns);
                    assertTrue("Song cues are truly absent in hidden mode", cues(hidden).isEmpty());

                    enable(raw, "compact");
                    processor.updateProcessingPreferences();
                    List<View> rendered = processor.setSongInLayout(fixture, false, false);
                    assertChordContexts(rendered, names, patterns);
                    List<FixedStrumLayout> blocks = cues(rendered);
                    assertEquals("Separate cue for each effective change, including repeated chorus", 5, blocks.size());
                    assertEquals("G", blocks.get(0).getPreviewChord());
                    assertEquals(CHORUS, blocks.get(0).getStrumContext().pattern);
                    assertEquals("Am", blocks.get(1).getPreviewChord());
                    assertEquals(DEFAULT, blocks.get(1).getStrumContext().pattern);
                    assertEquals("C", blocks.get(2).getPreviewChord());
                    assertEquals(LOCAL, blocks.get(2).getStrumContext().pattern);

                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    assertTrue(raw.edit().putBoolean("filterSections", true)
                            .putBoolean("filterShow", false).putString("filterText", "hidden").commit());
                    processor.updateProcessingPreferences();
                    Song filtered = song(";STRUM: " + DEFAULT + "\n[*hidden: Test]\n"
                            + ";STRUM: " + CHORUS + "\n.G\n Hidden\n[V1]\n.Am\n Visible", "");
                    List<View> filteredViews = processor.setSongInLayout(filtered, false, false);
                    assertChordContexts(filteredViews, new String[]{"Am"}, new String[]{DEFAULT});
                    assertEquals(1, cues(filteredViews).size());

                    // Reuse an actual production cue in a dialog. The dialog
                    // avoids first-run storage/setup UI seen by main activity.
                    FixedStrumLayout cue = blocks.get(0);
                    FixedStrumLayout next = blocks.get(1);
                    LinearLayout holder = new LinearLayout(activity);
                    holder.setOrientation(LinearLayout.VERTICAL);
                    for (FixedStrumLayout block : new FixedStrumLayout[]{cue, next}) {
                        FixedStrumLayout.showUnscaled(block);
                        ((ViewGroup) block.getParent()).removeView(block);
                        holder.addView(block);
                    }
                    Dialog d = new Dialog(activity);
                    d.setContentView(holder, new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    d.show();
                    dialog.set(d);
                    owner.set(cue);
                    otherOwner.set(next);
                    cueContainer.set(holder);
                });
                FixedStrumLayout cue = owner.get();
                FixedStrumLayout next = otherOwner.get();
                LinearLayout holder = cueContainer.get();
                assertNotNull(cue);
                assertNotNull(next);
                await("visible song rhythm blocks", () -> visible(cue) && visible(next));
                BoundedMainActivity.onMain(() -> {
                    MotionEvent event = tap(cue, cue.getWidth() / 2f, cue.getHeight() / 2f);
                    try {
                        assertTrue("Tapping the actual rhythm block handles the gesture",
                                FixedStrumLayout.tryPlay(holder, event));
                    } finally { event.recycle(); }
                    return null;
                });
                await("song rhythm playback starts", () -> GuitarStrumPlayback.isPlaying(cue));
                awaitColdPlaybackHighlight("currently playing slot is highlighted", cue, cue);
                BoundedMainActivity.onMain(() -> {
                    MotionEvent event = tap(next, next.getWidth() / 2f, next.getHeight() / 2f);
                    try { assertTrue(FixedStrumLayout.tryPlay(holder, event)); }
                    finally { event.recycle(); }
                    return null;
                });
                await("different block takes over the single rhythm player", () ->
                        !GuitarStrumPlayback.isPlaying(cue) && GuitarStrumPlayback.isPlaying(next));
                await("replaced cue clears highlighted slot", () -> GuitarStrumView.activeSlot(
                        cue.findViewWithTag(GuitarStrumView.TAG)) == -1);
                BoundedMainActivity.onMain(() -> {
                    MotionEvent event = tap(next, next.getWidth() / 2f, next.getHeight() / 2f);
                    try { assertTrue(FixedStrumLayout.tryPlay(holder, event)); }
                    finally { event.recycle(); }
                    return null;
                });
                await("second tap on same block stops rhythm", () -> !GuitarStrumPlayback.isPlaying(next));
                await("stopped cue clears highlighted slot", () -> GuitarStrumView.activeSlot(
                        next.findViewWithTag(GuitarStrumView.TAG)) == -1);
                BoundedMainActivity.onMain(() -> {
                    MotionEvent event = tap(cue, cue.getWidth() / 2f, cue.getHeight() / 2f);
                    try { assertTrue(FixedStrumLayout.tryPlay(holder, event)); }
                    finally { event.recycle(); }
                    return null;
                });
                await("rhythm restarts", () -> GuitarStrumPlayback.isPlaying(cue));
                scenario.onActivity(activity -> activity.setSong(song("[V1]\n.Am\n Another song", "")));
                await("song replacement cancels playback", () -> !GuitarStrumPlayback.isPlaying(cue));
            } finally {
                scenario.onActivity(activity -> {
                    GuitarStrumPlayback.stop();
                    if (dialog.get() != null) dialog.get().dismiss();
                    if (previousSong.get() != null) activity.setSong(previousSong.get());
                    if (previousMode.get() != null) activity.setMode(previousMode.get());
                    if (previousOrder.get() != null)
                        activity.getPresenterSettings().setUsePresentationOrder(previousOrder.get());
                });
                restore(raw, snapshot);
            }
        }
    }

    private static View popupWithRow() {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            View row = root.findViewWithTag(ChordTapPopup.STRUM_ROW_TAG);
            if (visible(row)) return root;
        }
        return null;
    }

    private static View findButton(View root, int description) {
        if (root instanceof android.widget.ImageButton && visible(root)
                && root.getContext().getString(description).contentEquals(
                root.getContentDescription() == null ? "" : root.getContentDescription())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findButton(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static int iconTint(android.widget.ImageView image) {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(1, 1,
                android.graphics.Bitmap.Config.ARGB_8888);
        try {
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setColor(android.graphics.Color.WHITE);
            paint.setColorFilter(image.getColorFilter());
            new android.graphics.Canvas(bitmap).drawRect(0, 0, 1, 1, paint);
            return bitmap.getPixel(0, 0);
        } finally {
            bitmap.recycle();
        }
    }

    private static android.graphics.Bitmap normalButtonBackground(View button) {
        android.graphics.drawable.Drawable.ConstantState state = button.getBackground().getConstantState();
        assertNotNull("Button must have a drawable background", state);
        android.graphics.drawable.Drawable copy = state.newDrawable().mutate();
        copy.setState(new int[]{android.R.attr.state_enabled});
        copy.setBounds(0, 0, button.getWidth(), button.getHeight());
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(button.getWidth(),
                button.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
        copy.draw(new android.graphics.Canvas(bitmap));
        return bitmap;
    }

    private static void assertPlaybackButtons(View row) {
        View listenView = findButton(popupWithRow(), R.string.custom_chord_listen);
        View playView = row.findViewWithTag(ChordTapPopup.STRUM_PLAY_TAG);
        assertTrue(listenView instanceof android.widget.ImageButton);
        assertTrue(playView instanceof android.widget.ImageButton);
        android.widget.ImageButton listen = (android.widget.ImageButton) listenView;
        android.widget.ImageButton play = (android.widget.ImageButton) playView;
        int touchTarget = Math.round(48 * row.getResources().getDisplayMetrics().density);
        for (android.widget.ImageButton button : new android.widget.ImageButton[]{listen, play}) {
            assertTrue("Playback control must be visible and clickable", visible(button) && button.isClickable());
            assertTrue("Playback control must be enabled", button.isEnabled());
            assertEquals("Minimum 48dp touch target", touchTarget, button.getWidth());
            assertEquals(touchTarget, button.getHeight());
            assertNotNull("Playback icon", button.getDrawable());
            assertNotNull("Playback icon palette tint", button.getColorFilter());
            assertTrue("Button has an inset outlined background",
                    button.getBackground() instanceof android.graphics.drawable.InsetDrawable);
        }
        assertEquals("Playback icons share palette tint", iconTint(listen), iconTint(play));
        android.graphics.Bitmap listenBg = normalButtonBackground(listen);
        android.graphics.Bitmap playBg = normalButtonBackground(play);
        try {
            assertTrue("Playback buttons have identical actual backgrounds", listenBg.sameAs(playBg));
            int center = listenBg.getPixel(touchTarget / 2, touchTarget / 2);
            assertEquals("Visible opaque button fill", 255, android.graphics.Color.alpha(center));
            assertEquals("Inset round button leaves transparent corners", 0,
                    android.graphics.Color.alpha(listenBg.getPixel(0, 0)));
            assertTrue("Icon readable against button fill",
                    androidx.core.graphics.ColorUtils.calculateContrast(iconTint(listen) | 0xff000000,
                            center) >= 3.0);
        } finally {
            listenBg.recycle();
            playBg.recycle();
        }
        assertEquals(row.getContext().getString(R.string.custom_chord_strum_play), play.getContentDescription());
    }

    private static String collectSymbols(View root) {
        StringBuilder text = new StringBuilder();
        appendSymbols(root, text);
        return text.toString();
    }

    private static void appendSymbols(View root, StringBuilder text) {
        if (root instanceof TextView && GuitarStrumView.SYMBOL_TAG.equals(root.getTag())) {
            if (text.length() > 0) text.append(' ');
            text.append(((TextView) root).getText());
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) appendSymbols(group.getChildAt(i), text);
        }
    }

    private static List<TextView> taggedText(View root, String tag) {
        List<TextView> found = new ArrayList<>();
        collectTaggedText(root, tag, found);
        return found;
    }

    private static void collectTaggedText(View root, String tag, List<TextView> result) {
        if (root instanceof TextView && tag.equals(root.getTag())) result.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectTaggedText(group.getChildAt(i), tag, result);
            }
        }
    }

    /** Compare laid-out stroke cells, not only the width of their wrapper. */
    private static List<Integer> fittedPopupGeometry(View root, String pattern, String mode) {
        View board = root.findViewWithTag(ChordTapPopup.FRETBOARD_TAG);
        View rhythm = root.findViewWithTag(GuitarStrumView.TAG);
        assertNotNull("Production fretboard", board);
        assertNotNull("Production popup rhythm grid", rhythm);
        int[] boardXY = new int[2];
        board.getLocationOnScreen(boardXY);
        // The horizontal fretboard strings are drawn from .22w to .95w.
        int gridLeft = boardXY[0] + Math.round(board.getWidth() * .22f);
        int gridRight = boardXY[0] + Math.round(board.getWidth() * .95f);
        assertTrue(gridRight > gridLeft);
        assertEquals(String.join(" ", GuitarStrum.symbols(pattern)), collectSymbols(rhythm));
        List<TextView> symbols = taggedText(rhythm, GuitarStrumView.SYMBOL_TAG);
        List<TextView> labels = taggedText(rhythm, GuitarStrumView.LABEL_TAG);
        assertEquals(symbols.size(), labels.size());
        assertEquals(GuitarStrum.tokens(pattern).length, symbols.size());
        for (TextView label : labels) {
            assertEquals("Only full mode shows the count row",
                    "full".equals(mode) ? View.VISIBLE : View.GONE, label.getVisibility());
        }

        List<Integer> signature = new ArrayList<>();
        signature.add(board.getWidth());
        int previousY = Integer.MIN_VALUE, previousRight = gridLeft;
        int firstY = 0, rows = 0, rowSlots = 0, minWidth = Integer.MAX_VALUE, maxWidth = 0;
        for (TextView symbol : symbols) {
            int[] xy = new int[2];
            symbol.getLocationOnScreen(xy);
            assertTrue("Each stroke has nonempty dimensions", symbol.getWidth() > 0 && symbol.getHeight() > 0);
            assertTrue("Each stroke uses a positive glyph size", symbol.getTextSize() > 0);
            if (xy[1] != previousY) {
                if (rows > 0) {
                    assertEquals("Each row reaches the last fret", gridRight, previousRight, 1);
                    assertTrue("Stroke cells are evenly distributed", maxWidth - minWidth <= 1);
                } else {
                    firstY = xy[1];
                }
                assertEquals("Each row begins at the first fret", gridLeft, xy[0], 1);
                assertTrue("New rows move down the grid", xy[1] > previousY);
                previousY = xy[1];
                previousRight = xy[0];
                rowSlots = 0;
                minWidth = Integer.MAX_VALUE;
                maxWidth = 0;
                rows++;
            }
            assertEquals("Adjacent cells must not overlap or leave a gap", previousRight, xy[0]);
            previousRight = xy[0] + symbol.getWidth();
            minWidth = Math.min(minWidth, symbol.getWidth());
            maxWidth = Math.max(maxWidth, symbol.getWidth());
            assertTrue("No row has more than eight slots", ++rowSlots <= 8);
            signature.add(xy[0] - gridLeft);
            signature.add(xy[1] - firstY);
            signature.add(symbol.getWidth());
            signature.add(symbol.getHeight());
            signature.add(Float.floatToIntBits(symbol.getTextSize()));
        }
        assertEquals("Last row reaches the last fret", gridRight, previousRight, 1);
        assertTrue("Last row cells are evenly distributed", maxWidth - minWidth <= 1);
        assertEquals("Eight slots fit per row on the test popup", (symbols.size() + 7) / 8, rows);
        return signature;
    }

    @Test public void popupRhythmFitsFretboardAndIgnoresSongStrokeSize() throws Exception {
        SharedPreferences raw = prefs();
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        AtomicReference<Dialog> dialog = new AtomicReference<>();
        AtomicReference<TextView> chordRef = new AtomicReference<>();
        AtomicReference<Song> old = new AtomicReference<>();
        AtomicReference<String> oldMode = new AtomicReference<>();
        AtomicReference<Boolean> oldOrder = new AtomicReference<>();
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            try {
                scenario.onActivity(activity -> {
                    old.set(activity.getSong());
                    oldMode.set(activity.getMode());
                    oldOrder.set(activity.getPresenterSettings().getUsePresentationOrder());
                    activity.setMode(activity.modePerformanceString());
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                });
                String[][] cases = {{CHORUS, "compact"}, {CHORUS, "full"},
                        {"D - U X BD BU TD TU D! - U! X BD! BU! TD! TU!", "full"}};
                for (String[] test : cases) {
                    String pattern = test[0], mode = test[1];
                    List<Integer> smallPopup = null;
                    for (int size : new int[]{14, 36}) {
                        scenario.onActivity(activity -> {
                            enable(raw, mode);
                            assertTrue(raw.edit().putInt("plusStrumSizeSp", size).commit());
                            Song fixture = song(";STRUM: " + pattern + "\n[V1]\n.Am\n Verse", "");
                            activity.setSong(fixture);
                            ProcessSong processor = activity.getProcessSong();
                            processor.updateProcessingPreferences();
                            List<View> sections = processor.setSongInLayout(fixture, false, false);
                            assertChordContexts(sections, new String[]{"Am"}, new String[]{pattern});
                            List<FixedStrumLayout> blocks = cues(sections);
                            assertEquals(1, blocks.size());
                            List<TextView> songSymbols = taggedText(blocks.get(0), GuitarStrumView.SYMBOL_TAG);
                            assertEquals(GuitarStrum.tokens(pattern).length, songSymbols.size());
                            float songSizePx = android.util.TypedValue.applyDimension(
                                    android.util.TypedValue.COMPLEX_UNIT_SP, size,
                                    activity.getResources().getDisplayMetrics());
                            for (TextView stroke : songSymbols) {
                                assertEquals("Song rhythm must still obey its chosen size",
                                        songSizePx, stroke.getTextSize(), 0.1f);
                            }
                            TextView chord = chords(sections).get(0);
                            ((ViewGroup) chord.getParent()).removeView(chord);
                            chord.setTextSize(30);
                            Dialog d = new Dialog(activity);
                            d.setContentView(chord, new ViewGroup.LayoutParams(240, 140));
                            d.show();
                            dialog.set(d);
                            chordRef.set(chord);
                        });
                        TextView chord = chordRef.get();
                        BoundedMainActivity.awaitLayout(chord);
                        scenario.onActivity(activity -> {
                            MotionEvent event = tap(chord,
                                    chord.getTotalPaddingLeft() + chord.getPaint().measureText("Am") / 2,
                                    chord.getTotalPaddingTop() + chord.getLayout().getLineBottom(0) / 2f);
                            try { assertTrue(ChordTapPopup.tryOpen(chord, event, activity)); }
                            finally { event.recycle(); }
                        });
                        await("laid-out fitted guitar rhythm", () -> {
                            View root = popupWithRow();
                            if (root == null) return false;
                            View board = root.findViewWithTag(ChordTapPopup.FRETBOARD_TAG);
                            if (board == null || board.getWidth() == 0) return false;
                            List<TextView> symbols = taggedText(root, GuitarStrumView.SYMBOL_TAG);
                            return symbols.size() == GuitarStrum.tokens(pattern).length
                                    && symbols.get(symbols.size() - 1).getWidth() > 0;
                        });
                        List<Integer> geometry = BoundedMainActivity.onMain(() ->
                                fittedPopupGeometry(popupWithRow(), pattern, mode));
                        if (size == 14) {
                            smallPopup = geometry;
                        } else {
                            assertEquals("Changing song size cannot change popup stroke geometry: " + mode,
                                    smallPopup, geometry);
                        }
                        BoundedMainActivity.dismissPopup();
                        scenario.onActivity(activity -> {
                            dialog.get().dismiss();
                            dialog.set(null);
                        });
                    }
                }
            } finally {
                scenario.onActivity(activity -> {
                    if (dialog.get() != null) dialog.get().dismiss();
                    if (old.get() != null) activity.setSong(old.get());
                    if (oldMode.get() != null) activity.setMode(oldMode.get());
                    if (oldOrder.get() != null)
                        activity.getPresenterSettings().setUsePresentationOrder(oldOrder.get());
                });
                restore(raw, snapshot);
            }
        }
    }

    @Test public void chordPopupAddsContextualRhythmAndCancelsOnControlsAndDismissal() throws Exception {
        SharedPreferences raw = prefs();
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        AtomicReference<Dialog> dialog = new AtomicReference<>();
        AtomicReference<TextView> chordRef = new AtomicReference<>();
        AtomicReference<Song> old = new AtomicReference<>();
        AtomicReference<String> oldMode = new AtomicReference<>();
        AtomicReference<Boolean> oldOrder = new AtomicReference<>();
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            try {
                scenario.onActivity(activity -> {
                    old.set(activity.getSong());
                    oldMode.set(activity.getMode());
                    oldOrder.set(activity.getPresenterSettings().getUsePresentationOrder());
                    activity.setMode(activity.modePerformanceString());
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    enable(raw, "off"); // Popup rhythm works despite hidden song cues.
                    Song fixture = song(";STRUM: " + DEFAULT + "\n[V1]\n.Am\n Verse\n"
                            + "[C]\n;STRUM: " + CHORUS + "\n.Am\n Chorus", "");
                    activity.setSong(fixture);
                    ProcessSong processor = activity.getProcessSong();
                    processor.updateProcessingPreferences();
                    List<View> sections = processor.setSongInLayout(fixture, false, false);
                    assertChordContexts(sections, new String[]{"Am", "Am"}, new String[]{DEFAULT, CHORUS});
                    TextView chord = chords(sections).get(1); // Same chord, different effective rhythm.
                    ((ViewGroup) chord.getParent()).removeView(chord);
                    chord.setTextSize(30);
                    Dialog d = new Dialog(activity);
                    d.setContentView(chord, new ViewGroup.LayoutParams(240, 140));
                    d.show();
                    dialog.set(d);
                    chordRef.set(chord);
                });
                TextView chord = chordRef.get();
                BoundedMainActivity.awaitLayout(chord);
                scenario.onActivity(activity -> {
                    MotionEvent event = tap(chord, chord.getTotalPaddingLeft() + chord.getPaint().measureText("Am") / 2,
                            chord.getTotalPaddingTop() + chord.getLayout().getLineBottom(0) / 2f);
                    try { assertTrue(ChordTapPopup.tryOpen(chord, event, activity)); }
                    finally { event.recycle(); }
                });
                await("contextual play button in guitar chord popup", () -> popupWithRow() != null);
                View row = BoundedMainActivity.onMain(() -> popupWithRow().findViewWithTag(ChordTapPopup.STRUM_ROW_TAG));
                assertEquals(String.join(" ", GuitarStrum.symbols(CHORUS)),
                        BoundedMainActivity.onMain(() -> collectSymbols(row)));
                BoundedMainActivity.assertDescription(R.string.custom_chord_listen);
                // Validate the actual bank included in the APK, not a synthetic stand-in.
                SteelGuitarSamples samples = new SteelGuitarSamples(InstrumentationRegistry
                        .getInstrumentation().getTargetContext());
                for (int pitch = 40; pitch <= 100; pitch++) {
                    float[] pcm = samples.sample(pitch);
                    assertNotNull("Bundled sample " + pitch, pcm);
                    assertTrue("Sample has audible frames " + pitch, pcm.length > 0);
                    float peak = 0f;
                    for (float frame : pcm) peak = Math.max(peak, Math.abs(frame));
                    assertTrue("Sample is not silent " + pitch, peak > 0f);
                }
                BoundedMainActivity.onMain(() -> {
                    assertPlaybackButtons(row);
                    return null;
                });

                BoundedMainActivity.onMain(() -> {
                    View play = row.findViewWithTag(ChordTapPopup.STRUM_PLAY_TAG);
                    assertTrue("Separate rhythm play control handles click", play.performClick());
                    return null;
                });
                await("popup rhythm starts", () -> GuitarStrumPlayback.isPlaying(row));
                awaitColdPlaybackHighlight("popup highlights active slot", row, row);
                BoundedMainActivity.assertDescription(R.string.custom_chord_strum_stop);
                BoundedMainActivity.clickDescription(R.string.custom_chord_next);
                await("changing fingering stops the previous rhythm", () -> !GuitarStrumPlayback.isPlaying(row));
                BoundedMainActivity.assertDescription(R.string.custom_chord_strum_play);

                // Variant changes must preserve the contextual rhythm and the
                // ordinary speaker button, rather than remove the new player.
                View newRow = BoundedMainActivity.onMain(() -> popupWithRow().findViewWithTag(ChordTapPopup.STRUM_ROW_TAG));
                assertEquals(String.join(" ", GuitarStrum.symbols(CHORUS)),
                        BoundedMainActivity.onMain(() -> collectSymbols(newRow)));
                BoundedMainActivity.onMain(() -> {
                    View play = newRow.findViewWithTag(ChordTapPopup.STRUM_PLAY_TAG);
                    assertTrue(play.performClick());
                    return null;
                });
                await("rhythm restarts after variant change", () -> GuitarStrumPlayback.isPlaying(newRow));
                BoundedMainActivity.clickDescription(R.string.custom_chord_listen);
                await("ordinary chord speaker stops rhythm", () -> !GuitarStrumPlayback.isPlaying(newRow));
                BoundedMainActivity.assertDescription(R.string.custom_chord_strum_play);
                BoundedMainActivity.onMain(() -> {
                    View play = newRow.findViewWithTag(ChordTapPopup.STRUM_PLAY_TAG);
                    assertTrue(play.performClick());
                    return null;
                });
                await("rhythm restarts after ordinary speaker", () -> GuitarStrumPlayback.isPlaying(newRow));
                BoundedMainActivity.dismissPopup();
                await("dismissing popup stops all rhythm audio", () -> !GuitarStrumPlayback.isPlaying(newRow));
            } finally {
                scenario.onActivity(activity -> {
                    GuitarStrumPlayback.stop();
                    if (dialog.get() != null) dialog.get().dismiss();
                    if (old.get() != null) activity.setSong(old.get());
                    if (oldMode.get() != null) activity.setMode(oldMode.get());
                    if (oldOrder.get() != null) activity.getPresenterSettings().setUsePresentationOrder(oldOrder.get());
                });
                restore(raw, snapshot);
            }
        }
    }
}
