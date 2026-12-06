package com.garethevans.church.opensongtablet.chords;

import org.junit.Test;
import static org.junit.Assert.*;

public class ChordInstrumentAudioTest {
    @Test public void downstrokeSeparatesStringsInPhysicalOrder() {
        // Reentrant ukulele begins at G4, followed by the lower C4.
        int[] pitches = FrettedVoicings.pitches("u", new int[]{0, 0, 0, 0});
        assertArrayEquals(new int[]{67, 60, 64, 69}, pitches);
        for (int i = 0; i < pitches.length; i++) {
            assertEquals(i * 882, ChordInstrumentAudio.noteStartFrame(i, false));
        }
        // Six strings span 100 ms, from the first to the final attack.
        assertEquals(4410, ChordInstrumentAudio.noteStartFrame(5, false));
    }

    @Test public void pairedMandolinAttackPrecedesNextCourse() {
        int first = ChordInstrumentAudio.noteStartFrame(1, false);
        int second = ChordInstrumentAudio.pairedCourseStartFrame(first);
        int following = ChordInstrumentAudio.noteStartFrame(2, false);
        assertEquals(353, second - first); // 8 ms rounded at 44.1 kHz
        assertTrue(second < following);
    }

    @Test public void pianoRemainsSimultaneous() {
        for (int i = 0; i < 6; i++) {
            assertEquals(0, ChordInstrumentAudio.noteStartFrame(i, true));
        }
    }
}
