package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.music.AccPlan;
import com.garethevans.church.opensongtablet.music.MusicEngine;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccPersistenceInstrumentedTest {
    private static final String TAG = "AccPlaybackTest";
    private static long heap() {
        Runtime vm = Runtime.getRuntime();
        return vm.totalMemory() - vm.freeMemory();
    }

    @Test public void reopensSelfContainedXmlAndPlaysFromTheSharedClock() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file = File.createTempFile("acc-test-", ".xml", context.getCacheDir());
        String universal = ";ACC1: all 4/4 @8 P/1 L M L H L M L";
        String piano = ";ACC1: piano.L 4/4 @1 bass/1\n;ACC1: piano.R 4/4 @8 R L M L H L M L";
        String mixed = ";ACC1: guitar 4/4 @8 5 3 (1,2) D! - TU X R";
        String text = universal + "\n" + piano + "\n[V1]\n.Am\n Тихо човен пливе\n"
                + mixed + "\n.Am\n Приспів\n;Звичайний коментар";
        AtomicReference<String> xml = new AtomicReference<>();
        AtomicReference<AccPlan> chosen = new AtomicReference<>();
        Object owner = new Object();
        try (BoundedMainActivity activity = BoundedMainActivity.launch()) {
            activity.onActivity(main -> {
                Song song = new Song();
                song.setTitle("Перевірка Am");
                song.setKey("Am");
                song.setTimesig("4/4");
                song.setTempo("100");
                song.setPreferredInstrument("p");
                song.setLyrics(text);
                xml.set(main.getProcessSong().getXML(song));
            });
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(xml.get().getBytes(StandardCharsets.UTF_8));
            }
            activity.onActivity(main -> {
                Song copy = new Song();
                copy.setFilename(file.getName());
                Song song = main.getLoadSong().readFileAsXML(copy, "", Uri.fromFile(file), "UTF-8");
                String reopened = song.getLyrics().replace("\r", "");
                assertEquals("p", song.getPreferredInstrument());
                assertEquals(piano, GuitarStrum.prepareLyrics(reopened, "p").getDefaultPattern());
                assertEquals(universal, GuitarStrum.prepareLyrics(reopened, "g").getDefaultPattern());
                assertTrue(reopened.contains(mixed));
                assertTrue(reopened.contains("Звичайний коментар"));
                song.setDetectedChordFormat(1);
                long before = heap(), start = SystemClock.elapsedRealtimeNanos();
                for (String id : new String[]{"g","u","m","b","B","c","p"}) {
                    String source = GuitarStrum.prepareLyrics(reopened, id).getDefaultPattern();
                    AccPlan plan = AccViews.preview(main, song, source, "Am", id);
                    assertNotNull(id, plan);
                    assertTrue(id, plan.playable());
                    assertEquals(id, plan.instrument);
                    assertEquals(id, 8, plan.positions.length);
                    if (id.equals("p")) {
                        assertEquals(8, plan.sequence.notes.size());
                        assertEquals(1, plan.attacks(2).length);
                        assertEquals(2, plan.activePitches(2).length);
                        chosen.set(plan);
                    }
                }
                Log.i(TAG, "Seven Am plans, microseconds=" + (SystemClock.elapsedRealtimeNanos() - start) / 1000
                        + " Java heap before=" + before + " after=" + heap());
                song.setCapo("2");
                AccPlan nativePiano = AccViews.preview(main, song, universal, "Bm", "p");
                AccPlan shapePiano = AccViews.preview(main, song, universal, "˄Am", "p");
                AccPlan shapeGuitar = AccViews.preview(main, song, universal, "˄Am", "g");
                AccPlan unshifted = AccViews.preview(main, song, universal, "Am", "g");
                for (int i = 0; i < 8; i++) {
                    assertArrayEquals(nativePiano.attacks(i), shapePiano.attacks(i));
                    assertEquals(unshifted.attacks(i)[0] + 2, shapeGuitar.attacks(i)[0]);
                }
            });
            CountDownLatch first = new CountDownLatch(1);
            AtomicLong delay = new AtomicLong(-1);
            long start = SystemClock.elapsedRealtime();
            assertTrue(MusicEngine.play(owner, context, chosen.get().sequence, null, slot -> {
                if (slot >= 0 && delay.compareAndSet(-1, SystemClock.elapsedRealtime() - start)) first.countDown();
            }, true));
            assertTrue("First actual marker", first.await(30, TimeUnit.SECONDS));
            Log.i(TAG, "Piano play to first marker ms=" + delay.get() + " Java heap=" + heap());
            MusicEngine.stop(owner);
            assertFalse(MusicEngine.isPlaying(owner));
        } finally {
            MusicEngine.stop(owner);
            assertTrue(file.delete() || !file.exists());
        }
    }
}
