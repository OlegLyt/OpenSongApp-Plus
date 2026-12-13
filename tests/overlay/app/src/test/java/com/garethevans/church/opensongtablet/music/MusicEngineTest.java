package com.garethevans.church.opensongtablet.music;

import com.garethevans.church.opensongtablet.songprocessing.GuitarStrumAudio;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class MusicEngineTest {
    private static final int Q = 960;
    private static final int RATE = 22050;
    private static final int[] AM = {-1, 0, 2, 2, 1, 0};

    // Deliberately quiet, distinct impulses expose onset timing and physical string order.
    private static final MusicMixer.Bank IMPULSE = (instrument, pitch) -> {
        float[] wave = new float[1024];
        wave[0] = pitch / 2048f;
        return wave;
    };

    private static short[] render(MusicSequence seq, MusicMixer.Bank bank, int count, int blockSize) {
        MusicMixer mixer = new MusicMixer(seq, bank);
        short[] out = new short[count];
        short[] block = new short[blockSize];
        for (int i = 0; i < count; i += blockSize) {
            int n = Math.min(blockSize, count - i);
            mixer.render(block, n);
            System.arraycopy(block, 0, out, i, n);
        }
        return out;
    }

    @Test public void tempoChangeIntegratesAbsoluteTimeForNotesAndMarkers() {
        assertEquals(Q, MusicSequence.PPQ);
        assertEquals(RATE, MusicSequence.RATE);
        MusicSequence seq = new MusicSequence.Builder(120, 6, 8)
                .tempo(Q, 60)
                .note(0, "p", 60, 80, Q / 2, Q)
                .note(0, "p", 64, 80, Q * 2, Q)
                .marker(Q, 10).marker(Q * 2, 20).build(3 * Q, false);
        assertEquals(6, seq.numerator);
        assertEquals(8, seq.denominator);
        assertEquals(RATE * 5 / 2, seq.frames);
        assertEquals(-1, seq.markerAt(RATE / 2 - 1));
        assertEquals(10, seq.markerAt(RATE / 2));
        assertEquals(10, seq.markerAt(RATE * 3 / 2 - 1));
        assertEquals(20, seq.markerAt(RATE * 3 / 2));
        assertEquals(-1, seq.markerAt(seq.frames));
        short[] pcm = render(seq, IMPULSE, seq.frames, 127);
        assertTrue(pcm[Math.round(RATE * .25f)] > 0);
        assertTrue(pcm[RATE * 3 / 2] > 0);
    }

    @Test public void transposeKeepsTrackIdentityAndDoesNotMutateSource() {
        MusicSequence seq = new MusicSequence.Builder(100, 4, 4)
                .note(0, "g", 59, 80, 0, Q).note(1, "p", 60, 100, 0, Q)
                .marker(0, 35).build(Q, true);
        Set<String> requested = new HashSet<>();
        MusicMixer.Bank bank = (instrument, pitch) -> {
            requested.add(instrument + pitch);
            return IMPULSE.sample(instrument, pitch);
        };
        MusicSequence up = seq.transpose(2);
        up.preload(bank);
        assertEquals(new HashSet<>(Arrays.asList("g61", "p62")), requested);
        assertEquals(35, up.markerAt(up.frames * 1_000_000L));
        requested.clear();
        seq.preload(bank);
        assertEquals(new HashSet<>(Arrays.asList("g59", "p60")), requested);
        assertThrows(IllegalArgumentException.class, () -> seq.transpose(68));
        assertThrows(IllegalArgumentException.class, () -> seq.transpose(-60));
    }

    @Test public void independentVoicesOverlapAndRespectVelocityAndRelease() {
        float[] sustain = new float[RATE];
        Arrays.fill(sustain, .02f);
        MusicSequence seq = new MusicSequence.Builder(120, 4, 4)
                .note(0, "g", 60, 40, 0, Q)
                .note(1, "p", 60, 120, Q / 2, Q)
                .build(2 * Q, false);
        short[] pcm = render(seq, (instrument, pitch) -> sustain, seq.frames, 191);
        int soft = pcm[RATE / 8], together = pcm[3 * RATE / 8], loud = pcm[5 * RATE / 8];
        assertTrue(soft > 0 && loud > soft && together > loud);
        assertEquals(0, pcm[7 * RATE / 8]);
    }

    @Test public void allChordProfilesUseBankAndPlayOnlyOnce() {
        for (String code : new String[]{"g", "u", "m", "c", "b", "B", "p"}) {
            MusicSequence seq = MusicSequence.chord(code, new int[]{67, 60, 64}, 20, 1200);
            assertFalse(seq.loop);
            short[] pcm = render(seq, IMPULSE, seq.frames + 1000, 251);
            assertTrue(code, pcm[0] > 0);
            if ("p".equals(code)) {
                assertEquals(0, pcm[441]);
                short[] single = render(MusicSequence.chord(code, new int[]{67}, 0, 1200),
                        IMPULSE, 1, 1);
                assertTrue(pcm[0] > single[0]);
            } else {
                assertTrue(code, pcm[0] > pcm[441] && pcm[441] > 0);
                assertTrue(code, pcm[882] > pcm[441]);
            }
            for (int i = seq.frames; i < pcm.length; i++) assertEquals(0, pcm[i]);
        }
    }

    @Test public void strumAndChordHaveIdenticalFirstAttackAndRespectPhysicalOrder() {
        int[] pitches = GuitarStrumAudio.pitchesForStroke("D", AM);
        MusicSequence chord = MusicSequence.chord("g", pitches, 20, 1200);
        assertEquals(30870 + 441 * (pitches.length - 1), chord.frames);
        short[] preview = render(chord, IMPULSE, 441, 91);
        GuitarStrumAudio.Plan plan = GuitarStrumAudio.plan("D U D! -", "4/4", 123, AM);
        MusicSequence loop = MusicSequence.strum(plan);
        short[] pcm = render(loop, IMPULSE, loop.frames, 117);
        assertEquals(preview[0], pcm[0]);
        assertTrue(pcm[plan.slotStarts[1]] > pcm[0]);
        assertTrue(pcm[plan.slotStarts[2]] > pcm[0]);
        assertEquals(0, pcm[plan.slotStarts[3]]);
    }

    @Test public void skippedStrokeLetsStringsRingAndMuteDampsThem() {
        float[] sustained = new float[38587];
        Arrays.fill(sustained, .01f);
        GuitarStrumAudio.Plan plan = GuitarStrumAudio.plan("D - X -", "4/4", 240, AM);
        MusicSequence loop = MusicSequence.strum(plan);
        short[] pcm = render(loop, (instrument, pitch) -> sustained, loop.frames, 128);
        assertTrue(pcm[plan.slotStarts[1]] > 0);
        assertEquals(0, pcm[plan.slotStarts[3]]);
        short[] mute = render(loop, (instrument, pitch) -> new float[1024], loop.frames, 128);
        boolean sounded = false;
        for (int i = plan.slotStarts[2]; i < plan.slotStarts[3]; i++) sounded |= mute[i] != 0;
        assertTrue("X must make its own percussive sound", sounded);
    }

    @Test public void markersRemainAlignedThroughWrapAndDifferentBlockSizes() {
        for (String meter : new String[]{"2/4", "3/4", "4/4", "6/8", "9/8", "12/8"}) {
            int beats = Integer.parseInt(meter.split("/")[0]);
            StringBuilder pattern = new StringBuilder();
            for (int i = 0; i < beats; i++) pattern.append(i % 2 == 0 ? "D - " : "BU TU! ");
            GuitarStrumAudio.Plan plan = GuitarStrumAudio.plan(pattern.toString().trim(), meter, 137, AM);
            MusicSequence seq = MusicSequence.strum(plan);
            assertTrue(seq.loop);
            assertEquals(plan.frames, seq.frames);
            for (int i = 0; i < plan.tokens.length; i++) {
                long base = seq.frames * 1_000_000L;
                assertEquals(i, seq.markerAt(base + plan.slotStarts[i]));
                assertEquals(i, seq.markerAt(base + plan.slotStarts[i + 1] - 1));
            }
            short[] pcm = render(seq, IMPULSE, seq.frames * 2, 127);
            assertArrayEquals(pcm, render(seq, IMPULSE, seq.frames * 2, 256));
            assertArrayEquals(Arrays.copyOf(pcm, seq.frames),
                    Arrays.copyOfRange(pcm, seq.frames, pcm.length));
        }
    }

    @Test public void invalidMidiDataAndMeterAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MusicSequence.Builder(100, 3, 5));
        assertThrows(IllegalArgumentException.class, () -> new MusicSequence.Builder(0, 4, 4));
        assertThrows(IllegalArgumentException.class, () ->
                new MusicSequence.Builder(120, 4, 4).note(0, "g", 128, 100, 0, Q).build(Q, false));
        assertThrows(IllegalArgumentException.class, () ->
                new MusicSequence.Builder(120, 4, 4).note(0, "g", 48, 128, 0, Q).build(Q, false));
    }
}
