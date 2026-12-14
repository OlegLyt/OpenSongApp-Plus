package com.garethevans.church.opensongtablet.music;

import android.content.Context;
import java.util.concurrent.atomic.AtomicInteger;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Force the route decision on the emulator. Acoustic onset still requires a real speaker. */
@RunWith(AndroidJUnit4.class)
public class BluetoothPreparationInstrumentedTest {
    @Test public void prefixDoesNotConsumeFirstBeatOrRepeatWithLoop() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Object row = new Object();
        Object other = new Object();
        MusicEngine.stop();
        try {
            MusicSequence loop = new MusicSequence.Builder(60, 2, 4)
                    .marker(0, 0).marker(MusicSequence.PPQ, 1)
                    .note(0, "g", 60, 90, 0, MusicSequence.PPQ)
                    .build(2 * MusicSequence.PPQ, true);
            LinkedBlockingQueue<Integer> slots = new LinkedBlockingQueue<>();
            AtomicInteger routes = new AtomicInteger();
            assertTrue(MusicEngine.play(row, context, loop, null, slots::offer, true,
                    track -> { routes.incrementAndGet(); return true; }));
            MusicEngine.stop(other);
            assertTrue(MusicEngine.isPlaying(row));
            assertNull("No marker during lead-in", slots.poll(250, TimeUnit.MILLISECONDS));
            for (int marker : new int[]{0, 1, 0}) {
                assertEquals(Integer.valueOf(marker), slots.poll(30, TimeUnit.SECONDS));
            }
            assertTrue(MusicEngine.hasStarted(row));
            assertEquals("One track for prefix and repeats", 1, routes.get());
            assertFalse(MusicEngine.play(row, context, loop, null, slots::offer, true));
            assertFalse(MusicEngine.isPlaying(row));

            // Cancel an actual prefix before its first music frame.
            java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(1);
            assertTrue(MusicEngine.play(row, context, loop, null, null, true,
                    track -> { ready.countDown(); return true; }));
            assertTrue(ready.await(30, TimeUnit.SECONDS));
            MusicEngine.stop(row);
            assertFalse(MusicEngine.isPlaying(row));

            // A finite preview shorter than the prefix must still emit its first marker.
            MusicSequence shortNote = new MusicSequence.Builder(120, 4, 4)
                    .marker(0, 7).note(0, "p", 60, 100, 0, MusicSequence.PPQ)
                    .build(MusicSequence.PPQ, false);
            LinkedBlockingQueue<Integer> oneShot = new LinkedBlockingQueue<>();
            assertTrue(MusicEngine.play(other, context, shortNote, null, oneShot::offer, false,
                    track -> true));
            assertEquals(Integer.valueOf(7), oneShot.poll(30, TimeUnit.SECONDS));
            assertEquals(Integer.valueOf(-1), oneShot.poll(30, TimeUnit.SECONDS));
            assertFalse(MusicEngine.isPlaying(other));
        } finally {
            MusicEngine.stop();
        }
    }
}
