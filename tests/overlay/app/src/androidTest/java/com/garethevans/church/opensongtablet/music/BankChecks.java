package com.garethevans.church.opensongtablet.music;

import android.content.res.AssetManager;
import static org.junit.Assert.*;

/** Exercise the packaged assets with the same decoder and bounded cache as the renderer. */
public final class BankChecks {
    private BankChecks() {}

    public static void verify(AssetManager assets) {
        InstrumentBank bank = new InstrumentBank(assets);
        check(bank, "g", 40, 100);
        check(bank, "p", 21, 108);
        check(bank, "b", 40, 100);
        check(bank, "u", 60, 100);
        assertSame(bank.sample("g", 60), bank.sample("m", 60));
        assertSame(bank.sample("g", 60), bank.sample("c", 60));
        assertSame(bank.sample("b", 60), bank.sample("B", 60));
    }

    private static void check(InstrumentBank bank, String id, int low, int high) {
        for (int pitch = low; pitch <= high; pitch++) {
            float[] pcm = bank.sample(id, pitch);
            assertNotNull("Bundled sample " + id + pitch, pcm);
            assertTrue("Sample has audible frames " + id + pitch, pcm.length > 0);
            if ("p".equals(id)) {
                assertTrue("Full piano recording " + pitch, pcm.length >= MusicSequence.RATE * 3);
            }
            float peak = 0f;
            for (float frame : pcm) peak = Math.max(peak, Math.abs(frame));
            assertTrue("Sample is not silent " + id + pitch, peak > 0f);
        }
    }
}
