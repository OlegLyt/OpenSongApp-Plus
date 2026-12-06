package com.garethevans.church.opensongtablet.chords;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class FrettedVoicingsTest {
    private static final String[] INSTRUMENTS={"u","m","b","B","c"};
    private static int mask(int[] pitches) {
        int mask=0;
        for(int p:pitches) mask|=1<<(p%12);
        return mask;
    }
    @Test public void alternateShapesUseCorrectNotesAndBass() {
        for(String instrument:INSTRUMENTS) {
            for(String chord:new String[]{"Am","C","C/E","C7","Cm7","Cdim","Caug","Csus4"}) {
                List<int[]> shapes=FrettedVoicings.variants(1,instrument,chord,null);
                assertTrue(instrument+" "+chord,shapes.size()>1);
                Set<String> unique=new HashSet<>();
                int expected=mask(PianoVoicings.variants(1,chord,null).get(0));
                for(int[] shape:shapes) {
                    assertTrue(unique.add(Arrays.toString(shape)));
                    assertEquals("B".equals(instrument)?5:4,shape.length);
                    int[] pitches=FrettedVoicings.pitches(instrument,shape);
                    assertEquals(expected,mask(pitches));
                    if("C/E".equals(chord)) {
                        int low=127;for(int pitch:pitches)low=Math.min(low,pitch);
                        assertEquals(4,low%12);
                    }
                    if("B".equals(instrument))assertTrue(shape[0]<=0);
                }
            }
        }
    }
    @Test public void reentrantTuningAndMandolinCourses() {
        assertArrayEquals(new int[]{67,60,64,69},FrettedVoicings.pitches("u",new int[]{0,0,0,0}));
        assertArrayEquals(new int[]{67,50,55,59,62},FrettedVoicings.pitches("B",new int[]{0,0,0,0,0}));
        assertArrayEquals(new int[]{55,62,69,76},FrettedVoicings.pitches("m",new int[]{0,0,0,0}));
        assertArrayEquals(new String[]{"E","A","D","G","B","e"},FrettedVoicings.openLabels("g"));
    }
    @Test public void unsupportedChordUsesValidCustomFingering() {
        List<int[]> shapes=FrettedVoicings.variants(1,"u","Cunsupported","0003_0_u_C");
        assertFalse(shapes.isEmpty());
        assertArrayEquals(new int[]{0,0,0,3},shapes.get(0));
    }
}
