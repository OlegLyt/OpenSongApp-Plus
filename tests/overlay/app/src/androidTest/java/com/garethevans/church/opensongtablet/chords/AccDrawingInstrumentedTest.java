package com.garethevans.church.opensongtablet.chords;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import androidx.core.graphics.ColorUtils;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.music.AccArranger;
import com.garethevans.church.opensongtablet.music.AccPattern;
import com.garethevans.church.opensongtablet.music.AccPlan;
import com.garethevans.church.opensongtablet.screensetup.CustomDarkThemes;
import com.garethevans.church.opensongtablet.screensetup.Palette;
import com.garethevans.church.opensongtablet.songprocessing.AccViews;
import com.garethevans.church.opensongtablet.songprocessing.GuitarStrumView;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccDrawingInstrumentedTest {
    private static final int AMBER = 0xffe8ba62;
    private static final String EIGHT = ";ACC1: all 4/4 @8 P/1 L M L H L M L";

    private static void layout(View v, int width, int height) {
        v.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, height == 0
                        ? View.MeasureSpec.UNSPECIFIED : View.MeasureSpec.EXACTLY));
        v.layout(0, 0, width, v.getMeasuredHeight());
    }

    private static boolean amberString(Bitmap image, int string, int count) {
        // Inspect the actual stroke near the far end of the string, clear of the fret markers.
        int y = Math.round(image.getHeight() * (.22f + (string - 1) * .67f / (count - 1)));
        int x = Math.round(image.getWidth() * .9f);
        for (int i = y - 3; i <= y + 3; i++) {
            if (image.getPixel(x, i) == AMBER) return true;
        }
        return false;
    }

    @Test public void physicalStringsAndSustainedPianoKeysFollowTheScoreAndClearOnStop() throws Exception {
        BoundedMainActivity.onMain(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            float density = context.getResources().getDisplayMetrics().density;
            int w = Math.round(340 * density), h = Math.round(172 * density);
            Bitmap image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);
            try {
                int[] ukulele = {2,0,0,0};
                AccPlan up = AccArranger.arrange(AccPattern.parse(EIGHT), "u", "Am", ukulele, 100, 0);
                ChordTapPopup.Fretboard board = new ChordTapPopup.Fretboard(
                        context, Color.WHITE, AMBER, Color.BLACK, "u");
                board.frets = ukulele;
                layout(board, w, h);
                board.highlight(up, 0);
                board.draw(canvas);
                assertTrue(amberString(image, 4, 4));
                assertFalse("Both A4s must not light on one pluck", amberString(image, 1, 4));

                int[] guitar = {-1,0,2,2,1,0};
                AccPlan gp = AccArranger.arrange(AccPattern.parse(
                        ";ACC1: guitar 4/4 @8 5 3 (1,2) D! - TU X R"), "g", "Am", guitar, 100, 0);
                assertTrue(gp.playable());
                board = new ChordTapPopup.Fretboard(context, Color.WHITE, AMBER, Color.BLACK, "g");
                board.frets = guitar;
                layout(board, w, h);
                image.eraseColor(0);
                board.highlight(gp, 2);
                board.draw(canvas);
                for (int i = 1; i <= 6; i++) assertEquals(i <= 2, amberString(image, i, 6));
                image.eraseColor(0);
                board.highlight(gp, -1);
                board.draw(canvas);
                for (int i = 1; i <= 6; i++) assertFalse(amberString(image, i, 6));

                View grid = AccViews.create(context, gp, true, w, Color.WHITE, Color.BLACK, AMBER);
                layout(grid, w, 0);
                AccViews.highlight(grid, 2);
                assertEquals(2, GuitarStrumView.activeSlot(grid));
                AccViews.highlight(grid, 7);
                assertEquals("A rest still advances the cursor", 7, GuitarStrumView.activeSlot(grid));
                AccViews.highlight(grid, -1);
                assertEquals(-1, GuitarStrumView.activeSlot(grid));

                int[] notes = {57,60,64};
                AccPlan piano = AccArranger.arrange(AccPattern.parse(EIGHT), "p", "Am", notes, 100, 0);
                PianoKeyboard keyboard = new PianoKeyboard(context, AMBER);
                keyboard.setNotes(notes, PianoVoicings.labels(1, notes));
                keyboard.includeArrangement(piano, 1);
                layout(keyboard, w, h);
                // A2 to E4 occupies three C-based octaves. Stay below the black keys, above labels.
                float white = (w - 4 * density) / 21;
                int a2 = Math.round(2 * density + 5.5f * white);
                int c4 = Math.round(2 * density + 14.5f * white);
                int y = Math.round(8 * density + .70f * (h - 16 * density));
                keyboard.highlight(piano, 0);
                keyboard.draw(canvas);
                assertEquals(AMBER, image.getPixel(a2, y));
                keyboard.highlight(piano, 2);
                keyboard.draw(canvas);
                assertEquals("New C4", AMBER, image.getPixel(c4, y));
                assertEquals("Held A2", ColorUtils.blendARGB(AMBER, Color.WHITE, .60f), image.getPixel(a2, y));
                keyboard.highlight(piano, -1);
                keyboard.draw(canvas);
                assertEquals("Cleared bass", 0xfffafafa, image.getPixel(a2, y));

                Palette palette = new Palette(context);
                for (String theme : new String[]{"light", "dark", "amoled", "custom1", "custom2",
                        "graphiteAmber", "midnightCyan", "charcoalSage"}) {
                    palette.theme = theme;
                    palette.amoled = "amoled".equals(theme);
                    palette.dark = "dark".equals(theme) || "custom1".equals(theme) || CustomDarkThemes.isCustom(theme);
                    palette.setColors(context);
                    int accent = AccViews.visibleAccent(palette.secondaryFixed, palette.surface);
                    assertTrue(theme, ColorUtils.calculateContrast(accent, palette.surface | 0xff000000) >= 3);
                    if ("graphiteAmber".equals(theme)) assertEquals(AMBER, accent);
                }
                assertEquals("Bm", AccViews.soundingChord("Am", 1, 2));
                assertEquals("Bm/F#", AccViews.soundingChord("Am/E", 1, 2));
                assertEquals("B6/9", AccViews.soundingChord("A6/9", 1, 2));
                assertEquals("Bm", AccViews.soundingChord("Bm", 1, 0));
            } finally {
                image.recycle();
            }
            return null;
        });
    }
}
