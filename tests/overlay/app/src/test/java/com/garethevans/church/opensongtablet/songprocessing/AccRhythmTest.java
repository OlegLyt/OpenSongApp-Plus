package com.garethevans.church.opensongtablet.songprocessing;

import com.garethevans.church.opensongtablet.music.AccArranger;
import com.garethevans.church.opensongtablet.music.AccPattern;
import com.garethevans.church.opensongtablet.music.AccPlan;

import org.junit.Test;

import static org.junit.Assert.*;

public class AccRhythmTest {
    private static AccRhythm guitar(String body) {
        AccPattern pattern = AccPattern.parse(";ACC1: guitar " + body);
        assertNotNull(pattern);
        AccPlan plan = AccArranger.arrange(pattern, "g", "Am", new int[]{-1,0,2,2,1,0}, 100, 0);
        assertTrue(plan.playable());
        return new AccRhythm(plan);
    }

    @Test public void tripletAndStraightEighthsStayInCompleteBeatGroups() {
        AccRhythm grid = guitar("4/4 @8 5 3 tri(1,2,3) (1,2) D! X R x2");
        assertArrayEquals(new String[]{"1","&","2","trip","let","3","&","4","&",
                        "1","&","2","trip","let","3","&","4","&"}, grid.labels);
        assertEquals(2, grid.rowEnd(0, 4));
        assertEquals(5, grid.rowEnd(2, 4));
        assertEquals(7, grid.rowEnd(0, 8));
        assertEquals(9, grid.rowEnd(5, 4));
        assertEquals("(1,2)", grid.symbols[5]);
        assertEquals("↓\u0301", grid.symbols[6]);
        assertEquals("×", grid.symbols[7]);
        assertEquals("R", grid.symbols[8]);
        for (int capacity = 1; capacity <= 12; capacity++) {
            for (int i = 0; i < grid.tokens.length;) {
                int next = grid.rowEnd(i, capacity);
                assertTrue(next > i && next <= i + capacity);
                if (capacity >= 3 && next < grid.tokens.length) assertTrue(grid.downbeat(next));
                i = next;
            }
        }
    }

    @Test public void accompanimentUsesTheSameArrowsAsSettingsAndResetsTheMeter() {
        String pattern = "D - U X BD BU TD TU D! - U! X BD! BU! TD! TU!";
        AccRhythm grid = guitar("4/4 @16 " + pattern);
        assertArrayEquals(GuitarStrum.symbols(pattern), grid.symbols);
        assertArrayEquals(GuitarStrum.countLabels(pattern, "4/4"), grid.labels);
        assertEquals(8, grid.rowEnd(0, 8));
        assertEquals(16, grid.rowEnd(8, 8));
        AccRhythm waltz = guitar("3/4 @8 5 (1,2) 3 (1,2) 3 (1,2) x2");
        assertArrayEquals(new String[]{"1","&","2","&","3","&","1","&","2","&","3","&"}, waltz.labels);
        assertEquals("↓(3,2)", guitar("2/4 @4 D(3,2) U(2,3)").symbols[0]);
    }
}
