package com.garethevans.church.opensongtablet.songprocessing;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class GuitarStrumTest {
    @Test public void recognizesVersionedActionsAndKeepsOldMarkersAsOrdinaryComments() {
        assertEquals(";ACC1: all 4/4 @8 D - D U - U D U", GuitarStrum.canonicalLine(";ACC1: all 4/4 @8 D - D U - U D U"));
        assertArrayEquals(new String[]{"↓","–","↓","↑","–","↑","↓","↑"}, GuitarStrum.symbols("D - D U - U D U"));
        assertNull(GuitarStrum.canonicalLine(";STRUM: D - D U - U D U"));
        assertEquals(";ACC1: all 5/4 @4 B D! U! X -", GuitarStrum.canonicalLine(";ACC1: all 5/4 @4 B D! U! X -"));
        assertEquals(";ACC1: all OFF", GuitarStrum.canonicalLine(";ACC1: all OFF"));
    }

    @Test public void supportsDirectionalPartialStrokesAndLegacyBassAliases() {
        String notation = "B B! BD BU TD TU BD! BU! TD! TU!";
        assertEquals(";ACC1: all 5/4 @8 " + notation,
                GuitarStrum.canonicalLine(";ACC1: all 5/4 @8 " + notation));
        String[] tokens = GuitarStrum.tokens(notation);
        assertArrayEquals(notation.split(" "), tokens);
        assertArrayEquals(new String[]{"B", "B́", "B↓", "B↑", "T↓", "T↑",
                        "B↓́", "B↑́", "T↓́", "T↑́"},
                GuitarStrum.symbols(notation));
        for (int i = 0; i < tokens.length; i++) {
            boolean bass = i == 0 || i == 1 || i == 2 || i == 3 || i == 6 || i == 7;
            boolean treble = !bass;
            boolean up = i == 3 || i == 5 || i == 7 || i == 9;
            boolean accent = i == 1 || i >= 6;
            assertEquals(tokens[i] + " bass group", bass, GuitarStrum.isBass(tokens[i]));
            assertEquals(tokens[i] + " treble group", treble, GuitarStrum.isTreble(tokens[i]));
            assertEquals(tokens[i] + " direction", up, GuitarStrum.isUp(tokens[i]));
            assertEquals(tokens[i] + " accent", accent, GuitarStrum.isAccented(tokens[i]));
        }
        assertNull(GuitarStrum.canonicalLine(";ACC1: all 4/4 @2 D BD!! U"));
        assertNull(GuitarStrum.canonicalLine(";ACC1: all 4/4 @2 DB"));
        assertNull(GuitarStrum.canonicalLine(";ACC1: all OFF BU"));
        assertTrue(GuitarStrum.isUp("U"));
        assertTrue(GuitarStrum.isAccented("D!"));
        assertFalse(GuitarStrum.isBass("D"));
        assertFalse(GuitarStrum.isTreble("U"));

        String raw = ";ACC1: all 4/4 @4 B BU TD! TU\n[V1]\n.Am\n Words";
        GuitarStrum.PreparedLyrics prepared = GuitarStrum.prepareLyrics(raw);
        assertEquals(";ACC1: all 4/4 @4 B BU TD! TU", prepared.getDefaultPattern());
        assertEquals("[V1]\n.Am\n Words", prepared.getLyrics());
    }

    @Test public void ordinaryCommentsAndMalformedPatternsAreNotConsumed() {
        assertNull(GuitarStrum.canonicalLine(";Ordinary musician comment"));
        assertNull(GuitarStrum.canonicalLine(";MIDI 0x90"));
        assertNull(GuitarStrum.canonicalLine(";e |-0---1---"));
        assertNull(GuitarStrum.canonicalLine(";ACC1: all 4/4 @2 D EXTRA U"));
        assertNull(GuitarStrum.canonicalLine(";ACC1:"));
        assertNull(GuitarStrum.canonicalLine(";ACC1: all OFF D"));
        assertNull(GuitarStrum.canonicalLine(";STRUMMER: D U"));
        assertNull(GuitarStrum.canonicalLine(" .D U"));
    }

    @Test public void preparesSourceWithoutBreakingChordLyricAlignment() {
        String raw = ";ACC1: all 4/4 @2 D U\n[V1]\n.Am\n;ACC1: all 4/4 @2 D X\n Lyrics\n;ordinary comment";
        GuitarStrum.PreparedLyrics prepared = GuitarStrum.prepareLyrics(raw);
        assertTrue(prepared.hasMarkers());
        assertEquals(";ACC1: all 4/4 @2 D U", prepared.getDefaultPattern());
        assertEquals("[V1]\n;ACC1: all 4/4 @2 D X\n.Am\n Lyrics\n;ordinary comment", prepared.getLyrics());
        String legacy = "[V1]\n.Am\n Words\n;ordinary comment";
        prepared = GuitarStrum.prepareLyrics(legacy);
        assertFalse(prepared.hasMarkers());
        assertEquals(legacy, prepared.getLyrics());
    }

    @Test public void annotatesEachIndependentSectionWithItsEffectivePattern() {
        List<String> sections = Arrays.asList("[V1]\n Verse", "[C]\n;ACC1: all 4/4 @2 U X\n Chorus",
                "[]\n Continued chorus", "[V2]\n Verse two\n;ACC1: all OFF\n Silent bridge", "[]\n Continued silence");
        List<String> result = GuitarStrum.annotateSections(sections, ";ACC1: all 4/4 @2 D U");
        assertEquals("[V1]\n;ACC1: all 4/4 @2 D U\n Verse", result.get(0));
        assertEquals(sections.get(1), result.get(1));
        assertEquals("[]\n;ACC1: all 4/4 @2 U X\n Continued chorus", result.get(2));
        assertEquals("[V2]\n;ACC1: all 4/4 @2 D U\n Verse two\n;ACC1: all OFF\n Silent bridge", result.get(3));
        assertEquals("[]\n;ACC1: all OFF\n Continued silence", result.get(4));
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

    @Test public void determinesMetricBeatGroupsFromSlotsAndMeter() {
        assertEquals(2, GuitarStrum.beatGroupSize("B - BD TU - U D U", "4/4"));
        assertEquals(4, GuitarStrum.beatGroupSize(
                "B BU TD TU D U D U B BU TD TU D U D U", "4/4"));
        assertEquals(3, GuitarStrum.beatGroupSize("B D U B D U B D U", "3/4"));
        assertEquals(2, GuitarStrum.beatGroupSize("B U D X D U", "3/4"));
        assertEquals(1, GuitarStrum.beatGroupSize("D U X", "4/4"));
        assertEquals(2, GuitarStrum.beatGroupSize("B - BD TU - U D U", "invalid"));
        assertArrayEquals(new String[]{"1", "e", "&", "a", "2", "e", "&", "a",
                        "3", "e", "&", "a", "4", "e", "&", "a"},
                GuitarStrum.countLabels("B BU TD TU D U D U B BU TD TU D U D U", "4/4"));
    }

}
