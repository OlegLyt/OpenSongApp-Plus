package com.garethevans.church.opensongtablet.music;

import android.content.Context;
import android.os.SystemClock;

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
    @Test public void preparationIsBoundedCancellableAndDoesNotConsumeFirstPlay() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Object row = new Object();
        Object other = new Object();
        MusicEngine.stop();
        try {
            MusicEngine.prepare(row, context, false);
            assertFalse("Local output needs no preparation", MusicEngine.isPreparing(row));

            MusicEngine.prepare(row, context, true);
            assertTrue(MusicEngine.isPreparing(row));
            assertFalse(MusicEngine.isPlaying(row));
            assertFalse(MusicEngine.hasStarted(row));
            MusicEngine.stop(other);
            assertTrue("Another view cannot cancel preparation", MusicEngine.isPreparing(row));
            MusicEngine.stop(row);
            assertFalse("Dismissal cancels preparation", MusicEngine.isPreparing(row));

            MusicEngine.prepare(row, context, true);
            assertTrue(MusicEngine.isPreparing(row));
            long deadline = SystemClock.elapsedRealtime() + 8000;
            while (MusicEngine.isPreparing(row) && SystemClock.elapsedRealtime() < deadline) {
                SystemClock.sleep(20);
            }
            assertFalse("Idle preparation must expire", MusicEngine.isPreparing(row));
            assertFalse(MusicEngine.isPlaying(row));

            MusicSequence loop = new MusicSequence.Builder(60, 4, 4)
                    .marker(0, 0).marker(2 * MusicSequence.PPQ, 1)
                    .note(0, "g", 60, 90, 0, MusicSequence.PPQ)
                    .build(4 * MusicSequence.PPQ, true);
            LinkedBlockingQueue<Integer> slots = new LinkedBlockingQueue<>();
            MusicEngine.prepare(row, context, true);
            assertTrue(MusicEngine.isPreparing(row));
            assertTrue("First toggle starts music", MusicEngine.play(row, context, loop, null,
                    slots::offer, true));
            assertFalse(MusicEngine.isPreparing(row));
            assertEquals("Playback begins at the first marker", Integer.valueOf(0),
                    slots.poll(30, TimeUnit.SECONDS));
            assertTrue(MusicEngine.hasStarted(row));
            MusicEngine.prepare(other, context, true);
            assertTrue("Preparation cannot interrupt audio", MusicEngine.isPlaying(row));
            assertFalse(MusicEngine.isPreparing(other));
            assertFalse("Second toggle stops music", MusicEngine.play(row, context, loop, null,
                    slots::offer, true));
            assertFalse(MusicEngine.isPlaying(row));

            MusicEngine.prepare(other, context, true);
            assertTrue(MusicEngine.isPreparing(other));
            MusicEngine.stop();
            assertFalse("Global stop cancels preparation", MusicEngine.isPreparing(other));
        } finally {
            MusicEngine.stop();
        }
    }
}
