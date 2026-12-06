package com.garethevans.church.opensongtablet.chords;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PianoKeyboardInstrumentedTest {
    private static final int ACCENT = 0xffe90022;

    @Test public void chromaticKeyGeometryAcrossAnOctave() {
        float[] expected = {0.5f, 1f, 1.5f, 2f, 2.5f, 3.5f, 4f, 4.5f, 5f, 5.5f, 6f, 6.5f};
        for (int pitch = 0; pitch < 12; pitch++) {
            assertEquals(expected[pitch], PianoKeyboard.keyCenterInWhiteUnits(48 + pitch, 4), 0.0001f);
            assertEquals(expected[pitch] + 7, PianoKeyboard.keyCenterInWhiteUnits(60 + pitch, 4), 0.0001f);
        }
    }

    private boolean hasAccent(Bitmap image, float x, float y, float radius) {
        int r = Math.max(1, (int) radius);
        for (int row = Math.max(0, (int) y - r); row <= Math.min(image.getHeight() - 1, (int) y + r); row++) {
            for (int col = Math.max(0, (int) x - r); col <= Math.min(image.getWidth() - 1, (int) x + r); col++) {
                if (image.getPixel(col, row) == ACCENT) return true;
            }
        }
        return false;
    }

    @Test public void renderedMarkersMatchWhiteAndBlackKeysAndChangeWithInversions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            float density = context.getResources().getDisplayMetrics().density;
            PianoKeyboard keyboard = new PianoKeyboard(context, ACCENT);
            int width = (int) (280 * density);
            int height = (int) (172 * density);
            keyboard.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            keyboard.layout(0, 0, width, height);
            Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(image);

            float left = 2 * density;
            float top = 8 * density;
            float whiteWidth = (width - 4 * density) / 14f;
            float drawingHeight = height - 16 * density;
            float whiteMarkerY = top + drawingHeight * 0.84f;
            float blackMarkerY = top + drawingHeight * 0.61f * 0.78f;
            float scan = whiteWidth * 0.42f;
            try {
                int[] root = {57,60,64};
                keyboard.setNotes(root, PianoVoicings.labels(1, root));
                keyboard.draw(canvas);
                assertTrue("A must mark A, not first C", hasAccent(image, left + 5.5f * whiteWidth, whiteMarkerY, scan));
                assertTrue("C is above A in Am", hasAccent(image, left + 7.5f * whiteWidth, whiteMarkerY, scan));
                assertTrue("E is above C in Am", hasAccent(image, left + 9.5f * whiteWidth, whiteMarkerY, scan));
                assertFalse("First C must not be highlighted", hasAccent(image, left + 0.5f * whiteWidth, whiteMarkerY, scan));
                assertEquals("A 3, C 4, E 4", keyboard.getContentDescription().toString());

                image.eraseColor(0);
                int[] inversion = {48,52,57};
                keyboard.setNotes(inversion, PianoVoicings.labels(1, inversion));
                keyboard.draw(canvas);
                assertTrue("Inversion highlights the lower C", hasAccent(image, left + 0.5f * whiteWidth, whiteMarkerY, scan));
                assertFalse("The upper C is no longer selected", hasAccent(image, left + 7.5f * whiteWidth, whiteMarkerY, scan));
                assertEquals("C 3, E 3, A 3", keyboard.getContentDescription().toString());

                image.eraseColor(0);
                int[] accidental = {49,53,56};
                keyboard.setNotes(accidental, PianoVoicings.labels(1, accidental));
                keyboard.draw(canvas);
                assertTrue("C# is a black key between C and D", hasAccent(image, left + whiteWidth, blackMarkerY, scan));
                assertTrue("Ab is a black key between G and A", hasAccent(image, left + 5f * whiteWidth, blackMarkerY, scan));
                assertFalse("C# is not marked on the white key portion", hasAccent(image, left + whiteWidth, whiteMarkerY, scan));
                assertEquals("C# 3, F 3, Ab 3", keyboard.getContentDescription().toString());
            } finally {
                image.recycle();
            }
        });
    }
}
