package com.garethevans.church.opensongtablet.songprocessing;

import com.garethevans.church.opensongtablet.music.AccArranger;
import com.garethevans.church.opensongtablet.music.AccPattern;
import com.garethevans.church.opensongtablet.music.AccPlan;
import com.garethevans.church.opensongtablet.music.MusicSequence;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class AccScoreTest {
    private static final String EIGHT = "all 4/4 @8 P/1 L M L H L M L";

    private static List<AccScore.Line> score(String text, String key, int capacity) {
        AccPattern pattern = AccPattern.parse(";ACC1: " + text);
        assertNotNull(pattern);
        AccPlan plan = AccArranger.arrange(pattern, "p", "Am", new int[]{57, 60, 64}, 100, 0);
        assertTrue(plan.playable());
        List<AccScore.Line> lines = AccScore.lines(plan, key, capacity);
        int printedAttacks = 0;
        int expected = 0;
        for (AccScore.Line line : lines) {
            assertEquals(expected, line.start);
            assertTrue(line.abc.contains("%%score { RH | LH }"));
            assertTrue(line.abc.contains("V:RH clef=treble\nV:LH clef=bass"));
            int[] position = {0, line.start, line.start};
            for (AccScore.Mark mark : line.marks) {
                assertEquals(position[mark.hand], mark.start);
                assertTrue(mark.end > mark.start);
                position[mark.hand] = mark.end;
                for (AccPlan.Event event : mark.notes) {
                    if (event.start == mark.start) printedAttacks++;
                    boolean found = false;
                    for (MusicSequence.Note n : plan.sequence.notes) {
                        if (n.pitch == event.pitch && n.track == mark.hand && n.startTick == event.start
                                && n.durationTicks == event.duration && n.startTick <= mark.start
                                && n.startTick + n.durationTicks >= mark.end) found = true;
                    }
                    assertTrue("Glyph has no corresponding MIDI event", found);
                }
            }
            assertEquals(line.end, position[1]);
            assertEquals(line.end, position[2]);
            expected = line.end;
        }
        assertEquals(plan.sequence.notes.size(), printedAttacks);
        assertEquals(pattern.ticks, expected);
        return lines;
    }

    private static String notes(AccScore.Line line) {
        return line.abc.substring(line.abc.indexOf("[V:RH]")).replaceAll("!class=acc[0-9]+!", "");
    }

    @Test public void sixHasFourSimultaneousTriadsAndTwoBassAttacks() {
        AccScore.Line line = score("all 4/4 @8 D:bass/4 - D U - U:alt D U", "Am", 8).get(0);
        assertEquals("[V:RH] z2 [A,CE][A,CE] z2 [A,CE][A,CE] |]\n"
                + "[V:LH] A,,2 z2 zE, z2 |]\n", notes(line));
        assertEquals(3840, line.end);
        assertEquals(8, line.count.length);
    }

    @Test public void eightSustainsOneA2WhileTheOtherHandChanges() {
        String dual = "piano.L 4/4 @8 bass/1 - - - - - - -\n;ACC1: piano.R 4/4 @8 R L M L H L M L";
        AccScore.Line line = score(EIGHT, "Am", 8).get(0);
        assertEquals("[V:RH] zA, CA, EA, CA, |]\n[V:LH] A,,8 |]\n", notes(line));
        assertEquals(line.abc, score(dual, "Am", 8).get(0).abc);
        assertEquals(3840, line.marks.get(8).notes.get(0).duration);
        assertEquals(45, line.marks.get(8).notes.get(0).pitch);
    }

    @Test public void ornamentsTupletsAndSilencesKeepTheirOwnTiming() {
        String abc = notes(score("all 4/4 @8 tri(L,-,H) D! U arpUp/4 - C4/8. -", "Am", 16).get(0));
        assertTrue(abc.contains("(3:2:3A,zE !accent![A,CE][A,CE] (3:2:3A,CE C3/2z/2"));
        assertTrue(abc.contains("[V:LH] z2 z2 z2 z2"));
        String held = notes(score("all 4/4 @8 P/1 L tri(L,M,H) H L M L", "Am", 16).get(0));
        assertTrue(held.contains("[V:LH] A,,8"));
        String altered = notes(score("piano.R 4/4 @8 (A3,C4,E4)/4. B3 D4 - (D4,F#4)/4 - F4 R", "G", 12).get(0));
        assertTrue(altered.contains("[A,-C-E-]"));
        assertTrue(altered.contains("[DF]2 =Fz"));
        assertTrue(notes(score("piano 6/8 @8 C#4 D4 C4! G3 Bb3 F4", "F", 8).get(0))
                .contains("_D=D!accent!C"));
    }

    @Test public void wrapsOnBeatWithoutExtraBarOrBassAttack() {
        List<AccScore.Line> lines = score(EIGHT + " x2", "Am", 4);
        assertEquals(4, lines.size());
        assertEquals(1920, lines.get(0).end);
        assertTrue(notes(lines.get(0)).endsWith("[V:LH] A,,4-\n"));
        assertTrue(notes(lines.get(1)).endsWith("[V:LH] A,,4 |\n"));
        assertTrue(notes(lines.get(3)).endsWith("[V:LH] A,,4 |]\n"));
    }

    @Test public void keysAreAllowlistedBeforePassingToAbcjs() {
        String untrusted = "Am\nQ:1/4=120\nK:D\n</script>";
        AccScore.Line line = score(EIGHT, untrusted, 8).get(0);
        assertTrue(line.abc.contains("\nK:C\n"));
        assertFalse(line.abc.contains("script"));
        assertFalse(line.abc.contains("Q:"));
    }
}
