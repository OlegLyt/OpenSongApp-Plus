package com.garethevans.church.opensongtablet.chords;

import org.junit.Test;
import static org.junit.Assert.*;

public class ChordInstrumentAudioTest {
    @Test public void customAndDirectoryCodesPreserveStringOrderAndDuplicatePitches() {
        assertArrayEquals(new int[]{45,52,57,60,64},
                FrettedVoicings.directoryPitches("g", "x02210_1_g_Am"));
        assertArrayEquals(new int[]{69,60,64,69},
                FrettedVoicings.directoryPitches("u", "2000_1_u_Am"));
        assertArrayEquals(new int[]{55,62,69,76},
                FrettedVoicings.directoryPitches("m", "0000_1_m"));
        for (String instrument : new String[]{"b","c"}) {
            assertArrayEquals(new int[]{50,55,59,62},
                    FrettedVoicings.directoryPitches(instrument, "0000_1_" + instrument));
        }
        assertArrayEquals(new int[]{67,50,55,59,62},
                FrettedVoicings.directoryPitches("B", "00000_1_B"));
    }

    @Test public void offsetAffectsOnlyFrettedStringsAndInvalidCodesAreSilent() {
        assertArrayEquals(new int[]{40,50,56,62,67},
                FrettedVoicings.directoryPitches("g", "01234x_5_g_custom"));
        for (String code : new String[]{null,"","_","xxxxxx","002","123456_999999999999"}) {
            assertEquals(0, FrettedVoicings.directoryPitches("g", code).length);
        }
    }

    @Test public void livePianoEditorKeepsSelectedOctavesAcrossTheWholeKeyboard() {
        java.util.List<Boolean> keys = new java.util.ArrayList<>(java.util.Collections.nCopies(29, false));
        keys.set(12, true);
        keys.set(28, true);
        assertArrayEquals(new int[]{60,76}, PianoVoicings.editorPitches(keys));
        java.util.Collections.fill(keys, true);
        int[] notes = PianoVoicings.editorPitches(keys);
        assertEquals(29, notes.length);
        assertArrayEquals(notes, PianoVoicings.decodeDirectory(PianoVoicings.encode(notes)));
    }

    @Test public void pianoUsesOrderedDirectoryNotesAndOriginalExplicitOctaveConvention() {
        assertArrayEquals(new int[]{57,60,64}, PianoVoicings.decodeDirectory("A,C,E_p_Am"));
        assertArrayEquals(new int[]{52,57,60}, PianoVoicings.decodeDirectory("E,A,C_p_Am"));
        int[] pitches = {38,57,69,76};
        assertArrayEquals(pitches, PianoVoicings.decodeDirectory(PianoVoicings.encode(pitches)));
        assertNull(PianoVoicings.decodeDirectory("E99"));
        assertNull(PianoVoicings.decodeDirectory("_p_Am"));
    }
}
