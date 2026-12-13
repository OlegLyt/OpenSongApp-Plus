package com.garethevans.church.opensongtablet.songprocessing;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class GuitarStrumAudioTest {
    // Standard low-to-high open D voicing: muted E, muted A, D, A, D, F#.
    private static final int[] D = {-1, -1, 0, 2, 3, 2};

    @Test public void strokesUsePhysicalStringOrderAndRestrictBassAndTreble() {
        assertArrayEquals(new int[]{50, 57, 62, 66}, GuitarStrumAudio.pitchesForStroke("D", D));
        assertArrayEquals(new int[]{66, 62, 57, 50}, GuitarStrumAudio.pitchesForStroke("U", D));
        assertArrayEquals(new int[]{50}, GuitarStrumAudio.pitchesForStroke("BD", D));
        assertArrayEquals(new int[]{50}, GuitarStrumAudio.pitchesForStroke("B", D));
        assertArrayEquals(new int[]{50}, GuitarStrumAudio.pitchesForStroke("BU!", D));
        assertArrayEquals(new int[]{57, 62, 66}, GuitarStrumAudio.pitchesForStroke("TD", D));
        assertArrayEquals(new int[]{66, 62, 57}, GuitarStrumAudio.pitchesForStroke("TU!", D));
        assertArrayEquals(new int[0], GuitarStrumAudio.pitchesForStroke("-", D));
        // A muted stroke has no sustained chord pitches; separately check that it
        // has an audible percussive waveform rather than disappearing as a rest.
        assertArrayEquals(new int[0], GuitarStrumAudio.pitchesForStroke("X", D));

        // Do not sort pitches numerically: a voicing with crossed string pitches
        // must always sound in the actual low-string->high-string order.
        int[] crossed = {12, 0, -1, 0, 0, 0};
        assertArrayEquals(new int[]{52, 45, 55, 59, 64}, GuitarStrumAudio.pitchesForStroke("D", crossed));
        assertArrayEquals(new int[]{64, 59, 55, 45, 52}, GuitarStrumAudio.pitchesForStroke("U", crossed));
        assertTrue(GuitarStrumAudio.gainForStroke("BD!") > GuitarStrumAudio.gainForStroke("BD"));
    }

    private static void assertBarTiming(String pattern, String meter, int bpm, double slotSeconds) {
        GuitarStrumAudio.Plan plan = GuitarStrumAudio.plan(pattern, meter, bpm, D);
        assertNotNull(plan);
        assertArrayEquals(pattern.split(" "), plan.tokens);
        assertEquals(plan.tokens.length + 1, plan.slotStarts.length);
        for (int i = 0; i < plan.tokens.length; i++) {
            assertEquals("Each slot stays on the musical grid without accumulating rounded intervals",
                    i * slotSeconds * GuitarStrumAudio.RATE, plan.slotStarts[i], 1.0);
            assertEquals(i, plan.slotAt(plan.slotStarts[i]));
            assertEquals(i, plan.slotAt(plan.slotStarts[i + 1] - 1));
            assertEquals(i, plan.slotAt(plan.frames * 2L + plan.slotStarts[i]));
        }
        assertEquals(plan.tokens.length * slotSeconds * GuitarStrumAudio.RATE, plan.frames, 1.0);
        assertEquals("End boundary defines exact loop duration", plan.frames, plan.slotStarts[plan.tokens.length]);
        assertTrue("Loop must have positive length", plan.frames > 0);
        assertEquals("Highlight wraps to first beat at the exact loop boundary", 0, plan.slotAt(plan.frames));
    }

    @Test public void eighthAndSixteenthSlotsFollowSongTempoWithoutDrift() {
        assertBarTiming("D - D U - U D U", "4/4", 125, 0.24);
        assertBarTiming("D - D U - U D U D - D U - U D U", "4/4", 125, 0.12);
        assertBarTiming("D U D U D U", "3/4", 120, 0.25);
        assertBarTiming("D U D U D U", "6/8", 120, 0.25);
        // Incomplete or ungrouped pattern counts each slot as a written beat.
        assertBarTiming("D U X", "4/4", 120, 0.5);
        assertBarTiming("D U D U", "invalid", 0, 0.6);
        // 123 BPM intentionally does not yield an integral number of frames per slot.
        assertBarTiming("D - D U - U D U", "4/4", 123, 60.0 / 123.0 / 2);
        assertNull(GuitarStrumAudio.plan("OFF", "4/4", 125, D));
        assertNull(GuitarStrumAudio.plan("D U", "4/4", 125, new int[]{-1, -1, -1, -1, -1, -1}));
        assertNull(GuitarStrumAudio.plan("BAD", "4/4", 125, D));
    }

    private static boolean audible(short[] data) {
        for (short sample : data) if (sample != 0) return true;
        return false;
    }

    @Test public void offlineRendererProducesSoundForStrumAndMuteButNotAnAllRestBar() {
        GuitarStrumAudio.Plan rests = GuitarStrumAudio.plan("- - - -", "4/4", 125, D);
        GuitarStrumAudio.Plan mutes = GuitarStrumAudio.plan("X X X X", "4/4", 125, D);
        GuitarStrumAudio.Plan strokes = GuitarStrumAudio.plan("D U BD TD", "4/4", 125, D);
        assertNotNull(rests);
        assertNotNull(mutes);
        assertNotNull(strokes);
        short[] silent = GuitarStrumAudio.render(rests);
        short[] percussive = GuitarStrumAudio.render(mutes);
        short[] chord = GuitarStrumAudio.render(strokes);
        assertEquals(rests.frames, silent.length);
        assertEquals(mutes.frames, percussive.length);
        assertEquals(strokes.frames, chord.length);
        assertFalse("No string attack in a rest-only bar", audible(silent));
        assertTrue("A muted stroke is a real percussive attack", audible(percussive));
        assertTrue("Native guitar rendering is not silent", audible(chord));
        assertFalse("Muted strokes must not sound the same as open chord strokes",
                Arrays.equals(percussive, chord));
    }
    @Test public void chordAndRhythmUseTheSameProvidedSteelSamplesAndPreserveStrokeOrder() {
        java.util.List<Integer> requested = new java.util.ArrayList<>();
        GuitarStrumAudio.SampleProvider provider = pitch -> {
            requested.add(pitch);
            // Include a long enough silent tail that the rhythm release envelope
            // does not attenuate the first attack of this artificial sample.
            float[] note = new float[1024];
            note[0] = pitch / 100f;
            note[1] = pitch / 200f;
            return note;
        };
        int[] pitches = GuitarStrumAudio.pitchesForStroke("D", D);
        short[] chord = GuitarStrumAudio.renderChord(pitches, provider, () -> false);
        assertNotNull(chord);
        assertEquals(30870 + 441 * (pitches.length - 1), chord.length);
        assertEquals(java.util.Arrays.asList(50,57,62,66), requested);
        assertTrue(chord[0] != 0 && chord[441] != 0);
        requested.clear();
        GuitarStrumAudio.Plan plan = GuitarStrumAudio.plan("D U", "4/4", 125, D);
        short[] rhythm = GuitarStrumAudio.render(plan, provider, () -> false);
        assertNotNull(rhythm);
        assertEquals(java.util.Arrays.asList(50,57,62,66), requested);
        assertEquals(rhythm[0], chord[0]);
        // First attack of the upstroke is the highest physical string.
        assertTrue(Math.abs(rhythm[plan.slotStarts[1]]) > Math.abs(rhythm[0]));
        assertNull(GuitarStrumAudio.render(plan, pitch -> null, () -> false));
        assertNull(GuitarStrumAudio.renderChord(pitches, pitch -> null, () -> false));
        assertNull(GuitarStrumAudio.render(plan, provider, () -> true));
        assertNull(GuitarStrumAudio.renderChord(pitches, provider, () -> true));
    }
}
