package com.garethevans.church.opensongtablet.songprocessing;

import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.music.AccPattern;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccEditorInstrumentedTest {
    private static TextView find(View v, String label) {
        if (v instanceof TextView && (label == null ? v instanceof EditText :
                label.contentEquals(((TextView) v).getText()) && v.isClickable())) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView child = find(group.getChildAt(i), label);
                if (child != null) return child;
            }
        }
        return null;
    }

    @Test public void androidRecognizesChordProSectionHeadersAndPreservesInlineChords() {
        // Android's ICU and desktop Java disagree about unescaped closing braces.
        for (String header : new String[]{"{soc}", "{start_of_verse: 2}", "# [V1]", "{SOB}"}) {
            String raw = "{title: Test}\n" + header + "\n[Am]One\n[Dm]Two";
            AccPlacement edit = new AccPlacement(raw, raw.indexOf("Two"), true);
            assertEquals(header, "Am", edit.chord(AccPlacement.SECTION));
            assertEquals(header, "Dm", edit.chord(AccPlacement.FRAGMENT));
            AccPlacement.Edit inserted = edit.apply(AccPlacement.SECTION, AccTemplates.EIGHT);
            assertNotNull(header, inserted);
            assertEquals(header, raw.replace("[Am]", AccTemplates.EIGHT.replace(';', '#') + "\n[Am]"),
                    inserted.lyrics);
        }
    }

    @Test public void templateJsonAndEditorRoundTripToIndependentSong() throws Exception {
        AccTemplates.Item original = new AccTemplates.Item("Моя вісімка", AccTemplates.BUILTIN[19]);
        byte[] bytes = AccLibrary.encode(original).getBytes(StandardCharsets.UTF_8);
        AccTemplates.Item restored = AccLibrary.read(new ByteArrayInputStream(bytes));
        assertEquals(original.name, restored.name);
        assertEquals(original.source, restored.source);

        AtomicReference<AccEditor> editor = new AtomicReference<>();
        AtomicReference<AccPlacement.Edit> written = new AtomicReference<>();
        String lyrics = "[V1]\n.Am\n Words";
        try (BoundedMainActivity activity = BoundedMainActivity.launch()) {
            try {
                activity.onActivity(a -> {
                    Song song = new Song();
                    song.setLyrics(lyrics);
                    song.setKey("Am");
                    song.setTimesig("4/4");
                    song.setTempo("100");
                    song.setPreferredInstrument("g");
                    song.setDetectedChordFormat(1);
                    editor.set(new AccEditor(a, a, song, lyrics, 0, null, null, edit -> {
                        written.set(edit);
                        return true;
                    }));
                });
                BoundedMainActivity.assertDescription(R.string.ace_help);
                activity.onActivity(a -> {
                    View dialog = null;
                    for (View window : WindowInspector.getGlobalWindowViews()) {
                        if (find(window, a.getString(R.string.ace_text)) != null) dialog = window;
                    }
                    assertNotNull(dialog);
                    assertTrue(find(dialog, a.getString(R.string.ace_text)).performClick());
                    TextView field = find(dialog, null);
                    assertNotNull(field);
                    field.setText(restored.source);
                    assertTrue(find(dialog, a.getString(R.string.ace_grid)).performClick());
                    assertTrue(find(dialog, a.getString(R.string.ace_right)).performClick());
                    assertTrue(find(dialog, a.getString(R.string.ace_text)).performClick());
                    assertEquals(restored.source, find(dialog, null).getText().toString());
                    assertNull(written.get());
                    assertTrue(find(dialog, a.getString(R.string.ace_apply)).performClick());
                    assertFalse(editor.get().showing());
                });
                assertNotNull(written.get());
                String saved = written.get().lyrics;
                assertEquals(lyrics.replace(".Am", restored.source + "\n.Am"), saved);
                AccPlacement reopened = new AccPlacement(saved, saved.indexOf("piano.R"), false);
                String source = reopened.existing(AccPlacement.SECTION, "p");
                assertEquals(original.source, source);
                assertNotNull(AccPattern.parse(source));
            } finally {
                BoundedMainActivity.onMain(() -> {
                    if (editor.get() != null) editor.get().dismiss();
                    return null;
                });
            }
        }
    }
}
