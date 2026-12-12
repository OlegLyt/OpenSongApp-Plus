package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.screensetup.StrumDisplayPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GuitarStrumInstrumentedTest {
    private static final String[] KEYS = {"plusStrumMode", "plusStrumSizeSp", "plusStrumColor",
            "plusStrumLastMode", "filterSections", "filterShow", "filterText", "displayChords", "displayLyrics"};
    private static final String DEFAULT = ";STRUM: D - D U - U D U";
    private static final String CHORUS = ";STRUM: D U X U D U X U";

    private static void collectStrums(View root, List<View> strums) {
        if (GuitarStrumView.TAG.equals(root.getTag())) strums.add(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) collectStrums(group.getChildAt(i), strums);
        }
    }

    private static String collectText(View root) {
        if (root instanceof TextView) return ((TextView) root).getText().toString() + "\n";
        StringBuilder result = new StringBuilder();
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) result.append(collectText(group.getChildAt(i)));
        }
        return result.toString();
    }

    private static TextView matchingText(View root, String expected) {
        if (root instanceof TextView && expected.contentEquals(((TextView) root).getText())) return (TextView) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = matchingText(group.getChildAt(i), expected);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String collectText(List<View> roots) {
        StringBuilder result = new StringBuilder();
        for (View root : roots) result.append(collectText(root));
        return result.toString();
    }

    private static List<View> findStrums(List<View> roots) {
        List<View> strums = new ArrayList<>();
        for (View root : roots) collectStrums(root, strums);
        return strums;
    }

    private static Song song(String lyrics, String presentationOrder) {
        Song song = new Song();
        song.setTitle("Strum test");
        song.setLyrics(lyrics);
        song.setKey("Am");
        song.setTimesig("4/4");
        song.setPresentationorder(presentationOrder);
        return song;
    }

    @Test public void productionRenderingHonorsModesSectionOrderFilteringAndSource() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            scenario.onActivity(activity -> {
                String originalMode = activity.getMode();
                boolean useOrder = activity.getPresenterSettings().getUsePresentationOrder();
                try {
                    activity.setMode(activity.modePerformanceString());
                    assertTrue(raw.edit().remove("plusStrumMode").remove("plusStrumSizeSp")
                            .remove("plusStrumColor").putBoolean("displayChords", true)
                            .putBoolean("displayLyrics", true).putBoolean("filterSections", false).commit());
                    assertEquals("compact", StrumDisplayPreferences.getMode(activity));
                    assertEquals(24, StrumDisplayPreferences.getSizeSp(activity));
                    assertEquals(0xff123456, StrumDisplayPreferences.getColor(activity, 0xff123456));

                    ProcessSong processor = activity.getProcessSong();
                    processor.updateProcessingPreferences();
                    activity.getPresenterSettings().setUsePresentationOrder(true);
                    String lyrics = DEFAULT + "\n[V1]\n;Remember ordinary comment\n.Am\n Verse one\n" +
                            "[C]\n" + CHORUS + "\n.C\n Chorus words\n[V2]\n.Am\n Verse two";
                    Song song = song(lyrics, "C V1 V2 C");
                    List<View> views = processor.setSongInLayout(song, false, false);
                    List<View> strums = findStrums(views);
                    assertEquals("Show a pattern at the first rendered section and only on changes", 3, strums.size());
                    assertTrue(collectText(strums.get(0)).contains("×"));
                    assertTrue(collectText(strums.get(1)).contains("↓"));
                    assertFalse(collectText(strums.get(1)).contains("×"));
                    assertTrue(collectText(strums.get(2)).contains("×"));
                    String text = collectText(views);
                    assertTrue(text.contains("Remember ordinary comment"));
                    assertTrue(text.contains("Verse two"));
                    assertFalse(text.contains("STRUM:"));
                    assertEquals("Rendering must never rewrite song text", lyrics, song.getLyrics());

                    assertTrue(raw.edit().putString("plusStrumMode", "full").putInt("plusStrumSizeSp", 30)
                            .putInt("plusStrumColor", 0xff556677).commit());
                    processor.updateProcessingPreferences();
                    assertEquals(30, StrumDisplayPreferences.getSizeSp(activity));
                    assertEquals(0xff556677, StrumDisplayPreferences.getColor(activity, 0xff123456));
                    views = processor.setSongInLayout(song, false, false);
                    strums = findStrums(views);
                    assertEquals(3, strums.size());
                    assertTrue("Full mode must display metric count", collectText(strums.get(1)).contains("1"));
                    assertTrue(collectText(strums.get(1)).contains("4"));
                    TextView down = matchingText(strums.get(1), "↓");
                    assertNotNull("Full mode includes an individual stroke glyph", down);
                    assertEquals(0xff556677, down.getCurrentTextColor());
                    assertEquals(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 30,
                            activity.getResources().getDisplayMetrics()), down.getTextSize(), 1f);
                    views = processor.setSongInLayout(song, false, true);
                    assertTrue("Audience screen must not display strum cues", findStrums(views).isEmpty());
                    assertFalse(collectText(views).contains("STRUM:"));


                    assertTrue(raw.edit().putString("plusStrumMode", "off").commit());
                    processor.updateProcessingPreferences();
                    views = processor.setSongInLayout(song, false, false);
                    assertTrue(findStrums(views).isEmpty());
                    assertTrue(collectText(views).contains("Remember ordinary comment"));
                    assertFalse(collectText(views).contains("STRUM:"));
                    assertEquals(lyrics, song.getLyrics());

                    // The first physical section is excluded. Its local override must never
                    // leak to the visible section; global pattern remains available there.
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    assertTrue(raw.edit().putString("plusStrumMode", "compact")
                            .putBoolean("filterSections", true).putBoolean("filterShow", false)
                            .putString("filterText", "hidden").commit());
                    processor.updateProcessingPreferences();
                    String filteredLyrics = DEFAULT + "\n[*hidden: Test]\n" + CHORUS +
                            "\n.Am\n Hidden words\n[V1]\n.Am\n Visible words\n;STRUM: OFF\n.C\n Last words";
                    Song filtered = song(filteredLyrics, "");
                    views = processor.setSongInLayout(filtered, false, false);
                    strums = findStrums(views);
                    assertEquals(1, strums.size());
                    assertFalse(collectText(strums.get(0)).contains("×"));
                    assertFalse(collectText(views).contains("Hidden words"));
                    assertTrue(collectText(views).contains("Visible words"));
                    assertTrue(collectText(views).contains("Last words"));
                    assertEquals(filteredLyrics, filtered.getLyrics());

                    // The editor may switch between OpenSong and ChordPro; markers
                    // must survive the same conversion as ordinary comments.
                    String source = DEFAULT + "\n[V1]\n Ordinary words\n;STRUM: B D! U!\n More words\n;Extra comment";
                    ConvertChoPro converter = activity.getConvertChoPro();
                    String chordPro = converter.fromOpenSongToChordPro(source);
                    String roundTrip = converter.convertChoProToOpenSong(new Song(), chordPro).getLyrics();
                    List<String> roundTripMarkers = new ArrayList<>();
                    for (String line : roundTrip.split("\n")) {
                        String marker = GuitarStrum.canonicalLine(line);
                        if (marker != null) roundTripMarkers.add(marker);
                    }
                    assertEquals(2, roundTripMarkers.size());
                    assertEquals(DEFAULT, roundTripMarkers.get(0));
                    assertEquals(";STRUM: B D! U!", roundTripMarkers.get(1));
                    assertEquals("D - D U - U D U", GuitarStrum.prepareLyrics(roundTrip).getDefaultPattern());
                    assertTrue(roundTrip.contains("Extra comment"));
                } finally {
                    activity.setMode(originalMode);
                    activity.getPresenterSettings().setUsePresentationOrder(useOrder);
                }
            });
        } finally {
            SharedPreferences.Editor restore = raw.edit();
            for (String key : KEYS) {
                Object old = snapshot.get(key);
                if (old instanceof String) restore.putString(key, (String) old);
                else if (old instanceof Boolean) restore.putBoolean(key, (Boolean) old);
                else if (old instanceof Integer) restore.putInt(key, (Integer) old);
                else restore.remove(key);
            }
            assertTrue(restore.commit());
        }
    }
}
