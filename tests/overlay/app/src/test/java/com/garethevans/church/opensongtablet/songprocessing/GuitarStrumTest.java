package com.garethevans.church.opensongtablet.songprocessing;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class GuitarStrumTest {
    @Test public void recognizesExplicitMarkersAndCanonicalizesStrokeAliases() {
        assertEquals(";STRUM: D - D U - U D U", GuitarStrum.canonicalLine(";STRUM: D - D U - U D U"));
        assertEquals(";STRUM: D - D U - U D U", GuitarStrum.canonicalLine(";STRUM: ↓ – ↓ ↑ – ↑ ↓ ↑"));
        assertEquals(";STRUM: B D! U! X -", GuitarStrum.canonicalLine(";STRUM: B D! U! × -"));
        assertEquals(";STRUM: OFF", GuitarStrum.canonicalLine(";STRUM: OFF"));
    }

    @Test public void ordinaryCommentsAndMalformedPatternsAreNotConsumed() {
        assertNull(GuitarStrum.canonicalLine(";Ordinary musician comment"));
        assertNull(GuitarStrum.canonicalLine(";MIDI 0x90"));
        assertNull(GuitarStrum.canonicalLine(";e |-0---1---"));
        assertNull(GuitarStrum.canonicalLine(";STRUM: D EXTRA U"));
        assertNull(GuitarStrum.canonicalLine(";STRUM:"));
        assertNull(GuitarStrum.canonicalLine(";STRUM: OFF D"));
        assertNull(GuitarStrum.canonicalLine(";STRUMMER: D U"));
        assertNull(GuitarStrum.canonicalLine(" .D U"));
    }

    @Test public void preparesSourceWithoutBreakingChordLyricAlignment() {
        String raw = ";STRUM: D U\n[V1]\n.Am\n;STRUM: ↓ ×\n Lyrics\n;ordinary comment";
        GuitarStrum.PreparedLyrics prepared = GuitarStrum.prepareLyrics(raw);
        assertTrue(prepared.hasMarkers());
        assertEquals("D U", prepared.getDefaultPattern());
        assertEquals("[V1]\n;STRUM: D X\n.Am\n Lyrics\n;ordinary comment", prepared.getLyrics());
        String legacy = "[V1]\n.Am\n Words\n;ordinary comment";
        prepared = GuitarStrum.prepareLyrics(legacy);
        assertFalse(prepared.hasMarkers());
        assertEquals(legacy, prepared.getLyrics());
    }

    @Test public void annotatesEachIndependentSectionWithItsEffectivePattern() {
        List<String> sections = Arrays.asList("[V1]\n Verse", "[C]\n;STRUM: U X\n Chorus",
                "[]\n Continued chorus", "[V2]\n Verse two\n;STRUM: OFF\n Silent bridge", "[]\n Continued silence");
        List<String> result = GuitarStrum.annotateSections(sections, "D U");
        assertEquals("[V1]\n;STRUM: D U\n Verse", result.get(0));
        assertEquals(sections.get(1), result.get(1));
        assertEquals("[]\n;STRUM: U X\n Continued chorus", result.get(2));
        assertEquals("[V2]\n;STRUM: D U\n Verse two\n;STRUM: OFF\n Silent bridge", result.get(3));
        assertEquals("[]\n;STRUM: OFF\n Continued silence", result.get(4));
    }

    @Test public void labelsWrittenMeterAndKeepsPausesInCompactMode() {
        String pattern = "D - D U - U D U";
        assertArrayEquals(new String[]{"1", "&", "2", "&", "3", "&", "4", "&"}, GuitarStrum.countLabels(pattern, "4/4"));
        assertArrayEquals(new String[]{"1", "&", "2", "&", "3", "&"}, GuitarStrum.countLabels("B U D X D U", "3/4"));
        assertArrayEquals(new String[]{"1", "2", "3"}, GuitarStrum.countLabels("D U X", "4/4"));
        assertArrayEquals(new String[]{"B", "↓́", "↑́", "×", "–"}, GuitarStrum.symbols("B D! U! X -"));
        assertEquals("↓ –  ↓ ↑  – ↑  ↓ ↑", GuitarStrum.compact(pattern, "4/4"));
        assertEquals("", GuitarStrum.compact("OFF", "4/4"));
    }

}
