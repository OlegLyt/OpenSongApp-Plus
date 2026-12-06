package com.garethevans.church.opensongtablet;

import com.garethevans.church.opensongtablet.chords.GuitarVoicings;
import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.*;

public class GuitarVoicingsTest {
    private static final int[] OPEN = {40,45,50,55,59,64};

    @Test public void standardTuningAndChromaticNotes() {
        String[] open = {"E","A","D","G","B","E"};
        for (int i = 0; i < 6; i++) {
            assertEquals(open[i], GuitarVoicings.note(i, 0));
            assertEquals(open[i], GuitarVoicings.note(i, 12));
        }
        assertEquals("F", GuitarVoicings.note(0, 1));
        assertEquals("F#", GuitarVoicings.note(0, 2));
        assertEquals("Eb", GuitarVoicings.note(2, 1));
    }

    @Test public void openMutedAndFretsDecode() {
        assertArrayEquals(new int[]{-1,3,2,0,1,0}, GuitarVoicings.decode("x32010"));
        assertArrayEquals(new int[]{-1,0,8,9,10,8}, GuitarVoicings.decode("x01231_8_g"));
    }

    @Test public void higherPositionRoundTrip() {
        int[] frets = {-1, 0, 8, 10, 10, 8};
        assertArrayEquals(frets, GuitarVoicings.decode(GuitarVoicings.encode(frets)));
    }

    @Test public void malformedShapeIsRejected() {
        assertNull(GuitarVoicings.decode(null));
        assertNull(GuitarVoicings.decode("abc"));
        assertNull(GuitarVoicings.decode("12345"));
    }

    private void verifyVoicings(String chord, String code, Set<Integer> wanted, int bass) {
        List<int[]> variants = GuitarVoicings.variants(chord, code);
        assertTrue("Expected multiple positions", variants.size() > 1);
        assertTrue("Limit must be respected", variants.size() <= 16);
        Set<String> unique = new HashSet<>();
        Set<Integer> positions = new HashSet<>();
        for (int[] f : variants) {
            assertEquals(6, f.length);
            assertTrue("Duplicate voicing", unique.add(Arrays.toString(f)));
            Set<Integer> notes = new HashSet<>();
            int low = Integer.MAX_VALUE, min = Integer.MAX_VALUE, max = 0;
            for (int i = 0; i < f.length; i++) {
                if (f[i] >= 0) {
                    notes.add((OPEN[i] + f[i]) % 12);
                    low = Math.min(low, OPEN[i] + f[i]);
                    if (f[i] > 0) {
                        min = Math.min(min, f[i]);
                        max = Math.max(max, f[i]);
                    }
                }
            }
            assertEquals(chord + " pitch classes", wanted, notes);
            if (bass >= 0) assertEquals("Slash bass", bass, low % 12);
            if (min != Integer.MAX_VALUE) {
                positions.add(min);
                assertTrue("No excessive fret span", max - min <= 3);
            }
            assertArrayEquals(f, GuitarVoicings.decode(GuitarVoicings.encode(f)));
        }
        assertTrue("Different fret positions required", positions.size() >= 2);
    }

    @Test public void majorChordPitchClassesAndPositions() {
        verifyVoicings("C", "x32010", new HashSet<>(Arrays.asList(0,4,7)), -1);
    }

    @Test public void minorChordPitchClassesAndPositions() {
        verifyVoicings("Am", "x02210", new HashSet<>(Arrays.asList(9,0,4)), -1);
    }

    @Test public void dominantSeventhPitchClassesAndPositions() {
        verifyVoicings("G7", "320001", new HashSet<>(Arrays.asList(7,11,2,5)), -1);
    }

    @Test public void inversionsHaveRequestedLowestSoundingNote() {
        verifyVoicings("C/E", "032010", new HashSet<>(Arrays.asList(0,4,7)), 4);
    }

    @Test public void unsupportedChordWithoutOriginalHasNoVoicings() {
        assertTrue(GuitarVoicings.variants("unknown", null).isEmpty());
    }
}
