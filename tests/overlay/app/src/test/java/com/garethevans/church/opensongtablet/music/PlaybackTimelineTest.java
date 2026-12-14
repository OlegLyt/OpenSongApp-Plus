package com.garethevans.church.opensongtablet.music;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PlaybackTimelineTest {
    private static final int LEAD = MusicSequence.RATE * 800 / 1000;

    @Test public void nonBluetoothAudioHasNoAddedDelay() {
        PlaybackTimeline timeline = new PlaybackTimeline(false);
        assertEquals(0, timeline.leadFrames());
        assertEquals(0, timeline.silenceChunk(256));
        assertEquals(0L, timeline.musicFrame(0));
        assertEquals(12345678901L, timeline.musicFrame(12345678901L));
    }

    @Test public void partialWritesConsumeExactlyOneBluetoothLead() {
        PlaybackTimeline timeline = new PlaybackTimeline(true);
        assertEquals(LEAD, timeline.leadFrames());
        int sent = 0;
        while (sent < LEAD) {
            int requested = timeline.silenceChunk(256);
            assertEquals(Math.min(256, LEAD - sent), requested);
            assertEquals("Querying the chunk must not consume it", requested, timeline.silenceChunk(256));
            int accepted = Math.min(113, requested);
            timeline.written(accepted);
            sent += accepted;
        }
        assertEquals(LEAD, sent);
        assertEquals(0, timeline.silenceChunk(256));
        // A full output queue does not mean the listener has heard it yet.
        assertTrue(timeline.musicFrame(0) < 0);
        assertTrue(timeline.musicFrame(LEAD - 1) < 0);
        assertEquals(0L, timeline.musicFrame(LEAD));
        assertEquals(1L, timeline.musicFrame(LEAD + 1));
    }

    @Test public void strumMarkersStayAlignedAtFirstBeatAndAcrossLongRunningLoops() {
        MusicSequence seq = new MusicSequence.Builder(120, 2, 4)
                .marker(0, 0).marker(MusicSequence.PPQ, 1)
                .build(2 * MusicSequence.PPQ, true);
        PlaybackTimeline timeline = new PlaybackTimeline(true);
        timeline.written(timeline.silenceChunk(LEAD));
        assertEquals(-1, seq.markerAt(timeline.musicFrame(LEAD - 1)));
        for (long cycle : new long[]{0, 1, 2, 1_000_000}) {
            long head = LEAD + cycle * seq.frames;
            assertEquals(cycle * seq.frames, timeline.musicFrame(head));
            assertEquals(0, seq.markerAt(timeline.musicFrame(head)));
            assertEquals(0, seq.markerAt(timeline.musicFrame(head + seq.frames / 2 - 1)));
            assertEquals(1, seq.markerAt(timeline.musicFrame(head + seq.frames / 2)));
            assertEquals(1, seq.markerAt(timeline.musicFrame(head + seq.frames - 1)));
            assertEquals(0, timeline.silenceChunk(256));
        }
    }

    @Test public void oneShotKeepsItsFullReleaseAndNewSessionGetsItsOwnLead() {
        MusicSequence chord = MusicSequence.chord("g", new int[]{45, 52, 57, 60, 64}, 20, 1200);
        PlaybackTimeline timeline = new PlaybackTimeline(true);
        timeline.written(timeline.silenceChunk(LEAD));
        assertEquals(chord.frames - 1L, timeline.musicFrame(LEAD + chord.frames - 1L));
        assertEquals(chord.frames, timeline.musicFrame(LEAD + chord.frames));
        assertEquals(0, timeline.silenceChunk(256));
        assertEquals(LEAD, new PlaybackTimeline(true).silenceChunk(LEAD + 1));
    }
}
