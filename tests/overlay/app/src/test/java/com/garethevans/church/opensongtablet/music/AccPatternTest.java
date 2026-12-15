package com.garethevans.church.opensongtablet.music;

import org.junit.Test;
import static org.junit.Assert.*;

public class AccPatternTest {
    @Test public void explicitLengthsNeverShiftTheFollowingOnset() {
        String s = ";ACC1: guitar 4/4 @8 5!/4.v112 3 (1,2) D(1,2)! - TU X R";
        AccPattern pattern = AccPattern.parse(s);
        assertNotNull(pattern);
        assertEquals(s, pattern.source);
        assertEquals(3840, pattern.ticks);
        assertEquals(1440, pattern.steps.get(0).duration);
        assertEquals(112, pattern.steps.get(0).velocity);
        assertTrue(pattern.steps.get(0).accent);
        assertEquals(480, pattern.steps.get(1).start);
        assertEquals("(1,2)", pattern.steps.get(2).action);
        assertEquals("D(1,2)", pattern.steps.get(3).action);
        assertEquals(120, pattern.steps.get(3).velocity);
        assertEquals("g", pattern.instrument);
    }

    @Test public void repeatsExpandTheWholeBlockAndTripletsUseExactTicks() {
        AccPattern p = AccPattern.parse(";ACC1: all 3/4 @8 tri((L,M),M,H) R R D U bar P L M H M L x2");
        assertNotNull(p);
        assertEquals(4, p.bars);
        assertEquals(11520, p.ticks);
        assertEquals(26, p.steps.size());
        assertEquals(320, p.steps.get(1).start);
        assertEquals(960, p.steps.get(3).start);
        assertEquals(5760, p.steps.get(13).start);
        assertEquals("(L,M)", p.steps.get(13).action);
    }

    @Test public void handsMayUseDifferentUnitsButMustFillTheSameBars() {
        String bass = ";ACC1: piano.L 4/4 @1 bass/1";
        String right = ";ACC1: piano.R 4/4 @8 R L M L H L M L";
        AccPattern p = AccPattern.parse(right + "\r\n" + bass);
        assertNotNull(p);
        assertEquals(9, p.steps.size());
        assertEquals(1, p.steps.get(0).hand);
        assertEquals(2, p.steps.get(1).hand);
        assertEquals(0, p.steps.get(1).start);
        assertEquals(3840, p.steps.get(0).duration);
        assertNull(AccPattern.parse(bass + "\n" + bass));
        assertNull(AccPattern.parse(bass + "\n" + right + " x2"));
        assertNull(AccPattern.parse(bass + "\n;ACC1: piano.R 2/2 @2 L M"));
    }

    @Test public void unknownCommandsAndInvalidDurationsNeverTurnIntoMusic() {
        for (String s : new String[]{";STRUM: D U", ";ACC2: all OFF", ";ACC1: piano.L OFF",
                ";ACC1: fake 4/4 @1 D", ";ACC1: guitar.R 4/4 @1 D", ";ACC1: all OFF D",
                ";ACC1: all 4/3 @4 D D D D", ";ACC1: all 4/4 @8 D U", ";ACC1: all 4/4 @1 D x17",
                ";ACC1: all 4/4 @1 Dv0", ";ACC1: all 4/4 @1 Dv128", ";ACC1: all 4/4 @1 D/0",
                ";ACC1: all 4/4 @1 D bar", ";ACC1: all 4/4 @2 D bar U", ";ACC1: all 4/4 @1 (1,)",
                ";ACC1: all 4/4 @2 tri(L,H)", ";ACC1: all 4/4 @2 tri(A4,?,B4)", ";ACC1: all 4/4 @2 D U/1",
                ";ACC1: all 4/4 @1 deg14", ";ACC1: piano 4/4 @1 (A3,C4,E4)<script>"}) {
            assertFalse(s, AccPattern.validLine(s));
            assertNull(AccPattern.parse(s));
        }
        assertTrue(AccPattern.validLine(";ACC1: guitar OFF"));
        assertTrue(AccPattern.validLine(";ACC1: all GLOBAL"));
        assertNull(AccPattern.parse(";ACC1: all GLOBAL"));
    }

    @Test public void instrumentIdsRoundTripIncludingBothBanjos() {
        for (String id : new String[]{"g","u","m","b","B","c","p","all"}) {
            String marker = AccPattern.PREFIX + AccPattern.name(id) + " 6/8 @8 P L M L H L";
            assertEquals(id, AccPattern.target(marker));
            assertEquals(id, AccPattern.parse(marker).instrument);
        }
    }
}
