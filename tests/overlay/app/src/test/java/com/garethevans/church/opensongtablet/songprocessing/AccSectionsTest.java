package com.garethevans.church.opensongtablet.songprocessing;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class AccSectionsTest {
    private static final String ALL = ";ACC1: all 4/4 @8 P/1 L M L H L M L";
    private static final String GUITAR = ";ACC1: guitar 4/4 @8 D - D U - U D U";
    private static final String PIANO = ";ACC1: piano.L 4/4 @1 bass/1\n"
            + ";ACC1: piano.R 4/4 @8 R L M L H L M L";
    private static final String OFF = ";ACC1: all OFF";

    @Test public void threeIdenticalChordsCanCarryDifferentLocalRules() {
        String source = GUITAR + "\n[V1]\n" + ALL + "\n.Am\n One\n"
                + OFF + "\n.Am\n Two\n;ACC1: all GLOBAL\n.Am\n Three";
        String rendered = GuitarStrum.prepareLyrics(source, "g").getLyrics();
        assertEquals("[V1]\n" + ALL + "\n.Am\n One\n" + OFF + "\n.Am\n Two\n"
                + GUITAR + "\n.Am\n Three", rendered);
        assertTrue(GuitarStrum.prepareLyrics(source, "p").getLyrics().endsWith(OFF + "\n.Am\n Three"));
        assertEquals(rendered, GuitarStrum.prepareLyrics(source, "g").getLyrics());
    }

    @Test public void exactlyOneInstrumentVariantPerScopeRegardlessOfRowOrder() {
        String source = PIANO + "\n" + ALL + "\n" + GUITAR
                + "\n[V1]\n" + ALL + "\n;ACC1: guitar OFF\n.Am\n Verse"
                + "\n;ACC1: guitar GLOBAL\n" + PIANO + "\n" + OFF + "\n.Am\n End";
        GuitarStrum.PreparedLyrics guitar = GuitarStrum.prepareLyrics(source, "g");
        assertEquals(GUITAR, guitar.getDefaultPattern());
        assertEquals("[V1]\n" + OFF + "\n.Am\n Verse\n" + GUITAR + "\n.Am\n End",
                guitar.getLyrics());
        GuitarStrum.PreparedLyrics piano = GuitarStrum.prepareLyrics(source, "p");
        assertEquals(PIANO, piano.getDefaultPattern());
        assertEquals("[V1]\n" + ALL + "\n.Am\n Verse\n" + PIANO + "\n.Am\n End",
                piano.getLyrics());
        for (String id : new String[]{"u", "m", "b", "B", "c"}) {
            GuitarStrum.PreparedLyrics remaining = GuitarStrum.prepareLyrics(source, id);
            assertEquals(id, ALL, remaining.getDefaultPattern());
            assertEquals(id, "[V1]\n" + ALL + "\n.Am\n Verse\n" + OFF + "\n.Am\n End",
                    remaining.getLyrics());
        }
    }

    @Test public void banjoVariantsHaveDistinctIdsAndMissingFragmentFallsBackToSection() {
        String source = ";ACC1: banjo5 OFF\n;ACC1: banjo4 4/4 @4 D U X U\n" + ALL
                + "\n[B]\n" + ALL + "\n.Am\n One\n;ACC1: banjo4 OFF\n.Am\n Two"
                + "\n" + GUITAR + "\n.Am\n Three";
        GuitarStrum.PreparedLyrics banjo4 = GuitarStrum.prepareLyrics(source, "b");
        assertEquals(";ACC1: banjo4 4/4 @4 D U X U", banjo4.getDefaultPattern());
        assertEquals(OFF, GuitarStrum.prepareLyrics(source, "B").getDefaultPattern());
        assertTrue(banjo4.getLyrics().endsWith(OFF + "\n.Am\n Two\n" + ALL + "\n.Am\n Three"));
    }

    @Test public void bothHandsTravelTogetherAcrossPageBreaksAndRepeats() {
        List<String> physical = Arrays.asList("[V1]\n.Am\n One", "[C]\n" + PIANO + "\n.C\n Two",
                "[]\n.G\n Three", "[ ]\n.D\n Four", "[V2]\n.Dm\n Five");
        List<String> annotated = GuitarStrum.annotateSections(physical, ALL);
        assertEquals("[V1]\n" + ALL + "\n.Am\n One", annotated.get(0));
        assertEquals(physical.get(1), annotated.get(1));
        assertEquals("[]\n" + PIANO + "\n.G\n Three", annotated.get(2));
        assertEquals("[ ]\n" + PIANO + "\n.D\n Four", annotated.get(3));
        assertEquals("[V2]\n" + ALL + "\n.Dm\n Five", annotated.get(4));
        for (int page : new int[]{1, 4, 2, 3, 1}) {
            String[] lines = annotated.get(page).split("\n");
            assertEquals(page == 4 ? ALL : PIANO, GuitarStrum.cue(lines, 1));
        }
    }

    @Test public void malformedAndUnrelatedMetadataRemainOrdinaryOpenSongLines() {
        String text = "[V1]\n;ACC1: piano 4/4 @8 ??\n;ACC2: all 4/4 @4 D U D U\n"
                + ";STRUM: D U\n;#:X:1\\nK:C\\n[CDE]|\n;e |--0-3-|\n;MIDI 0x90\n.Am\n Words";
        GuitarStrum.PreparedLyrics result = GuitarStrum.prepareLyrics(text, "p");
        assertFalse(result.hasMarkers());
        assertEquals(text, result.getLyrics());
    }

    @Test public void conflictsNeverPickAnArbitraryHandOrInstrumentVariant() {
        String source = GUITAR + "\n" + ALL + "\n;ACC1: guitar 4/4 @4 X D U D\n[V]\n.Am";
        assertEquals(OFF, GuitarStrum.prepareLyrics(source, "g").getDefaultPattern());
        assertEquals(ALL, GuitarStrum.prepareLyrics(source, "p").getDefaultPattern());
        String conflict = PIANO.replace("piano.R 4/4 @8 R L M L H L M L", "piano.R 3/4 @4 A3 C4 E4");
        assertEquals(OFF, GuitarStrum.prepareLyrics(conflict, "p").getDefaultPattern());
        assertEquals(ALL, GuitarStrum.prepareLyrics(ALL + "\n" + ALL, "p").getDefaultPattern());
    }

    @Test public void insertionBetweenChordAndLyricKeepsAlignmentAndBothHands() {
        String song = "[V]\n.Am    G\n" + GUITAR + "\n" + PIANO + "\n Two   words\n;Comment";
        GuitarStrum.PreparedLyrics rendered = GuitarStrum.prepareLyrics(song, "p");
        assertEquals("[V]\n" + PIANO + "\n.Am    G\n Two   words\n;Comment", rendered.getLyrics());
        assertEquals(rendered.getLyrics(), GuitarStrum.annotateSections(
                Arrays.asList(rendered.getLyrics()), OFF).get(0));
    }
}
