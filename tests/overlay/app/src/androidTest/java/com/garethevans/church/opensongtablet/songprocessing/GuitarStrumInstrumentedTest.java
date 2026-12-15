package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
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
    private static final String DEFAULT = ";ACC1: all 4/4 @8 D - D U - U D U";
    private static final String CHORUS = ";ACC1: all 4/4 @8 D U X U D U X U";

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

    private static void collectTaggedTextViews(View root, String tag, List<TextView> result) {
        if (root instanceof TextView && tag.equals(root.getTag())) result.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectTaggedTextViews(group.getChildAt(i), tag, result);
            }
        }
    }

    private static List<TextView> taggedTextViews(View root, String tag) {
        List<TextView> result = new ArrayList<>();
        collectTaggedTextViews(root, tag, result);
        return result;
    }

    private static void measureAndLayout(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
    }

    private static int leftWithin(View view, View ancestor) {
        int result = 0;
        while (view != ancestor) {
            result += view.getLeft();
            assertTrue(view.getParent() instanceof View);
            view = (View) view.getParent();
        }
        return result;
    }

    @Test public void rhythmCountToggleKeepsEveryStrokeAndOnlyHidesCounts() throws Exception {
        BoundedMainActivity.onMain(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            String pattern = "D - U X B D! U! D BD BU B! TD TU TD! BU! U";
            for (int size : new int[]{14, 24, 36}) {
                // A narrow physical column forces wrapping even on a large emulator.
                int availableWidth = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                        size * 3f, context.getResources().getDisplayMetrics()))
                        + Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8f,
                        context.getResources().getDisplayMetrics()));
                View compact = GuitarStrumView.create(context, pattern, "4/4", "compact",
                        size, 0xffe7ad36, 0xff202124, availableWidth);
                View full = GuitarStrumView.create(context, pattern, "4/4", "full",
                        size, 0xffe7ad36, 0xff202124, availableWidth);
                assertNotNull(compact);
                assertNotNull(full);
                measureAndLayout(compact, availableWidth);
                measureAndLayout(full, availableWidth);
                List<TextView> compactSymbols = taggedTextViews(compact, GuitarStrumView.SYMBOL_TAG);
                List<TextView> fullSymbols = taggedTextViews(full, GuitarStrumView.SYMBOL_TAG);
                List<TextView> compactCounts = taggedTextViews(compact, GuitarStrumView.LABEL_TAG);
                List<TextView> fullCounts = taggedTextViews(full, GuitarStrumView.LABEL_TAG);
                String[] expectedSymbols = GuitarStrum.symbols(pattern);
                assertEquals(expectedSymbols.length, compactSymbols.size());
                assertEquals(expectedSymbols.length, fullSymbols.size());
                assertEquals(expectedSymbols.length, compactCounts.size());
                assertEquals(expectedSymbols.length, fullCounts.size());
                for (int i = 0; i < expectedSymbols.length; i++) {
                    TextView a = compactSymbols.get(i);
                    TextView b = fullSymbols.get(i);
                    assertEquals(expectedSymbols[i], a.getText().toString());
                    assertEquals(a.getText().toString(), b.getText().toString());
                    assertEquals(a.getTypeface(), b.getTypeface());
                    assertEquals(a.getCurrentTextColor(), b.getCurrentTextColor());
                    assertEquals(a.getTextSize(), b.getTextSize(), 0.01f);
                    assertEquals(a.getGravity(), b.getGravity());
                    assertEquals(a.getMeasuredWidth(), b.getMeasuredWidth());
                    assertEquals(a.getMeasuredHeight(), b.getMeasuredHeight());
                    assertEquals(leftWithin(a, compact), leftWithin(b, full));
                    assertEquals(View.VISIBLE, a.getVisibility());
                    assertEquals(View.VISIBLE, b.getVisibility());
                    assertEquals(View.GONE, compactCounts.get(i).getVisibility());
                    assertEquals(View.VISIBLE, fullCounts.get(i).getVisibility());
                }
                assertEquals(compact.getMeasuredWidth(), full.getMeasuredWidth());
                assertTrue("Only the count rows should increase the height",
                        full.getMeasuredHeight() > compact.getMeasuredHeight());
            }
            return null;
        });
    }

    private static void collectTaggedViews(View root, String tag, List<View> result) {
        if (tag.equals(root.getTag())) result.add(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectTaggedViews(group.getChildAt(i), tag, result);
            }
        }
    }

    private static List<View> taggedViews(View root, String tag) {
        List<View> result = new ArrayList<>();
        collectTaggedViews(root, tag, result);
        return result;
    }

    /** Rasterize a real, laid-out view without its parent's background or transform. */
    private static Bitmap renderView(View view) {
        assertTrue("Rendered view must have nonempty bounds", view.getWidth() > 0 && view.getHeight() > 0);
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }

    private static Bitmap renderBackground(View view) {
        Drawable background = view.getBackground();
        assertNotNull("Expected a beat or count marker background", background);
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Rect previousBounds = new Rect(background.getBounds());
        background.setBounds(0, 0, bitmap.getWidth(), bitmap.getHeight());
        background.draw(new Canvas(bitmap));
        background.setBounds(previousBounds);
        return bitmap;
    }

    private static int backgroundCenterColor(View view) {
        Bitmap bitmap = renderBackground(view);
        try {
            return bitmap.getPixel(bitmap.getWidth() / 2, bitmap.getHeight() / 2);
        } finally {
            bitmap.recycle();
        }
    }

    private static void assertCircularMarker(View label) {
        Bitmap bitmap = renderBackground(label);
        try {
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            assertEquals("Numbered beats must have circular rather than stretched backgrounds", w, h, 1);
            assertTrue("Circle fill must be visible", Color.alpha(bitmap.getPixel(w / 2, h / 2)) > 127);
            assertTrue("Circle must not fill a rectangular corner", Color.alpha(bitmap.getPixel(0, 0)) < 127);
        } finally {
            bitmap.recycle();
        }
    }

    private static int widthOfStrokeRow(Bitmap image, int y) {
        int left = image.getWidth(), right = -1;
        for (int x = 0; x < image.getWidth(); x++) {
            if (Color.alpha(image.getPixel(x, y)) > 127) {
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
        }
        return Math.max(0, right - left + 1);
    }

    private static Rect inkBounds(Bitmap image) {
        int x0 = image.getWidth(), y0 = image.getHeight(), x1 = -1, y1 = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (Color.alpha(image.getPixel(x, y)) > 127) {
                    x0 = Math.min(x0, x);
                    y0 = Math.min(y0, y);
                    x1 = Math.max(x1, x);
                    y1 = Math.max(y1, y);
                }
            }
        }
        assertTrue("Stroke must actually be drawn", x1 >= x0 && y1 >= y0);
        return new Rect(x0, y0, x1 + 1, y1 + 1);
    }

    private static void assertArrowDirection(Bitmap image, Rect ink, boolean up) {
        int topSpan = 0, bottomSpan = 0;
        int mid = ink.centerY();
        for (int y = ink.top; y < mid; y++) topSpan = Math.max(topSpan, widthOfStrokeRow(image, y));
        for (int y = mid; y < ink.bottom; y++) bottomSpan = Math.max(bottomSpan, widthOfStrokeRow(image, y));
        if (up) {
            assertTrue("Upstroke head must be in the upper end of its arrow", topSpan > bottomSpan);
        } else {
            assertTrue("Downstroke head must be in the lower end of its arrow", bottomSpan > topSpan);
        }
    }

    @Test public void backgroundGroupsFollowBeatsAndOnlyNumberedLabelsHaveCircles() throws Exception {
        BoundedMainActivity.onMain(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            // The renderer must group two eighth slots or four sixteenth slots,
            // not color each individual stroke independently of the meter.
            String[] patterns = {
                    "D - D U - U D U",
                    "BD BU TD TU D U D U BD BU TD TU D U D U",
                    "D U D U D U"
            };
            String[] meters = {"4/4", "4/4", "3/4"};
            int[] groupSizes = {2, 4, 2};
            int[] groupsExpected = {4, 4, 3};
            for (int k = 0; k < patterns.length; k++) {
                int size = 24;
                int width = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                        size * 24f, context.getResources().getDisplayMetrics()));
                View full = GuitarStrumView.create(context, patterns[k], meters[k], "full",
                        size, 0xffe7ad36, 0xff202124, width);
                View compact = GuitarStrumView.create(context, patterns[k], meters[k], "compact",
                        size, 0xffe7ad36, 0xff202124, width);
                assertNotNull(full);
                assertNotNull(compact);
                measureAndLayout(full, width);
                measureAndLayout(compact, width);
                List<View> fullGroups = taggedViews(full, GuitarStrumView.BEAT_TAG);
                List<View> compactGroups = taggedViews(compact, GuitarStrumView.BEAT_TAG);
                assertEquals(groupsExpected[k], fullGroups.size());
                assertEquals(fullGroups.size(), compactGroups.size());
                int firstColor = backgroundCenterColor(fullGroups.get(0));
                int secondColor = backgroundCenterColor(fullGroups.get(1));
                assertNotEquals("Adjacent beats must use visibly different fills", firstColor, secondColor);
                for (int beat = 0; beat < fullGroups.size(); beat++) {
                    View group = fullGroups.get(beat), compactGroup = compactGroups.get(beat);
                    int expected = beat % 2 == 0 ? firstColor : secondColor;
                    assertEquals(expected, backgroundCenterColor(group));
                    assertEquals(expected, backgroundCenterColor(compactGroup));
                    assertEquals("Hiding counts must not change beat group width",
                            group.getMeasuredWidth(), compactGroup.getMeasuredWidth());
                    List<TextView> counts = taggedTextViews(group, GuitarStrumView.LABEL_TAG);
                    List<TextView> strokes = taggedTextViews(group, GuitarStrumView.SYMBOL_TAG);
                    List<TextView> hidden = taggedTextViews(compactGroup, GuitarStrumView.LABEL_TAG);
                    assertEquals(groupSizes[k], counts.size());
                    assertEquals(groupSizes[k], strokes.size());
                    assertEquals(groupSizes[k], hidden.size());
                    for (int slot = 0; slot < counts.size(); slot++) {
                        if (slot == 0) {
                            assertEquals(Integer.toString(beat + 1), counts.get(slot).getText().toString());
                            assertCircularMarker(counts.get(slot));
                        } else {
                            assertNull("Subdivision labels must not be circled", counts.get(slot).getBackground());
                        }
                        assertEquals(View.VISIBLE, counts.get(slot).getVisibility());
                        assertEquals(View.GONE, hidden.get(slot).getVisibility());
                    }
                }
            }
            return null;
        });
    }

    @Test public void lowAndHighStringArrowsAreDrawnInTheirOwnHalfWithoutChangingStrokeSlots() throws Exception {
        BoundedMainActivity.onMain(() -> {
            Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
            String pattern = "D U BD BU TD TU B B!";
            int width = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                    36f * 16f, context.getResources().getDisplayMetrics()));
            View full = GuitarStrumView.create(context, pattern, "4/4", "full",
                    36, 0xffe7ad36, 0xff202124, width);
            View compact = GuitarStrumView.create(context, pattern, "4/4", "compact",
                    36, 0xffe7ad36, 0xff202124, width);
            assertNotNull(full);
            assertNotNull(compact);
            measureAndLayout(full, width);
            measureAndLayout(compact, width);
            List<TextView> shown = taggedTextViews(full, GuitarStrumView.SYMBOL_TAG);
            List<TextView> hidden = taggedTextViews(compact, GuitarStrumView.SYMBOL_TAG);
            assertEquals(8, shown.size());
            assertEquals(shown.size(), hidden.size());
            Rect[] inks = new Rect[shown.size()];
            for (int i = 0; i < shown.size(); i++) {
                Bitmap image = renderView(shown.get(i));
                Bitmap compactImage = renderView(hidden.get(i));
                try {
                    assertEquals(shown.get(0).getMeasuredWidth(), shown.get(i).getMeasuredWidth());
                    assertEquals(shown.get(0).getMeasuredHeight(), shown.get(i).getMeasuredHeight());
                    assertEquals("Toggling the count must not alter actual arrow drawing",
                            image.getWidth(), compactImage.getWidth());
                    assertTrue("Full and compact strokes must render identically", image.sameAs(compactImage));
                    inks[i] = inkBounds(image);
                    if (i < 7) assertArrowDirection(image, inks[i], i == 1 || i == 3 || i == 5);
                } finally {
                    image.recycle();
                    compactImage.recycle();
                }
            }
            for (int i : new int[]{2, 3, 4, 5, 6}) {
                assertTrue("A partial stroke must be visibly shorter than a full stroke",
                        inks[i].height() * 4 < inks[0].height() * 3);
            }
            int centerY = shown.get(0).getMeasuredHeight() / 2;
            for (int i : new int[]{2, 3, 6}) {
                assertTrue("Bass-only arrows must occupy the upper half", inks[i].centerY() < centerY);
            }
            for (int i : new int[]{4, 5}) {
                assertTrue("Treble-only arrows must occupy the lower half", inks[i].centerY() > centerY);
            }
            assertEquals("Legacy B must remain the same bass downstroke as BD", inks[2], inks[6]);
            Bitmap bass = renderView(shown.get(2));
            Bitmap legacy = renderView(shown.get(6));
            Bitmap accented = renderView(shown.get(7));
            try {
                assertTrue("Legacy B shares the bass-down arrow drawing", bass.sameAs(legacy));
                assertFalse("Legacy B! retains a visible accent", bass.sameAs(accented));
            } finally {
                bass.recycle();
                legacy.recycle();
                accented.recycle();
            }
            return null;
        });
    }

    private static float effectiveScale(View child, boolean horizontal) {
        float scale = 1f;
        View view = child;
        while (view != null) {
            scale *= horizontal ? view.getScaleX() : view.getScaleY();
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }
        return scale;
    }

    private static LinearLayout column(Context context, LinearLayout parent) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        parent.addView(column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return column;
    }

    private static void restorePreferences(SharedPreferences raw, Map<String, ?> snapshot,
                                           String[] keys) {
        SharedPreferences.Editor restore = raw.edit();
        for (String key : keys) {
            Object old = snapshot.get(key);
            if (old instanceof String) restore.putString(key, (String) old);
            else if (old instanceof Boolean) restore.putBoolean(key, (Boolean) old);
            else if (old instanceof Integer) restore.putInt(key, (Integer) old);
            else if (old instanceof Float) restore.putFloat(key, (Float) old);
            else restore.remove(key);
        }
        assertTrue(restore.commit());
    }

    private static void assertPhysicalStrumSize(View root, List<TextView> previewSymbols,
                                                List<TextView> previewLabels) {
        List<TextView> glyphs = taggedTextViews(root, GuitarStrumView.SYMBOL_TAG);
        List<TextView> labels = taggedTextViews(root, GuitarStrumView.LABEL_TAG);
        assertEquals(previewSymbols.size(), glyphs.size());
        assertEquals(previewLabels.size(), labels.size());
        for (int i = 0; i < glyphs.size(); i++) {
            TextView glyph = glyphs.get(i);
            TextView preview = previewSymbols.get(i);
            assertEquals(preview.getText(), glyph.getText());
            assertEquals(preview.getTextSize(), glyph.getTextSize() * effectiveScale(glyph, true), 0.5f);
            assertEquals(preview.getTextSize(), glyph.getTextSize() * effectiveScale(glyph, false), 0.5f);
            assertEquals("Stroke slot width must also match the preview",
                    preview.getMeasuredWidth(), glyph.getMeasuredWidth() * effectiveScale(glyph, true), 1f);
            assertEquals("Stroke height must also match the preview",
                    preview.getMeasuredHeight(), glyph.getMeasuredHeight() * effectiveScale(glyph, false), 1f);
        }
        for (int i = 0; i < labels.size(); i++) {
            TextView label = labels.get(i);
            assertEquals(previewLabels.get(i).getTextSize(),
                    label.getTextSize() * effectiveScale(label, false), 0.5f);
        }
        List<View> blocks = new ArrayList<>();
        collectStrums(root, blocks);
        assertEquals("The default pattern must remain a single cue", 1, blocks.size());
        View block = blocks.get(0);
        assertTrue("Song cue must reserve independent space", block.getParent() instanceof FixedStrumLayout);
        FixedStrumLayout reserved = (FixedStrumLayout) block.getParent();
        assertTrue("Fixed-size cue must have a nonempty measured footprint",
                block.getMeasuredWidth() > 0 && block.getMeasuredHeight() > 0
                        && reserved.getMeasuredWidth() > 0 && reserved.getMeasuredHeight() > 0);
        assertTrue("Reserved height must not clip or overlap the cue",
                reserved.getMeasuredHeight() * effectiveScale(reserved, false) + 2f
                        >= block.getMeasuredHeight() * effectiveScale(block, false));
        assertTrue("Reserved width must fit the cue",
                reserved.getMeasuredWidth() * effectiveScale(reserved, true) + 2f
                        >= block.getMeasuredWidth() * effectiveScale(block, true));
        if (reserved.getParent() instanceof LinearLayout) {
            LinearLayout section = (LinearLayout) reserved.getParent();
            int index = section.indexOfChild(reserved);
            for (int i = index + 1; i < section.getChildCount(); i++) {
                View next = section.getChildAt(i);
                if (next.getVisibility() == View.VISIBLE) {
                    assertTrue("The following line must not overlap the cue",
                            next.getTop() >= reserved.getBottom());
                    break;
                }
            }
        }
    }

    @Test public void renderedSongKeepsStrumSizeWhenSongScaleChangesRepeatedly() throws Exception {
        String[] keys = {"plusStrumMode", "plusStrumSizeSp", "plusStrumColor", "songAutoScale",
                "fontSize", "fontSizeMax", "fontSizeMin", "songAutoScaleOverrideWidth",
                "songAutoScaleOverrideFull", "displayChords", "displayLyrics", "filterSections"};
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            scenario.onActivity(activity -> {
                String originalMode = activity.getMode();
                boolean useOrder = activity.getPresenterSettings().getUsePresentationOrder();
                try {
                    activity.setMode(activity.modePerformanceString());
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    assertTrue(raw.edit().putString("plusStrumMode", "full")
                            .putInt("plusStrumSizeSp", 24).putInt("plusStrumColor", 0xffe7ad36)
                            .putFloat("fontSizeMax", 50f).putFloat("fontSizeMin", 8f)
                            .putBoolean("songAutoScaleOverrideWidth", false)
                            .putBoolean("songAutoScaleOverrideFull", false)
                            .putBoolean("displayChords", true).putBoolean("displayLyrics", true)
                            .putBoolean("filterSections", false).commit());
                    ProcessSong processor = activity.getProcessSong();
                    float originalDefSize = processor.getDefFontSize();
                    processor.setDefFontSize(16f);
                    processor.setMakingScaledScreenShot(true); // Keep the real activity layout unchanged.
                    try {
                        processor.updateProcessingPreferences();
                        Song song = song(DEFAULT + "\n[V1]\n.Am\n Short lyric\n"
                                + "[V2]\n.C\n Another lyric", "");
                        ArrayList<View> sections = processor.setSongInLayout(song, false, false);
                        ArrayList<Integer> widths = new ArrayList<>();
                        ArrayList<Integer> heights = new ArrayList<>();
                        for (View section : sections) {
                            section.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                            widths.add(section.getMeasuredWidth());
                            heights.add(section.getMeasuredHeight());
                        }
                        RelativeLayout page = new RelativeLayout(activity);
                        LinearLayout songLayout = new LinearLayout(activity);
                        songLayout.setOrientation(LinearLayout.HORIZONTAL);
                        page.addView(songLayout, new RelativeLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        LinearLayout c1 = column(activity, songLayout);
                        LinearLayout c2 = column(activity, songLayout);
                        LinearLayout c3 = column(activity, songLayout);
                        int width = activity.getResources().getDisplayMetrics().widthPixels;
                        int height = activity.getResources().getDisplayMetrics().heightPixels;
                        View preview = GuitarStrumView.create(activity, "D - D U - U D U", "4/4",
                                "full", 24, 0xffe7ad36, 0xff202124);
                        assertNotNull(preview);
                        measureAndLayout(preview, width);
                        List<TextView> previewSymbols = taggedTextViews(preview, GuitarStrumView.SYMBOL_TAG);
                        List<TextView> previewLabels = taggedTextViews(preview, GuitarStrumView.LABEL_TAG);
                        assertEquals(8, previewSymbols.size());
                        assertEquals(8, previewLabels.size());
                        // Reuse the same views. Repeated scale changes must not compound
                        // the compensating transform or leave stale reserved heights.
                        for (float font : new float[]{8f, 24f, 16f, 8f}) {
                            assertTrue(raw.edit().putString("songAutoScale", "N")
                                    .putFloat("fontSize", font).commit());
                            float[] info = processor.addViewsToScreen(song, sections, widths, heights,
                                    page, songLayout, null, width, height, c1, c2, c3, false,
                                    activity.getResources().getDisplayMetrics());
                            assertEquals(1f, info[0], 0.01f);
                            assertEquals("Ordinary song text must retain its requested scale", font / 16f,
                                    info[1], 0.01f);
                            measureAndLayout(page, Math.max(page.getMeasuredWidth(), width));
                            assertPhysicalStrumSize(page, previewSymbols, previewLabels);
                        }
                        // Exercise both automatic fitting modes as well, repeatedly
                        // changing viewport constraints while the cue stays at 24sp.
                        for (String mode : new String[]{"W", "Y", "W"}) {
                            for (int availableWidth : new int[]{width, width / 2}) {
                                int availableHeight = mode.equals("Y") ? height / 2 : height;
                                assertTrue(raw.edit().putString("songAutoScale", mode).commit());
                                float[] info = processor.addViewsToScreen(song, sections, widths, heights,
                                        page, songLayout, null, availableWidth, availableHeight, c1, c2, c3,
                                        false, activity.getResources().getDisplayMetrics());
                                assertTrue(info[0] >= 1 && info[0] <= 3);
                                assertTrue(info[1] > 0f && Float.isFinite(info[1]));
                                measureAndLayout(page, Math.max(page.getMeasuredWidth(), availableWidth));
                                assertPhysicalStrumSize(page, previewSymbols, previewLabels);
                            }
                        }
                    } finally {
                        processor.setMakingScaledScreenShot(false);
                        processor.setDefFontSize(originalDefSize);
                    }
                } finally {
                    activity.setMode(originalMode);
                    activity.getPresenterSettings().setUsePresentationOrder(useOrder);
                }
            });
        } finally {
            restorePreferences(raw, snapshot, keys);
        }
    }

    /**
     * Measure freshly rendered sections through the same unscaled RelativeLayout
     * test pane used by PerformanceFragment. Measuring each direct child alone
     * would miss the MATCH_PARENT chord table's fill-width remeasurement.
     */
    private static final class SongScaleFixture {
        final Song song;
        final ArrayList<View> sections;
        final ArrayList<Integer> widths = new ArrayList<>();
        final ArrayList<Integer> heights = new ArrayList<>();
        final RelativeLayout page;
        final LinearLayout songLayout, c1, c2, c3;

        SongScaleFixture(Context context, ProcessSong processor, String lyrics) {
            song = song(lyrics, "");
            sections = processor.setSongInLayout(song, false, false);
            RelativeLayout testPane = new RelativeLayout(context);
            testPane.setClipChildren(false);
            for (View section : sections) testPane.addView(section);
            testPane.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            testPane.layout(0, 0, testPane.getMeasuredWidth(), testPane.getMeasuredHeight());
            for (View section : sections) {
                widths.add(section.getWidth());
                heights.add(section.getHeight());
            }
            testPane.removeAllViews();

            page = new RelativeLayout(context);
            songLayout = new LinearLayout(context);
            songLayout.setOrientation(LinearLayout.HORIZONTAL);
            page.addView(songLayout, new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            c1 = column(context, songLayout);
            c2 = column(context, songLayout);
            c3 = column(context, songLayout);
        }

        float[] arrange(ProcessSong processor, Context context, int width, int height) {
            float[] result = processor.addViewsToScreen(song, sections, widths, heights,
                    page, songLayout, null, width, height, c1, c2, c3, false,
                    context.getResources().getDisplayMetrics());
            measureAndLayout(page, width);
            return result;
        }
    }

    private static TextView findTextContaining(View view, String text) {
        if (view instanceof TextView && ((TextView) view).getText().toString().contains(text)) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView child = findTextContaining(group.getChildAt(i), text);
                if (child != null) return child;
            }
        }
        return null;
    }

    private static void assertSameLyricScale(View reference, View actual, String description) {
        TextView expectedLyric = findTextContaining(reference, "LyricScaleCheck");
        TextView actualLyric = findTextContaining(actual, "LyricScaleCheck");
        assertNotNull("The unmarked song must contain the scale-check lyric", expectedLyric);
        assertNotNull("The marked song must contain the scale-check lyric", actualLyric);
        assertEquals(description + ": horizontal effective lyric size",
                expectedLyric.getTextSize() * effectiveScale(expectedLyric, true),
                actualLyric.getTextSize() * effectiveScale(actualLyric, true), 0.1f);
        assertEquals(description + ": vertical effective lyric size",
                expectedLyric.getTextSize() * effectiveScale(expectedLyric, false),
                actualLyric.getTextSize() * effectiveScale(actualLyric, false), 0.1f);
    }

    @Test public void fixedCueCannotReduceLyricScaleComparedWithIdenticalUnmarkedSong() throws Exception {
        String[] keys = {"plusStrumMode", "plusStrumSizeSp", "plusStrumColor", "songAutoScale",
                "fontSize", "fontSizeMax", "fontSizeMin", "songAutoScaleOverrideWidth",
                "songAutoScaleOverrideFull", "songAutoScaleColumnMaximise",
                "displayChords", "displayLyrics", "filterSections"};
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences raw = context.getSharedPreferences("CurrentPreferences", Context.MODE_PRIVATE);
        Map<String, ?> snapshot = new HashMap<>(raw.getAll());
        try (BoundedMainActivity scenario = BoundedMainActivity.launch()) {
            scenario.onActivity(activity -> {
                String originalMode = activity.getMode();
                boolean useOrder = activity.getPresenterSettings().getUsePresentationOrder();
                ProcessSong processor = activity.getProcessSong();
                float originalDefSize = processor.getDefFontSize();
                try {
                    activity.setMode(activity.modePerformanceString());
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    // Actual initial measurement font used in performance mode.
                    // At 8sp a 24/36sp rhythm cue can otherwise dominate the width
                    // of the intro and indirectly enlarge the MATCH_PARENT chord table.
                    processor.setDefFontSize(8f);
                    processor.setMakingScaledScreenShot(true);
                    assertTrue(raw.edit().putString("songAutoScale", "W")
                            .putFloat("fontSize", 20f).putFloat("fontSizeMax", 50f)
                            .putFloat("fontSizeMin", 8f)
                            .putBoolean("songAutoScaleOverrideWidth", false)
                            .putBoolean("songAutoScaleOverrideFull", false)
                            .putBoolean("songAutoScaleColumnMaximise", false)
                            .putBoolean("displayChords", true).putBoolean("displayLyrics", true)
                            .putBoolean("filterSections", false).commit());

                    int viewportWidth = activity.getResources().getDisplayMetrics().widthPixels;
                    int viewportHeight = activity.getResources().getDisplayMetrics().heightPixels;
                    for (int size : new int[]{24, 36}) {
                        String pattern = size == 24 ? "D - D U - U D U"
                                : "D - D U - U D U D - D U - U D U";
                        String lyrics = "[Intro]\n.Gm | Gm\n[V1]\n LyricScaleCheck\n"
                                + " The day is bright\n[V2]\n"
                                + (size == 24 ? " A second verse" : " A much longer line that limits the natural lyric width when fitting")
                                + "\n.C\n A final lyric";
                        String marked = ";ACC1: all 4/4 @" + (size == 24 ? "8 " : "16 ") + pattern + "\n" + lyrics;
                        assertTrue(raw.edit().putString("plusStrumMode", "compact")
                                .putInt("plusStrumSizeSp", size).commit());
                        processor.updateProcessingPreferences();
                        SongScaleFixture plain = new SongScaleFixture(activity, processor, lyrics);
                        SongScaleFixture compact = new SongScaleFixture(activity, processor, marked);
                        assertTrue(raw.edit().putString("plusStrumMode", "off").commit());
                        processor.updateProcessingPreferences();
                        SongScaleFixture hidden = new SongScaleFixture(activity, processor, marked);
                        assertTrue(raw.edit().putString("plusStrumMode", "full").commit());
                        processor.updateProcessingPreferences();
                        SongScaleFixture full = new SongScaleFixture(activity, processor, marked);

                        // Deliberately reuse all four rendered section arrays rather
                        // than refreshing them when the viewport changes. This
                        // catches previously inflated MATCH_PARENT measurements
                        // that persisted after a layout had been scaled once.
                        for (String autoScale : new String[]{"W", "N", "Y", "W"}) {
                            assertTrue(raw.edit().putString("songAutoScale", autoScale).commit());
                            for (int width : new int[]{viewportWidth, viewportWidth / 2, viewportWidth}) {
                                // In Y mode use a constrained height to exercise
                                // the underlying text-fit/column-selection algorithm.
                                int height = autoScale.equals("Y") ? viewportHeight / 2 : viewportHeight;
                                float[] reference = plain.arrange(processor, activity, width, height);
                                float[] hiddenInfo = hidden.arrange(processor, activity, width, height);
                                assertEquals("Hidden metadata must not affect text scale", reference[1],
                                        hiddenInfo[1], 0.01f);
                                assertSameLyricScale(plain.page, hidden.page, "Hidden rhythm");
                                List<View> hiddenCues = new ArrayList<>();
                                collectStrums(hidden.page, hiddenCues);
                                assertTrue(hiddenCues.isEmpty());

                                for (SongScaleFixture fixture : new SongScaleFixture[]{compact, full}) {
                                    String mode = fixture == compact ? "compact" : "full";
                                    assertTrue(raw.edit().putString("plusStrumMode", mode).commit());
                                    float[] result = fixture.arrange(processor, activity, width, height);
                                    String description = mode + " " + autoScale + " at width " + width + ", " + size + "sp";
                                    assertEquals(description + ": fixed cue must not reduce column text scale",
                                            reference[1], result[1], 0.01f);
                                    assertSameLyricScale(plain.page, fixture.page, description);
                                    View preview = GuitarStrumView.create(activity, pattern, "4/4", mode,
                                            size, 0xffe7ad36, 0xff202124, width);
                                    assertNotNull(preview);
                                    measureAndLayout(preview, width);
                                    assertPhysicalStrumSize(fixture.page,
                                            taggedTextViews(preview, GuitarStrumView.SYMBOL_TAG),
                                            taggedTextViews(preview, GuitarStrumView.LABEL_TAG));
                                    if (reference[0] == 1f && result[0] == 1f) {
                                        List<View> cues = new ArrayList<>();
                                        collectStrums(fixture.page, cues);
                                        assertEquals(1, cues.size());
                                        View cue = cues.get(0);
                                        float cueHeight = cue.getMeasuredHeight() * effectiveScale(cue, false);
                                        assertTrue(description + ": scrolling footprint must include the complete cue",
                                                result[3] * result[1] + 2f
                                                        >= reference[3] * reference[1] + cueHeight);
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    processor.setMakingScaledScreenShot(false);
                    processor.setDefFontSize(originalDefSize);
                    activity.setMode(originalMode);
                    activity.getPresenterSettings().setUsePresentationOrder(useOrder);
                }
            });
        } finally {
            restorePreferences(raw, snapshot, keys);
        }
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
                    assertFalse(text.contains("ACC1:"));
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
                    assertFalse(collectText(views).contains("ACC1:"));


                    assertTrue(raw.edit().putString("plusStrumMode", "off").commit());
                    processor.updateProcessingPreferences();
                    views = processor.setSongInLayout(song, false, false);
                    assertTrue(findStrums(views).isEmpty());
                    assertTrue(collectText(views).contains("Remember ordinary comment"));
                    assertFalse(collectText(views).contains("ACC1:"));
                    assertEquals(lyrics, song.getLyrics());

                    // The first physical section is excluded. Its local override must never
                    // leak to the visible section; global pattern remains available there.
                    activity.getPresenterSettings().setUsePresentationOrder(false);
                    assertTrue(raw.edit().putString("plusStrumMode", "compact")
                            .putBoolean("filterSections", true).putBoolean("filterShow", false)
                            .putString("filterText", "hidden").commit());
                    processor.updateProcessingPreferences();
                    String filteredLyrics = DEFAULT + "\n[*hidden: Test]\n" + CHORUS +
                            "\n.Am\n Hidden words\n[V1]\n.Am\n Visible words\n;ACC1: all OFF\n.C\n Last words";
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
                    String source = DEFAULT + "\n[V1]\n Ordinary words\n;ACC1: all 5/4 @8 B B! BD BU TD TU BD! BU! TD! TU!\n More words\n;Extra comment";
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
                    assertEquals(";ACC1: all 5/4 @8 B B! BD BU TD TU BD! BU! TD! TU!", roundTripMarkers.get(1));
                    assertEquals(DEFAULT, GuitarStrum.prepareLyrics(roundTrip).getDefaultPattern());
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
