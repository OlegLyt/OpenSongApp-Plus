package com.garethevans.church.opensongtablet.music;

import com.garethevans.church.opensongtablet.songprocessing.GuitarStrumAudio;

import org.junit.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/** JVM smoke benchmark with the production steel recordings. No device latency claims. */
public class MusicStreamingTest {
    private static float[] decode(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        ByteBuffer raw = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        float[] wave = new float[bytes.length / 2];
        for (int i = 0; i < wave.length; i++) wave[i] = raw.getShort() / 32768f;
        return wave;
    }

    private static Path steelDirectory() {
        String override = System.getProperty("opensong.steel");
        if (override != null) return Paths.get(override);
        Path dir = Paths.get("src/main/assets/plus/steel");
        return Files.isDirectory(dir) ? dir : Paths.get("app").resolve(dir);
    }

    static MusicMixer sixStringMixer() throws IOException {
        int[] frets = {0, 2, 2, 1, 0, 0};
        Path dir = steelDirectory();
        Map<Integer, float[]> notes = new HashMap<>();
        for (int pitch : GuitarStrumAudio.pitchesForStroke("D", frets)) {
            notes.put(pitch, decode(dir.resolve(pitch + ".pcm")));
        }
        String pattern = String.join(" ", Collections.nCopies(16, "D U"));
        MusicSequence loop = MusicSequence.strum(GuitarStrumAudio.plan(pattern, "32/4", 40, frets));
        assertEquals(48 * MusicSequence.RATE, loop.frames);
        return new MusicMixer(loop, (instrument, pitch) -> notes.get(pitch));
    }

    // No full-loop PCM allocation. Validate the output at the same time as it is rendered.
    static long stream(MusicMixer mixer, short[] block, int cycles) {
        long energy = 0;
        int remaining = cycles * 48 * MusicSequence.RATE;
        while (remaining > 0) {
            int count = Math.min(remaining, block.length);
            mixer.render(block, count);
            for (int i = 0; i < count; i++) energy += (long) block[i] * block[i];
            remaining -= count;
        }
        return energy;
    }

    @Test public void sixStringPlaybackIsStableAcrossRepeatedLongCycles() throws IOException {
        MusicMixer mixer = sixStringMixer();
        short[] block = new short[256];
        long energy = stream(mixer, block, 1);
        assertTrue(energy > 0);
        long start = System.nanoTime();
        long measured = stream(mixer, block, 5);
        long elapsed = System.nanoTime() - start;
        assertEquals(5 * energy, measured);
        // Report throughput instead of imposing a wall-time threshold on a shared CI runner.
        System.out.println("MusicMixer: rendered 240 s of six-string PCM in " + elapsed / 1e6 + " ms");
    }
}
