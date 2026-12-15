package com.garethevans.church.opensongtablet.music;

import com.garethevans.church.opensongtablet.songprocessing.GuitarStrumAudio;

import org.junit.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class AccompanimentAudioTest {
    private static final int RATE = MusicSequence.RATE, Q = MusicSequence.PPQ;

    private static short[] render(MusicSequence sequence, float[] sample, int frames, int size) {
        MusicMixer mixer = new MusicMixer(sequence, (instrument, pitch) -> sample);
        short[] output = new short[frames], block = new short[size];
        for (int offset = 0; offset < frames; offset += size) {
            int count = Math.min(size, frames - offset);
            mixer.render(block, count);
            System.arraycopy(block, 0, output, offset, count);
        }
        return output;
    }

    private static int peak(short[] output, int from, int to) {
        int max = 0;
        for (int i = from; i < to; i++) max = Math.max(max, Math.abs(output[i]));
        return max;
    }

    private static MusicSequence whole(int bpm) {
        return new MusicSequence.Builder(bpm, 4, 4)
                .note(1, "p", 45, 88, 0, 4 * Q).build(4 * Q, false);
    }

    private static float[] piano(int pitch) throws IOException {
        Path sample = Paths.get("src/main/assets/music/p/" + pitch + ".pcm");
        if (!Files.isRegularFile(sample)) sample = Paths.get("app").resolve(sample);
        ByteBuffer source = ByteBuffer.wrap(Files.readAllBytes(sample)).order(ByteOrder.LITTLE_ENDIAN);
        float[] pcm = new float[source.remaining() / 2];
        for (int i = 0; i < pcm.length; i++) pcm[i] = source.getShort() / 32768f;
        return pcm;
    }

    @Test public void realA2CoversTheLastEighthAtNormalAndSlowTempo() throws IOException {
        float[] pcm = piano(45);
        assertTrue(pcm.length >= 3 * RATE);
        for (int bpm : new int[] {100, 40}) {
            MusicSequence sequence = whole(bpm);
            assertEquals(RATE * 240 / bpm, sequence.frames);
            short[] output = render(sequence, pcm, sequence.frames + 512, 251);
            int last = peak(output, sequence.frames * 7 / 8, sequence.frames);
            assertTrue("Held A2 at " + bpm, last > 0);
            assertTrue(last < peak(output, 0, RATE / 4));
            assertEquals(0, peak(output, sequence.frames - 1, output.length));
        }
    }

    private static long stream(MusicMixer mixer, short[] block, int remaining) {
        long sum = 0;
        while (remaining > 0) {
            int count = Math.min(remaining, block.length);
            mixer.render(block, count);
            for (int i = 0; i < count; i++) sum += Math.abs(block[i]);
            remaining -= count;
        }
        return sum;
    }

    // Report host throughput, not a device latency threshold. The common builder
    // permits the same fixture to run against the previous engine and its assets.
    @Test public void twoHandPianoStreamIsStableAcrossHundredsOfLoops() throws IOException {
        MusicSequence.Builder builder = new MusicSequence.Builder(100, 4, 4);
        int[] pattern = {45, 57, 60, 57, 64, 57, 60, 57};
        for (int i = 0; i < pattern.length; i++) {
            builder.marker(i * Q / 2, i).note(i == 0 ? 1 : 2, "p", pattern[i], 88,
                    i * Q / 2, i == 0 ? Q * 4 : Q / 2);
        }
        MusicSequence sequence = builder.build(4 * Q, true);
        short[] block = new short[256];
        long[] startup = new long[51], mixing = new long[11];
        long payload = 0;
        int[] pitches = {45, 57, 60, 64};
        for (int i = -8; i < startup.length; i++) {
            long start = System.nanoTime();
            Map<Integer, float[]> samples = new HashMap<>();
            for (int pitch : pitches) samples.put(pitch, piano(pitch));
            MusicMixer mixer = new MusicMixer(sequence, (id, pitch) -> samples.get(pitch));
            long first = stream(mixer, block, block.length);
            if (i >= 0) startup[i] = System.nanoTime() - start;
            assertTrue(first > 0);
            if (i == 0) for (float[] sample : samples.values()) payload += sample.length * 4L;
        }
        Map<Integer, float[]> samples = new HashMap<>();
        for (int pitch : pitches) samples.put(pitch, piano(pitch));
        MusicMixer mixer = new MusicMixer(sequence, (id, pitch) -> samples.get(pitch));
        long expected = stream(mixer, block, RATE * 240);
        assertTrue(expected > 0);
        for (int i = -1; i < mixing.length; i++) {
            long start = System.nanoTime();
            long actual = stream(mixer, block, RATE * 240);
            if (i >= 0) mixing[i] = System.nanoTime() - start;
            assertEquals(expected, actual);
        }
        Arrays.sort(startup);
        Arrays.sort(mixing);
        System.out.println("Piano JVM: 4 decoded pitches " + payload + " bytes, median load, schedule"
                + " and mix 256 frames " + startup[25] / 1e6 + " ms, mix 240 s "
                + mixing[5] / 1e6 + " ms");
    }

    @Test public void aLongHoldDecaysSmoothlyWithoutRepeatingTheAttack() {
        MusicSequence sequence = whole(40);
        float[] pcm = new float[RATE];
        Arrays.fill(pcm, .01f);
        pcm[0] = .25f;
        short[] output = render(sequence, pcm, sequence.frames, 127);
        assertArrayEquals(output, render(sequence, pcm, sequence.frames, 256));
        assertTrue(output[0] > output[1]);
        for (int i = 2; i < output.length; i++) {
            assertTrue(output[i] <= output[i - 1]);
            assertTrue(output[i - 1] - output[i] <= 2);
        }
        assertTrue(output[output.length - RATE / 8] > 0);
        assertEquals(0, output[output.length - 1]);
    }

    @Test public void firstLoopDoesNotBorrowAnAttackFromItsOwnFuture() {
        int[] frets = {-1, 0, 2, 2, 1, 0};
        MusicSequence loop = MusicSequence.strum(
                GuitarStrumAudio.plan("- - D -", "4/4", 240, frets));
        float[] sustain = new float[RATE];
        Arrays.fill(sustain, .01f);
        short[] output = render(loop, sustain, loop.frames * 2, 197);
        assertEquals(0, peak(output, 0, RATE / 2));
        assertTrue(output[RATE / 2] > 0);
        assertTrue(output[RATE] > 0);
        assertTrue(output[RATE + RATE / 4] > 0);
    }

    @Test public void fractionalAudioFramesAndMarkersStayAlignedWithOneBluetoothPrefix() {
        MusicSequence loop = new MusicSequence.Builder(137, 3, 8)
                .note(1, "p", 45, 88, 0, Q / 2)
                .marker(0, 0).marker(Q / 2, 1).build(3 * Q / 2, true);
        PlaybackTimeline timeline = new PlaybackTimeline(true);
        int lead = timeline.leadFrames();
        timeline.written(lead);
        float[] impulse = new float[100];
        impulse[0] = .1f;
        int frames = (int) Math.round(RATE * 90.0 * 200 / 137);
        short[] output = render(loop, impulse, frames, 251);
        assertArrayEquals(output, render(loop, impulse, frames, 128));
        for (int cycle = 0; cycle < 200; cycle++) {
            int start = (int) Math.round(RATE * 90.0 * cycle / 137);
            assertTrue(output[start] > 0);
            if (cycle > 0) assertEquals(0, output[start - 1]);
            assertEquals(0, loop.markerAt(timeline.musicFrame(lead + start)));
            assertEquals(cycle == 0 ? -1 : 1, loop.markerAt(timeline.musicFrame(lead + start - 1)));
            assertEquals(0, timeline.silenceChunk(256));
        }
        long far = Math.round(RATE * 90.0 * 1_000_000 / 137);
        assertEquals(1, loop.markerAt(far - 1));
        assertEquals(0, loop.markerAt(far));
    }

    @Test public void fractionalWrapNeitherDropsNorDuplicatesSustainedSamples() {
        for (int bpm : new int[] {137, 139}) {
            MusicSequence loop = new MusicSequence.Builder(bpm, 3, 8)
                    .note(0, "g", 45, 80, Q, Q).build(3 * Q / 2, true, true);
            float[] ramp = new float[RATE];
            for (int i = 0; i < ramp.length; i++) ramp[i] = .00003f * i;
            short[] output = render(loop, ramp, loop.frames * 25, 173);
            for (int cycle = 1; cycle < 25; cycle++) {
                int frame = (int) loop.cycleStart(cycle);
                // This rising ramp advances 1.50 PCM units per sample.
                int step = output[frame] - output[frame - 1];
                assertTrue(step == 1 || step == 2);
            }
            MusicSequence once = loop.once();
            short[] preview = render(once, ramp, once.frames, 173);
            assertEquals(0, preview[once.frames - 1]);
        }
    }
}
