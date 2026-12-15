package com.garethevans.church.opensongtablet.songprocessing;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.ColorUtils;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.garethevans.church.opensongtablet.BoundedMainActivity;
import com.garethevans.church.opensongtablet.music.AccArranger;
import com.garethevans.church.opensongtablet.music.AccPattern;
import com.garethevans.church.opensongtablet.music.AccPlan;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccScoreInstrumentedTest {
    private static final int INK = 0xfff8f8f4;
    private static final int AMBER = 0xffffbf43;

    // Render into a transparent surface. Opaque amber and cream pixels must come
    // from the actual note heads, not from the translucent position cursor.
    private static int count(Bitmap bitmap, int color, boolean lowerStaff) {
        int pixels = 0;
        int half = bitmap.getHeight() / 2;
        for (int y = lowerStaff ? half : 0; y < (lowerStaff ? bitmap.getHeight() : half + half / 3); y++) {
            for (int x = 0; x < bitmap.getWidth(); x++) {
                if (bitmap.getPixel(x, y) == color) pixels++;
            }
        }
        return pixels;
    }

    @Test public void bundledAbcjsRendersAndHighlightsTwoHandsWithoutStartingSound() throws Exception {
        AccPattern pattern = AccPattern.parse(";ACC1: all 4/4 @8 P/1 L M L H L M L");
        AccPlan plan = AccArranger.arrange(pattern, "p", "Am", new int[]{57,60,64}, 100, 0);
        AtomicReference<AccScoreView> score = new AtomicReference<>();
        try (BoundedMainActivity driver = BoundedMainActivity.launch()) {
            driver.onActivity(activity -> {
                int width = Math.round(activity.getResources().getDisplayMetrics().density * 310);
                AccScoreView view = new AccScoreView(activity, plan, true, width, INK, 0xff181820, AMBER);
                view.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                assertEquals(width, view.getMeasuredWidth());
                assertTrue(view.getMeasuredHeight() > 0);
                score.set(view);
                activity.addContentView(view, new ViewGroup.LayoutParams(width, view.getMeasuredHeight()));
            });
            long deadline = SystemClock.uptimeMillis() + 22000;
            while (SystemClock.uptimeMillis() < deadline &&
                    BoundedMainActivity.onMain(() -> score.get().pending(0) || score.get().getWidth() == 0))
                SystemClock.sleep(50);
            driver.onActivity(activity -> {
                AccScoreView view = score.get();
                assertFalse("Timeout while rendering packaged ABCJS", view.pending(0));
                assertFalse(GuitarStrumPlayback.isPlaying(view));
                assertTrue(view.getContentDescription().toString().contains("A2"));
                int held = ColorUtils.blendARGB(AMBER, INK, .58f);
                Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                try {
                    Canvas canvas = new Canvas(bitmap);
                    view.highlight(2);
                    view.draw(canvas);
                    assertTrue("Expected engraved staves", count(bitmap, INK, true) > 100);
                    assertTrue("Right C4 attack", count(bitmap, AMBER, false) > 0);
                    assertTrue("Left A2 held", count(bitmap, held, true) > 0);
                    bitmap.eraseColor(0);
                    view.highlight(-1);
                    view.draw(canvas);
                    assertEquals(0, count(bitmap, AMBER, false));
                    assertEquals(0, count(bitmap, held, true));
                } finally {
                    bitmap.recycle();
                    ((ViewGroup) view.getParent()).removeView(view);
                }
            });
        }
    }
}
