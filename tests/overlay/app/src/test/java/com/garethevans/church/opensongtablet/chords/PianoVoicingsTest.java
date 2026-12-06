package com.garethevans.church.opensongtablet.chords;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class PianoVoicingsTest {
    private final ChordDirectory directory = new ChordDirectory();

    private List<int[]> variants(int format, String chord) {
        return PianoVoicings.variants(format, chord, directory.pianoChords(format, "$" + chord + "$"));
    }

    private Set<Integer> pitchClasses(int[] notes) {
        Set<Integer> classes = new HashSet<>();
        for (int note : notes) classes.add(note % 12);
        return classes;
    }

    private void verifyVoicings(List<int[]> variants, Integer... pitchClasses) {
        assertFalse("At least one playable voicing expected", variants.isEmpty());
        Set<Integer> expected = new HashSet<>(Arrays.asList(pitchClasses));
        Set<String> unique = new HashSet<>();
        for (int[] notes : variants) {
            assertEquals(expected, pitchClasses(notes));
            assertTrue("Voicings must be distinct", unique.add(Arrays.toString(notes)));
            for (int i = 0; i < notes.length; i++) {
                assertTrue("Pitch must be a valid MIDI note", notes[i] >= 0 && notes[i] <= 127);
                if (i > 0) assertTrue("Notes must be ordered low to high", notes[i - 1] < notes[i]);
            }
        }
    }

    @Test public void minorChordHasRootAndBothInversions() {
        List<int[]> am = variants(1, "Am");
        verifyVoicings(am, 9, 0, 4);
        assertEquals(3, am.size());
        assertArrayEquals(new int[]{57, 60, 64}, am.get(0));
        assertArrayEquals(new String[]{"A", "C", "E"}, PianoVoicings.labels(1, am.get(0)));
        assertArrayEquals(new String[]{"C", "E", "A"}, PianoVoicings.labels(1, am.get(1)));
        assertArrayEquals(new String[]{"E", "A", "C"}, PianoVoicings.labels(1, am.get(2)));
    }

    @Test public void seventhChordHasFourDifferentBassNotes() {
        List<int[]> g7 = variants(1, "G7");
        verifyVoicings(g7, 7, 11, 2, 5);
        assertEquals(4, g7.size());
        Set<Integer> basses = new HashSet<>();
        for (int[] notes : g7) basses.add(notes[0] % 12);
        assertEquals(new HashSet<>(Arrays.asList(7, 11, 2, 5)), basses);
    }

    @Test public void sharpsAndFlatsSelectSamePhysicalKeys() {
        List<int[]> db = variants(1, "Db");
        List<int[]> cs = variants(1, "C#");
        verifyVoicings(db, 1, 5, 8);
        verifyVoicings(cs, 1, 5, 8);
        assertEquals(cs.size(), db.size());
        for (int i = 0; i < cs.size(); i++) assertArrayEquals(cs.get(i), db.get(i));
        assertArrayEquals(new String[]{"C#", "F", "Ab"}, PianoVoicings.labels(1, cs.get(0)));
    }

    @Test public void euroNotationMapsBAndHToDifferentPhysicalKeys() {
        List<int[]> flat = variants(2, "B");
        List<int[]> natural = variants(2, "H");
        verifyVoicings(flat, 10, 2, 5);
        verifyVoicings(natural, 11, 3, 6);
        assertEquals("B", PianoVoicings.labels(2, flat.get(0))[0]);
        assertEquals("H", PianoVoicings.labels(2, natural.get(0))[0]);
        assertArrayEquals(new String[]{"Bb", "B"}, PianoVoicings.labels(1, new int[]{58, 59}));
        assertArrayEquals(new String[]{"B", "H"}, PianoVoicings.labels(2, new int[]{58, 59}));
    }

    @Test public void slashChordRetainsRequiredBass() {
        List<int[]> ce = variants(1, "C/E");
        verifyVoicings(ce, 0, 4, 7);
        for (int[] voicing : ce) assertEquals(4, voicing[0] % 12);
    }

    @Test public void halfDiminishedSlashAliasIsNotMistakenForBass() {
        List<int[]> cm7b5 = variants(1, "Cm7/b5");
        verifyVoicings(cm7b5, 0, 3, 6, 10);
        assertEquals(4, cm7b5.size());
    }

    @Test public void encodedPlaybackUsesTheExactPitchesNotOnlyPitchClasses() {
        assertEquals("A4,C5,E5", PianoVoicings.encode(new int[]{57, 60, 64}));
        assertEquals("C4,E4,A4", PianoVoicings.encode(new int[]{48, 52, 57}));
        assertEquals("C#4,D#4,F#4,G#4,A#4", PianoVoicings.encode(new int[]{49, 51, 54, 56, 58}));
    }

    @Test public void distinctExtendedChordsPreserveTheirAdditionalPitchClasses() {
        verifyVoicings(variants(1, "Cadd2"), 0, 2, 4, 7);
        verifyVoicings(variants(1, "C6/9"), 0, 2, 4, 7, 9);
        verifyVoicings(variants(1, "C5"), 0, 7);
    }

    @Test public void customPianoVoicingKeepsItsOriginalOrder() {
        List<int[]> custom = PianoVoicings.variants(1, "Am", "E,A,C_p_Am");
        verifyVoicings(custom, 4, 9, 0);
        assertArrayEquals(new int[]{52, 57, 60}, custom.get(0));
        assertEquals(3, custom.size());
    }

    @Test public void malformedOrUnsupportedChordDoesNotInventPitches() {
        assertTrue(PianoVoicings.variants(1, "Unknown", "_p_Unknown").isEmpty());
        assertTrue(PianoVoicings.variants(1, "Unknown", "not-a-note_p_Unknown").isEmpty());
        assertTrue(PianoVoicings.variants(1, "Unknown", null).isEmpty());
    }
}
