package com.garethevans.church.opensongtablet.music;

import com.garethevans.church.opensongtablet.chords.FrettedVoicings;
import com.garethevans.church.opensongtablet.chords.GuitarVoicings;
import com.garethevans.church.opensongtablet.chords.PianoVoicings;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class AccArrangerTest {
    private static final String SIX = "D:bass/4 - D U - U:alt D U";
    private static final String EIGHT = "P/1 L M L H L M L";
    private static final String[] ID = {"g", "u", "m", "b", "B", "c", "p"};
    private static final int[][] AM = {{-1,0,2,2,1,0}, {2,0,0,0}, {2,2,3,5}, {2,2,1,2},
            {-1,2,2,1,2}, {2,2,1,2}, {57,60,64}};

    private static AccPlan am(int i, String body) {
        AccPattern pattern = AccPattern.parse(";ACC1: all 4/4 @8 " + body);
        assertNotNull(pattern);
        AccPlan plan = AccArranger.arrange(pattern, ID[i], "Am", AM[i], 100, 0);
        assertTrue(ID[i] + " " + plan.warning, plan.playable());
        assertEquals(52920, plan.sequence.frames);
        assertEquals(4, plan.sequence.numerator);
        assertEquals(4, plan.sequence.denominator);
        return plan;
    }

    @Test public void eightPicksResolveCourseIdentityEvenWhenPitchesCoincide() {
        int[][] expected = {
                {45,57,60,57,64,57,60,57}, {69,60,64,60,69,60,64,60},
                {57,64,72,64,81,64,72,64}, {52,57,60,57,64,57,60,57}
        };
        for (int i = 0; i < 6; i++) {
            AccPlan plan = am(i, EIGHT);
            assertEquals(8, plan.events.size());
            assertEquals(i == 2 ? 16 : 8, plan.sequence.notes.size());
            int[] strings = {i == 0 ? 5 : 4,3,2,3,1,3,2,3};
            for (int j = 0; j < strings.length; j++) {
                AccPlan.Event e = plan.events.get(j);
                assertEquals(expected[Math.min(i, 3)][j], e.pitch);
                assertEquals(strings[j], e.string);
                assertEquals(Integer.toString(e.string), plan.symbols[j]);
                assertEquals(j * 480, e.start);
                assertEquals(j, plan.sequence.markerAt(6615L * j));
                MusicSequence.Note note = plan.sequence.notes.get(i == 2 ? j * 2 : j);
                assertEquals(ID[i], note.instrument);
                assertEquals(e.pitch, note.pitch);
                assertEquals(e.start, note.startTick);
                assertEquals(e.duration, note.durationTicks);
                if (i == 2) {
                    MusicSequence.Note pair = plan.sequence.notes.get(j * 2 + 1);
                    assertEquals(note.pitch, pair.pitch);
                    assertTrue(pair.startFrame > note.startFrame);
                }
            }
        }
        AccPlan uke = am(1, EIGHT);
        assertArrayEquals(new int[]{4,1}, uke.activeStrings(4));
        assertArrayEquals(new int[]{69}, uke.activePitches(4));
        assertArrayEquals(new int[]{69}, uke.attacks(4));
        assertArrayEquals(new int[0], uke.activePitches(-1));
    }

    @Test public void sixStrumsUsePhysicalOrderAndDistinguishOpenAndMutedStrings() {
        for (int i = 0; i < 6; i++) {
            AccPlan plan = am(i, SIX);
            int[] pitches = FrettedVoicings.pitches(ID[i], AM[i]);
            assertEquals(pitches.length * 6, plan.events.size());
            assertArrayEquals(new String[]{"D","-","D","U","-","U","D","U"}, plan.symbols);
            assertArrayEquals(plan.activeStrings(0), plan.activeStrings(1));
            assertEquals(0, plan.attacks(4).length);
            assertTrue(plan.activeStrings(4).length > 0);
            for (int j = 0; j < pitches.length; j++) {
                assertEquals(pitches[j], plan.events.get(j).pitch);
                assertEquals(pitches[pitches.length - 1 - j], plan.events.get(2 * pitches.length + j).pitch);
            }
        }
    }

    @Test public void sixPianoAttacksMatchAllFourteenStartsAndWrittenRests() {
        AccPlan piano = am(6, SIX);
        assertEquals(14, piano.events.size());
        assertEquals(14, piano.sequence.notes.size());
        int[][] notes = {{45}, {}, {57,60,64}, {57,60,64}, {}, {52}, {57,60,64}, {57,60,64}};
        for (int i = 0; i < notes.length; i++) assertArrayEquals(notes[i], piano.attacks(i));
        assertArrayEquals(new int[]{45}, piano.activePitches(1));
        assertEquals(0, piano.activePitches(4).length);
        for (int i = 0; i < 14; i++) {
            AccPlan.Event event = piano.events.get(i);
            MusicSequence.Note note = piano.sequence.notes.get(i);
            assertEquals(i == 0 ? 960 : 480, event.duration);
            assertEquals(event.start, note.startTick);
            assertEquals(event.duration, note.durationTicks);
            assertEquals(event.pitch, note.pitch);
            assertEquals(event.pitch < 57 ? 1 : 2, event.hand);
            assertEquals(event.hand, note.track);
        }
    }

    @Test public void heldPianoBassAndIndependentHandsUseTheSameClock() {
        AccPlan piano = am(6, EIGHT);
        AccPattern separate = AccPattern.parse(";ACC1: piano.L 4/4 @1 bass/1\n"
                + ";ACC1: piano.R 4/4 @8 R L M L H L M L");
        AccPlan other = AccArranger.arrange(separate, "p", "Am", AM[6], 100, 0);
        assertEquals(8, piano.events.size());
        assertEquals(8, other.positions.length);
        assertEquals(52920, piano.sequence.notes.get(0).durationFrames);
        assertEquals(3840, piano.events.get(0).duration);
        int[] keys = {45,57,60,57,64,57,60,57};
        for (int i = 0; i < keys.length; i++) {
            assertArrayEquals(new int[]{keys[i]}, piano.attacks(i));
            assertEquals(45, piano.activePitches(i)[0]);
            assertArrayEquals(piano.activePitches(i), other.activePitches(i));
            assertArrayEquals(piano.attacks(i), other.attacks(i));
        }
        assertArrayEquals(new int[]{45,60}, piano.activePitches(2));
    }

    @Test public void mixedGesturePreservesPinchAccentSkippedStrokeAndDamping() {
        AccPlan mixed = am(0, "5 3 (1,2) D! - TU X R");
        assertArrayEquals(new int[]{1,2}, mixed.activeStrings(2));
        assertEquals(mixed.sequence.notes.get(2).startFrame, mixed.sequence.notes.get(3).startFrame);
        assertTrue(mixed.events.get(4).accent);
        assertTrue(mixed.events.get(4).velocity > mixed.events.get(3).velocity);
        assertArrayEquals(new int[]{5,4,3,2,1}, mixed.activeStrings(4));
        assertArrayEquals(new int[]{1,2,3}, mixed.activeStrings(5));
        assertTrue(mixed.sequence.notes.get(mixed.sequence.notes.size() - 1).isPercussion());
        assertEquals(0, mixed.activeStrings(6).length);
        assertEquals(0, mixed.activePitches(7).length);
        AccPlan restricted = am(0, "D(1,3,5) U(3,5,1) 5/2 cut BD TU X R");
        assertArrayEquals(new int[]{5,3,1}, restricted.activeStrings(0));
        assertArrayEquals(new int[]{1,3,5}, restricted.activeStrings(1));
        assertArrayEquals(new int[0], restricted.activeStrings(3));
        assertArrayEquals(new int[]{5,4}, restricted.activeStrings(4));
    }

    @Test public void impossibleRequestsHaveExplicitOutcomesAndDoNotRewriteThePlan() {
        String source = ";ACC1: guitar 4/4 @4 6 3 2 1";
        AccPattern exact = AccPattern.parse(source);
        AccPlan error = AccArranger.arrange(exact, "g", "Am", AM[0], 100, 0);
        assertFalse(error.playable());
        assertEquals("string", error.warning);
        assertEquals(source, error.pattern.source);
        AccPlan replacement = am(0, "6 - 3 - 2 - 1 -");
        assertEquals("substitute", replacement.warning);
        assertArrayEquals(new int[]{5}, replacement.activeStrings(0));
        AccPlan onPiano = AccArranger.arrange(AccPattern.parse(";ACC1: all 4/4 @4 D D X R"),
                "p", "Am", AM[6], 80, 0);
        assertFalse(onPiano.playable());
        assertEquals("technique", onPiano.warning);
        assertTrue(onPiano.events.isEmpty());
    }

    @Test public void voicesFollowBassInversionAlterationAndTransposeOnce() {
        AccPattern part = AccPattern.parse(";ACC1: all 4/4 @4 bass alt deg3 root");
        AccPlan inversion = AccArranger.arrange(part, "p", "Am", new int[]{60,64,69}, 120, 0);
        assertArrayEquals(new int[]{48}, inversion.attacks(0));
        assertArrayEquals(new int[]{52}, inversion.attacks(1));
        assertArrayEquals(new int[]{60}, inversion.attacks(2));
        assertArrayEquals(new int[]{69}, inversion.attacks(3));
        AccPlan slash = AccArranger.arrange(part, "p", "Am/E", new int[]{52,57,60}, 120, 0);
        assertArrayEquals(new int[]{40}, slash.attacks(0));
        assertArrayEquals(new int[]{45}, slash.attacks(1));
        AccPlan capo = AccArranger.arrange(part, "g", "Am", AM[0], 120, 2);
        assertArrayEquals(new int[]{47}, capo.attacks(0));
        assertArrayEquals(new int[]{54}, capo.attacks(1));
        assertArrayEquals(new int[]{62}, capo.attacks(2));
        AccPlan euro = AccArranger.arrange(part, "p", "B", new int[]{58,62,65}, 120, 0, 2);
        assertArrayEquals(new int[]{58}, euro.attacks(3));
        AccPlan octave = am(6, "oct/4 - (C4,E4) R (A3,C4,E4) - R cut");
        assertArrayEquals(new int[]{45,57}, octave.activePitches(1));
        assertArrayEquals(new int[]{60,64}, octave.activePitches(2));
    }

    @Test public void numericSixNineExtensionDoesNotRequestSlashBass() {
        List<int[]> shapes = GuitarVoicings.variants("A6/9", null);
        assertFalse(shapes.isEmpty());
        int mask = 0;
        for (int pitch : FrettedVoicings.pitches("g", shapes.get(0))) mask |= 1 << (pitch % 12);
        assertEquals((1<<9)|(1<<1)|(1<<4)|(1<<6)|(1<<11), mask);
        int[] keys = PianoVoicings.variants(1, "A6/9", null).get(0);
        AccPlan piano = AccArranger.arrange(AccPattern.parse(";ACC1: all 4/4 @4 bass root deg3 deg9"),
                "p", "A6/9", keys, 120, 0);
        assertArrayEquals(new int[]{45}, piano.attacks(0));
        assertArrayEquals(new int[]{61}, piano.attacks(2));
        assertArrayEquals(new int[]{71}, piano.attacks(3));
    }

    @Test public void silentBeatsStillAdvanceAndStaccatoEndsBeforeNextAttack() {
        AccPlan bass = AccArranger.arrange(AccPattern.parse(";ACC1: piano.L 4/4 @1 bass"),
                "p", "Am", AM[6], 100, 0);
        assertArrayEquals(new int[]{0,960,1920,2880}, bass.positions);
        assertArrayEquals(new int[]{45}, bass.activePitches(3));
        AccPlan shortNote = am(6, "L/16 R M/16 R H/16 R R R");
        assertArrayEquals(new int[]{57}, shortNote.activePitches(0));
        assertEquals(240, shortNote.positions[1]);
        assertEquals(0, shortNote.activePitches(1).length);
        assertEquals(1, shortNote.sequence.markerAt(3308));
        AccPlan carry = am(0, "- D - - U - D -");
        MusicSequence.Note last = carry.sequence.notes.get(carry.sequence.notes.size() - 1);
        assertEquals(carry.sequence.frames + 6615, last.startFrame + last.durationFrames);
    }

    @Test public void arpeggiosUsePitchOrderAndTripletsFillTheBar() {
        AccPlan ascending = am(1, "arpUp/4 - arpDown/4 - R R R R");
        assertEquals(8, ascending.events.size());
        int[] expected = {60,64,69,69,69,69,64,60};
        for (int i = 0; i < 8; i++) {
            assertEquals(expected[i], ascending.events.get(i).pitch);
            assertEquals(i * 240, ascending.events.get(i).start);
        }
        AccPattern pattern = AccPattern.parse(";ACC1: piano 6/8 @8 tri(L,M,H) arpUp/4 - L/8.v76 - x2");
        AccPlan score = AccArranger.arrange(pattern, "p", "Am", AM[6], 137, 0);
        assertEquals(14, score.events.size());
        for (int i = 0; i < 6; i++) {
            assertEquals(320 * i, score.events.get(i).start);
            assertEquals(320, score.events.get(i).duration);
        }
        assertEquals(720, score.events.get(6).duration);
        assertEquals(76, score.events.get(6).velocity);
        assertEquals(2880, score.events.get(7).start);
        int release = Arrays.binarySearch(score.positions, 2640);
        assertTrue(release >= 0);
        assertEquals(0, score.activePitches(release).length);
        assertEquals(Math.round(6 * 60.0 * 22050 / 137 * 1_000_000), score.sequence.cycleStart(1_000_000));
        assertEquals(0, score.sequence.markerAt(score.sequence.cycleStart(1_000_000)));
        assertTrue(score.sequence.loop);
        assertFalse(score.sequence.once().loop);
        assertEquals(-1, score.sequence.once().markerAt(score.sequence.frames));
    }
}
