package com.garethevans.church.opensongtablet.songprocessing;

import com.garethevans.church.opensongtablet.music.AccPattern;
import com.garethevans.church.opensongtablet.music.AccPattern.Step;

import org.junit.Test;
import static com.garethevans.church.opensongtablet.songprocessing.AccPlacement.*;
import static org.junit.Assert.*;

public class AccEditorTest {
    private static final String GUITAR = ";ACC1: guitar 4/4 @8 5 3 (1,2) D! - TU X R";
    private static final String PIANO = ";ACC1: piano.L 4/4 @4 bass/1 - - -\n;ACC1: piano.R 4/4 @8 R L M L H L M L";
    private static final String SONG_TEXT = "[V1]\n.Am  G\n One\n.Dm\n Two\n[C]\n.Am\n Chorus";

    @Test public void templatesContainAllSevenTargetsAndStayPortable() {
        assertEquals(23, AccTemplates.BUILTIN.length);
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (String s : AccTemplates.BUILTIN) {
            AccTemplates.Item item = new AccTemplates.Item("Власна", s);
            AccPlacement p = new AccPlacement(SONG_TEXT, 1, false);
            String saved = p.apply(SONG, item.source).lyrics;
            String id = AccPattern.parse(s).instrument;
            ids.add(id);
            assertEquals(s, new AccPlacement(saved, 0, false).existing(SONG, id));
        }
        assertEquals(8, ids.size());
    }

    @Test public void scopeAndPairingPreserveLyricsCommentsAndOtherInstruments() {
        String intro = ";notes\n;e |---|\n;#:X:1\n" + GUITAR + "\n";
        String body = SONG_TEXT.replace("[V1]", "[V1]\n;comment\n" + AccTemplates.SIX);
        String raw = intro + body;
        AccPlacement p = new AccPlacement(raw, raw.indexOf("Two"), false);
        assertEquals(FRAGMENT, p.scope);
        assertEquals("Dm", p.chord(FRAGMENT));
        assertEquals("Am", p.chord(SECTION));
        assertEquals("Am", p.chord(SONG));
        assertEquals(intro + body.replace(".Dm", PIANO + "\n.Dm"), p.apply(FRAGMENT, PIANO).lyrics);
        assertEquals(intro + body.replace(AccTemplates.SIX, AccTemplates.EIGHT),
                p.apply(SECTION, AccTemplates.EIGHT).lyrics);
        assertEquals(raw.replace(GUITAR, ";ACC1: guitar OFF"), p.apply(SONG, ";ACC1: guitar OFF").lyrics);
        assertEquals(PIANO + "\n" + raw, p.apply(SONG, PIANO).lyrics);
    }

    @Test public void replacingOneHandUpdatesOnlyTheMatchingPair() {
        String raw = "[V1]\n" + PIANO + "\n" + GUITAR + "\n.Am\n Lyrics";
        AccPlacement p = new AccPlacement(raw, raw.indexOf("piano.R"), false);
        assertEquals(SECTION, p.scope);
        assertEquals("p", p.currentId);
        assertEquals(PIANO, p.existing(SECTION, "p"));
        assertEquals(raw.replace(PIANO, ";ACC1: piano OFF"), p.apply(SECTION, ";ACC1: piano OFF").lyrics);
        assertEquals(raw, p.apply(SECTION, PIANO).lyrics);
        assertNull(p.apply(FRAGMENT, PIANO));
        assertNull(p.apply(SECTION, ";ACC1: piano OFF\nother text"));
    }

    @Test public void duplicateConflictsAndHeaderAtEnd() {
        String raw = AccTemplates.SIX + "\n;note\n" + AccTemplates.EIGHT + "\n[V1]";
        AccPlacement p = new AccPlacement(raw, raw.length(), false);
        assertNull(p.existing(SONG, "all"));
        assertNull(p.apply(SONG, ";ACC1: all OFF"));
        assertEquals(raw + "\n;ACC1: all GLOBAL", p.apply(SECTION, ";ACC1: all GLOBAL").lyrics);
    }

    @Test public void chordProUsesHashMarkersAndKeepsInlineLyrics() {
        String raw = "{c:note}\n#ACC1: all OFF\n{soc}\n[Am]One\n[Dm]Two\n{eoc}";
        AccPlacement p = new AccPlacement(raw, raw.indexOf("Two"), true);
        assertEquals("Dm", p.chord(FRAGMENT));
        assertEquals("Am", p.chord(SECTION));
        assertEquals(raw.replace("#ACC1: all OFF", AccTemplates.EIGHT.replace(';', '#')),
                p.apply(SONG, AccTemplates.EIGHT).lyrics);
        assertEquals(raw.replace("[Am]", PIANO.replace(';', '#') + "\n[Am]"), p.apply(SECTION, PIANO).lyrics);
        assertEquals(raw.replace("[Dm]", "#ACC1: all OFF\n[Dm]"), p.apply(FRAGMENT, ";ACC1: all OFF").lyrics);
    }

    @Test public void voicesAreIndependentAcrossDifferentSubdivisions() {
        AccGrid right = new AccGrid(AccPattern.parse(PIANO), 2);
        assertEquals(8, right.voice.unit);
        assertEquals(PIANO.replace("R L M", "R L (C4,E4)"), right.change(2, "(C4,E4)"));
        AccGrid left = new AccGrid(AccPattern.parse(PIANO), 1);
        assertEquals(4, left.voice.unit);
        assertEquals(PIANO.replace("bass/1", "oct/1"), left.change(0, "oct/1"));
        assertNull(left.paste(0, right.copy(0, 2)));
        assertEquals(AccPattern.parse(PIANO).ticks, AccPattern.parse(right.triplet(0)).ticks);
        assertEquals("D(1,2)", AccGrid.toggle("D(1)", "2"));
        assertEquals("A3", AccGrid.toggle("(A3,C4)", "C4"));
        assertEquals("(A3,C4)", AccGrid.toggle("A3", "C4"));
        assertEquals("-", AccGrid.toggle("A3", "A3"));
    }

    @Test public void completeTripletAndRepetitionsAreRetainedWhenEditingOneStep() {
        String raw = ";ACC1: guitar 2/4 @8 tri(5v95,3,(1,2)) U D x2";
        AccGrid g = new AccGrid(AccPattern.parse(raw), 0);
        Step s = g.voice.steps.get(0);
        String modified = g.change(0, AccGrid.edit(s, s.action, true, "/8.", AccGrid.explicitVelocity(s)));
        AccPattern p = AccPattern.parse(modified);
        assertNotNull(p);
        assertEquals("5!/8.v95", p.steps.get(0).token);
        assertEquals("5v95", p.steps.get(5).token);
        assertEquals("/8.", AccGrid.duration(p.steps.get(0)));
        assertEquals(2, p.bars);
        assertEquals(10, p.steps.size());
        assertNull(g.triplet(0));
        assertNull(g.paste(9, g.copy(0, 1)));
        assertEquals("(1,2)", AccPattern.parse(g.paste(7, g.copy(2, 2))).steps.get(7).action);
    }

    @Test public void emptyGridsHaveExactTimingAndNewPianoStartsWithTwoHands() {
        String empty = AccGrid.empty("p", "6/8", 16, 4);
        AccPattern p = AccPattern.parse(empty);
        assertEquals(4, p.bars);
        assertEquals(96, p.steps.size());
        assertEquals(1, p.steps.get(0).hand);
        assertEquals(2, p.steps.get(1).hand);
        assertNull(AccGrid.empty("all", "7/8", 4, 1));
        assertNull(AccGrid.empty("g", "4/4", 64, 16));
        AccGrid g = new AccGrid(AccPattern.parse(AccTemplates.EIGHT.replace("all", "piano")), 0);
        AccPattern split = AccPattern.parse(g.splitHands());
        assertNotNull(split);
        assertEquals("P/1", split.steps.get(0).token);
        assertEquals("L", split.steps.get(3).token);
    }
}
