package com.garethevans.church.opensongtablet;

import android.content.Context;
import com.garethevans.church.opensongtablet.chords.Transpose;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;
import com.garethevans.church.opensongtablet.preferences.Preferences;
import com.garethevans.church.opensongtablet.songprocessing.ProcessSong;
import com.garethevans.church.opensongtablet.songprocessing.Song;
import com.garethevans.church.opensongtablet.setprocessing.LegacyUkrainianSetLabels;
import com.garethevans.church.opensongtablet.screensetup.CustomDarkThemes;
import org.junit.Before;
import org.junit.Test;
import java.io.StringReader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilderFactory;
import org.xml.sax.InputSource;
import org.w3c.dom.Document;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class JavaUnitTest {
    private Context context;
    private MainActivityInterface main;
    private Preferences preferences;
    private ProcessSong processing;

    @Before public void setUp() {
        context = mock(Context.class, withSettings().extraInterfaces(MainActivityInterface.class));
        main = (MainActivityInterface) context;
        preferences = mock(Preferences.class);
        when(main.getPreferences()).thenReturn(preferences);
        when(preferences.getMyPreferenceBoolean(anyString(), anyBoolean()))
                .thenAnswer(inv -> inv.getArgument(1));
        processing = new ProcessSong(context);
    }

    @Test public void transposeScaleUpAndDown() {
        Transpose transpose = new Transpose(context);
        assertEquals("D", transpose.numberToKey(transpose.transposeNumber(transpose.keyToNumber("C"), "+1", 2)));
        assertEquals("C", transpose.numberToKey(transpose.transposeNumber(transpose.keyToNumber("D"), "-1", 2)));
    }

    @Test public void transposeOctaveKeepsMinorSeventhAndSlash() {
        Transpose transpose = new Transpose(context);
        String chord = "Am7/E";
        String encoded = transpose.keyToNumber(chord);
        assertEquals(encoded, transpose.transposeNumber(encoded, "+1", 12));
        assertEquals(chord, transpose.numberToKey(encoded));
    }

    @Test public void enharmonicPreferencesAreRespected() {
        Transpose transpose = new Transpose(context);
        when(preferences.getMyPreferenceBoolean("prefKey_Bb", true)).thenReturn(true);
        assertEquals("Bb", transpose.numberToKey(transpose.keyToNumber("A#")));
        when(preferences.getMyPreferenceBoolean("prefKey_Bb", true)).thenReturn(false);
        assertEquals("A#", transpose.numberToKey(transpose.keyToNumber("Bb")));
    }

    @Test public void xmlSerializationPreservesUkrainianTitleAndSongFields() throws Exception {
        Song song = new Song();
        song.setUuid("550e8400-e29b-41d4-a716-446655440000");
        song.setLastModified("2026-01-01T00:00:00Z");
        song.setTitle("Тест & <пісня>");
        song.setAuthor("Автор");
        song.setLyrics("[V1]\n.C G\n Слова & музика");
        song.setPresentationorder("V1");
        song.setCapo("5");
        song.setTempo("103");
        song.setTimesig("4/4");
        song.setPreferredInstrument("g");
        song.setKey("C");
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                new InputSource(new StringReader(processing.getXML(song))));
        assertEquals("song", doc.getDocumentElement().getTagName());
        assertEquals(song.getTitle(), value(doc, "title"));
        assertEquals(song.getAuthor(), value(doc, "author"));
        assertEquals(song.getLyrics(), value(doc, "lyrics"));
        assertEquals("5", value(doc, "capo"));
        assertEquals("103", value(doc, "tempo"));
        assertEquals("4/4", value(doc, "time_sig"));
        assertEquals("g", value(doc, "preferred_instrument"));
        assertEquals("C", value(doc, "key"));
        assertEquals("V1", value(doc, "presentation"));
    }

    private static String value(Document d, String tag) {
        return d.getElementsByTagName(tag).item(0).getTextContent();
    }

    @Test public void markedSectionsDoNotConfuseInlineBracketText() {
        assertEquals(Arrays.asList("V1", "C"), processing.getSectionHeadings(
                "§[V1]\n A [word]\n§[C]\n Chorus"));
    }

    private Song sections() {
        Song song = new Song();
        song.setLyrics("[*EN: V1]\n English\n[*UA: V1]\n Українська\n[C]\n Chorus");
        song.setPresoOrderSongHeadings(new ArrayList<>(Arrays.asList("*EN: V1", "*UA: V1", "C")));
        song.setPresoOrderSongSections(new ArrayList<>(Arrays.asList("English", "Українська", "Chorus")));
        return song;
    }

    private void filter(Song song) throws Exception {
        // Test the existing processing step, without creating a second copy of implementation.
        Method method = ProcessSong.class.getDeclaredMethod("checkFilteringForSections", Song.class);
        method.setAccessible(true);
        method.invoke(processing, song);
    }

    @Test public void disabledSectionFilterKeepsEverySection() throws Exception {
        Song song = sections();
        filter(song);
        assertEquals(Arrays.asList("English", "Українська", "Chorus"), song.getPresoOrderSongSections());
    }

    @Test public void hideSelectedSectionKeepsUnmarkedAndOtherSections() throws Exception {
        when(preferences.getMyPreferenceBoolean("filterSections", false)).thenReturn(true);
        when(preferences.getMyPreferenceBoolean("filterShow", false)).thenReturn(false);
        when(preferences.getMyPreferenceString("filterText","")).thenReturn("EN");
        Song song = sections();
        filter(song);
        assertEquals(Arrays.asList("Українська", "Chorus"), song.getPresoOrderSongSections());
    }

    @Test public void showSelectedSectionKeepsUnmarkedButNotOtherMarkedSections() throws Exception {
        when(preferences.getMyPreferenceBoolean("filterSections", false)).thenReturn(true);
        when(preferences.getMyPreferenceBoolean("filterShow", false)).thenReturn(true);
        when(preferences.getMyPreferenceString("filterText","")).thenReturn("UA");
        Song song = sections();
        filter(song);
        assertEquals(Arrays.asList("Українська", "Chorus"), song.getPresoOrderSongSections());
    }

    @Test public void oldUkrainianSetLabelsRemainReadable() {
        assertEquals("**Notes/Example", LegacyUkrainianSetLabels.folder("**Зберегти/Example"));
        assertEquals("../Variations/Example", LegacyUkrainianSetLabels.folder("../Bаріація/Example"));
        assertEquals("**Scripture", LegacyUkrainianSetLabels.folder("**Священний писання"));
        assertEquals("ordinary/Зберегти", LegacyUkrainianSetLabels.folder("ordinary/Зберегти"));
        assertTrue(LegacyUkrainianSetLabels.isLegacyVariationFolder("../Bаріація/Example"));
        assertFalse(LegacyUkrainianSetLabels.isLegacyVariationFolder("Bаріація"));
    }

    @Test public void customDarkThemeValuesAreIndependent() {
        assertTrue(CustomDarkThemes.isCustom("graphiteAmber"));
        assertEquals(-1, CustomDarkThemes.index("dark"));
        assertEquals(3, new HashSet<>(Arrays.asList(
                CustomDarkThemes.value("graphiteAmber", "lyricsChordsColor"),
                CustomDarkThemes.value("midnightCyan", "lyricsChordsColor"),
                CustomDarkThemes.value("charcoalSage", "lyricsChordsColor"))).size());
        for (String id : CustomDarkThemes.IDS)
            for (String key : CustomDarkThemes.keys()) CustomDarkThemes.value(id, key);
    }
}
