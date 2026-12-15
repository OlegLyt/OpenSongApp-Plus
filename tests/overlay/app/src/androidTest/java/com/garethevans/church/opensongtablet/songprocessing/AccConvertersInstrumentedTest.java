package com.garethevans.church.opensongtablet.songprocessing;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.garethevans.church.opensongtablet.BoundedMainActivity;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccConvertersInstrumentedTest {
    private static final String ABC = ";#:X:1\\nM:4/4\\nK:C\\n[CDE]{g}A>B|";
    private static final String TAB = ";e |--0--1--|\n;B |--0--1--|";
    private static final String SOURCE = ";ACC1: guitar 4/4 @8 5 3 (1,2) D! - TU X R\n"
            + ";ACC1: all 4/4 @8 P/1 L M L H L M L\n[V1]\n"
            + ";ACC1: piano.L 4/4 @1 bass/1\n;ACC1: piano.R 4/4 @8 R L M L H L M L\n"
            + ".Am   Dm\n Тихо пливе\n;Не зникни\n" + TAB
            + "\n;ACC1: all OFF\n.Am\n Hello\n" + ABC + "\n;ACC1: all GLOBAL\n.Am\n Words";

    private static List<String> markers(String lyrics) {
        List<String> out = new ArrayList<>();
        for (String line : lyrics.split("\n")) {
            if (GuitarStrum.pattern(line) != null) out.add(line);
        }
        return out;
    }

    private static void checkRoundTrip(String restored) {
        assertEquals(markers(SOURCE), markers(restored));
        assertTrue(restored.contains(TAB));
        assertTrue(restored.contains(ABC));
        assertTrue(restored.contains(";Не зникни"));
        assertEquals(markers(SOURCE).get(0), GuitarStrum.prepareLyrics(restored, "g").getDefaultPattern());
        assertEquals(markers(SOURCE).get(1), GuitarStrum.prepareLyrics(restored, "p").getDefaultPattern());
    }

    @Test public void allVariantsSurviveEditorSaveImportAndTextRepair() throws Exception {
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            scenario.onActivity(activity -> {
                ConvertChoPro converter = activity.getConvertChoPro();
                String chordPro = converter.fromOpenSongToChordPro(SOURCE);
                assertEquals(6, markers(SOURCE).size());
                assertTrue(chordPro.startsWith("#ACC1: guitar"));
                assertTrue(chordPro.contains("{eot}\n#ACC1: all OFF"));
                checkRoundTrip(converter.fromChordProToOpenSong(chordPro));
                checkRoundTrip(converter.convertChoProToOpenSong(new Song(), chordPro).getLyrics());
                checkRoundTrip(activity.getConvertTextSong().convertText(SOURCE));
            });
        }
    }
}
