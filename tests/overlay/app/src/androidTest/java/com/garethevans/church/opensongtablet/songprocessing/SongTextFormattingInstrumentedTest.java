package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.TransformationMethod;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.garethevans.church.opensongtablet.BoundedMainActivity;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SongTextFormattingInstrumentedTest {
    private static boolean isBold(TextView view) {
        return view.getTypeface().isBold() || view.getPaint().isFakeBoldText();
    }

    private static boolean isItalic(TextView view) {
        return view.getTypeface().isItalic() || view.getPaint().getTextSkewX() != 0f;
    }

    private static boolean isUnderlined(TextView view) {
        return (view.getPaintFlags() & Paint.UNDERLINE_TEXT_FLAG) != 0;
    }

    private static String displayedText(TextView view) {
        TransformationMethod transform = view.getTransformationMethod();
        CharSequence source = view.getText();
        return (transform == null ? source : transform.getTransformation(source, view)).toString();
    }

    @Test public void formattingCombinesStylesWithoutChangingChordNamesOrLyricSource() throws Exception {
        BoundedMainActivity.onMain(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            TextView chords = new TextView(context);
            chords.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
            String chordNames = "Am Bb Cmaj7 F#m7/G#";
            chords.setText(chordNames);
            SongTextFormatting.apply(chords, true, true, false, false);
            assertTrue(isBold(chords));
            assertTrue(isItalic(chords));
            assertFalse(isUnderlined(chords));
            assertEquals(chordNames, displayedText(chords));
            assertEquals(chordNames, chords.getText().toString());

            TextView chorus = new TextView(context);
            chorus.setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL);
            String words = "Нехай лунає пісня";
            SpannableString lyric = new SpannableString(words);
            lyric.setSpan(new ForegroundColorSpan(0xff884422), 0, 5, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            chorus.setText(lyric, TextView.BufferType.SPANNABLE);
            SongTextFormatting.apply(chorus, true, true, true, true);
            assertTrue(isBold(chorus));
            assertTrue(isItalic(chorus));
            assertTrue(isUnderlined(chorus));
            assertEquals("НЕХАЙ ЛУНАЄ ПІСНЯ", displayedText(chorus));
            assertEquals(words, chorus.getText().toString());
            Spanned original = (Spanned) chorus.getText();
            ForegroundColorSpan[] spans = original.getSpans(0, words.length(), ForegroundColorSpan.class);
            assertEquals(1, spans.length);
            assertEquals(0, original.getSpanStart(spans[0]));
            assertEquals(5, original.getSpanEnd(spans[0]));

            TextView presentation = new TextView(context);
            presentation.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            presentation.setText(words);
            SongTextFormatting.apply(presentation, false, true, false, false);
            assertTrue("Italic must not discard an existing presentation bold style", isBold(presentation));
            assertTrue(isItalic(presentation));
            assertEquals(words, displayedText(presentation));
            return null;
        });
    }

    private static TextView line(ProcessSong processor, Song song, String type, String text,
                                 boolean chorus) {
        try {
            Method method = ProcessSong.class.getDeclaredMethod("lineText", Song.class, String.class,
                    String.class, Typeface.class, float.class, int.class, int.class, int.class,
                    boolean.class, boolean.class);
            method.setAccessible(true);
            return (TextView) method.invoke(processor, song, type, text,
                    Typeface.SANS_SERIF, 20f, 0xff223344, 0, 0, false, chorus);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot render production song line", failure);
        }
    }

    private static void assertStyle(TextView view, boolean bold, boolean italic, boolean underline,
                                    String displayed) {
        assertEquals("bold: " + view.getText(), bold, isBold(view));
        assertEquals("italic: " + view.getText(), italic, isItalic(view));
        assertEquals("underline: " + view.getText(), underline, isUnderlined(view));
        assertEquals("displayed text", displayed, displayedText(view));
    }

    @Test public void formattingPreferencesAreIndependentAndRetainLegacyBoldDefaults() throws Exception {
        String[] keys = {"displayBoldChordsHeadings", "displayBoldChords", "displayItalicChords",
                "displayBoldHeadings", "displayItalicHeadings", "displayUnderlineHeadings",
                "displayUppercaseHeadings", "displayBoldChorus", "displayItalicChorus",
                "displayUnderlineChorus", "displayUppercaseChorus"};
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        Map<String, Boolean> old = new HashMap<>();
        for (String key : keys) {
            if (raw.contains(key)) old.put(key, raw.getBoolean(key, false));
        }
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            scenario.onActivity(activity -> {
                SharedPreferences.Editor migrationFixture = raw.edit();
                for (String key : keys) migrationFixture.remove(key);
                migrationFixture.putBoolean("displayBoldChordsHeadings", true);
                migrationFixture.putBoolean("displayBoldChorus", true);
                assertTrue(migrationFixture.commit());

                ProcessSong processor = new ProcessSong(activity);
                processor.updateProcessingPreferences();
                Song song = new Song();
                String lyrics = "[Тест]\n.Am Bb Cmaj7\n Приспів";
                song.setLyrics(lyrics);

                assertStyle(line(processor, song, "chord", ".Am Bb Cmaj7", true),
                        true, false, false, "Am Bb Cmaj7");
                assertStyle(line(processor, song, "heading", "[Тест]", true),
                        true, false, true, "Тест");
                assertStyle(line(processor, song, "lyric", " Приспів", true),
                        true, false, false, "Приспів");

                // Independent chord override wins over legacy combined setting. Chorus
                // settings continue to work with the original bold preference disabled.
                assertTrue(raw.edit().putBoolean("displayBoldChords", false)
                        .putBoolean("displayItalicChords", true)
                        .putBoolean("displayBoldHeadings", true)
                        .putBoolean("displayItalicHeadings", true)
                        .putBoolean("displayUnderlineHeadings", false)
                        .putBoolean("displayUppercaseHeadings", true)
                        .putBoolean("displayBoldChorus", false)
                        .putBoolean("displayItalicChorus", true)
                        .putBoolean("displayUnderlineChorus", true)
                        .putBoolean("displayUppercaseChorus", true).commit());
                processor.updateProcessingPreferences();

                assertStyle(line(processor, song, "chord", ".Am Bb Cmaj7", true),
                        false, true, false, "Am Bb Cmaj7");
                assertStyle(line(processor, song, "capoline", ".F#m7/G#", true),
                        false, true, false, "F#m7/G#");
                assertStyle(line(processor, song, "heading", "[Тест]", true),
                        true, true, false, "ТЕСТ");
                assertStyle(line(processor, song, "lyric", " Приспів", true),
                        false, true, true, "ПРИСПІВ");
                assertStyle(line(processor, song, "lyric", " Куплет", false),
                        false, false, false, "Куплет");
                assertStyle(line(processor, song, "comment", ";Коментар", true),
                        false, false, false, "Коментар");

                assertTrue(raw.edit().putBoolean("displayBoldChorus", true).commit());
                processor.updateProcessingPreferences();
                assertStyle(line(processor, song, "lyric", " Приспів", true),
                        true, true, true, "ПРИСПІВ");
                assertEquals("Display transformations must not rewrite the song", lyrics, song.getLyrics());
            });
        } finally {
            SharedPreferences.Editor restore = raw.edit();
            for (String key : keys) {
                if (old.containsKey(key)) restore.putBoolean(key, old.get(key));
                else restore.remove(key);
            }
            assertTrue(restore.commit());
        }
    }
}
