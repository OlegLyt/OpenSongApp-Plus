package com.garethevans.church.opensongtablet;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static org.junit.Assert.*;

/** Test-only lifecycle driver: never waits for the entire main looper to become idle. */
public final class BoundedMainActivity implements AutoCloseable {
    private final Application application = (Application) InstrumentationRegistry
            .getInstrumentation().getTargetContext().getApplicationContext();
    // All activity state is accessed only on the main thread.
    private MainActivity created, resumed;
    private final Application.ActivityLifecycleCallbacks observer =
            new Application.ActivityLifecycleCallbacks() {
        @Override public void onActivityCreated(Activity a, Bundle b) {
            if (a instanceof MainActivity) created = (MainActivity) a;
        }
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityResumed(Activity a) {
            if (a instanceof MainActivity) resumed = (MainActivity) a;
        }
        @Override public void onActivityPaused(Activity a) {
            if (resumed == a) resumed = null;
        }
        @Override public void onActivityStopped(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        @Override public void onActivityDestroyed(Activity a) {
            if (created == a) created = null;
            if (resumed == a) resumed = null;
        }
    };

    public static <T> T onMain(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        if (!new Handler(Looper.getMainLooper()).post(task))
            throw new AssertionError("Main thread rejected test action");
        try {
            return task.get(10, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException timeout) {
            task.cancel(false);
            throw timeout;
        }
    }

    public static BoundedMainActivity launch() throws Exception {
        BoundedMainActivity driver = new BoundedMainActivity();
        try {
            onMain(() -> {
                driver.application.registerActivityLifecycleCallbacks(driver.observer);
                Intent intent = new Intent(driver.application, MainActivity.class)
                        .setAction(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                driver.application.startActivity(intent);
                return null;
            });
            driver.awaitReady();
            return driver;
        } catch (Exception | AssertionError failure) {
            try { driver.close(); } catch (Exception | AssertionError cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    private void awaitReady() throws Exception {
        await("MainActivity RESUMED and helpers ready", 30000,
                () -> resumed != null && !resumed.isDestroyed()
                        && resumed.getLifecycle().getCurrentState() == androidx.lifecycle.Lifecycle.State.RESUMED
                        && resumed.getWaitingOnBootUpFragment());
    }

    public void onActivity(Consumer<MainActivity> action) throws Exception {
        onMain(() -> {
            assertNotNull("MainActivity must be resumed", resumed);
            action.accept(resumed);
            return null;
        });
    }

    private static void await(String message, long timeout, Callable<Boolean> condition)
            throws Exception {
        long deadline = SystemClock.uptimeMillis() + timeout;
        do {
            if (onMain(condition)) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Timed out waiting for " + message);
    }

    public static void awaitLayout(TextView text) throws Exception {
        await("visible laid-out chord fixture", 10000,
                () -> text != null && text.getLayout() != null && visible(text));
    }

    private static boolean visible(View view) {
        return view.isAttachedToWindow() && view.isShown()
                && view.getWindowVisibility() == View.VISIBLE
                && view.getGlobalVisibleRect(new Rect());
    }

    private static View find(View root, Predicate<View> matcher) {
        if (visible(root) && matcher.test(root)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), matcher);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static View findWindowView(Predicate<View> matcher) {
        for (View root : WindowInspector.getGlobalWindowViews()) {
            View found = find(root, matcher);
            if (found != null) return found;
        }
        return null;
    }

    private static Predicate<View> description(String value) {
        return view -> value.contentEquals(view.getContentDescription() == null
                ? "" : view.getContentDescription());
    }

    public static void assertText(String text, boolean prefix) throws Exception {
        await("visible text " + text, 10000, () -> findWindowView(view ->
                view instanceof TextView && (prefix
                        ? ((TextView) view).getText().toString().startsWith(text)
                        : text.contentEquals(((TextView) view).getText()))) != null);
    }

    public static void assertDescription(String text) throws Exception {
        await("visible content description " + text, 10000,
                () -> findWindowView(description(text)) != null);
    }

    public static void clickDescription(int resourceId) throws Exception {
        String text = InstrumentationRegistry.getInstrumentation().getTargetContext().getString(resourceId);
        assertDescription(text);
        onMain(() -> {
            View button = findWindowView(description(text));
            assertNotNull(button);
            assertTrue("Control must be enabled", button.isEnabled());
            assertTrue("Real click listener must handle " + text, button.performClick());
            return null;
        });
    }

    public static void assertDescription(int resourceId) throws Exception {
        assertDescription(InstrumentationRegistry.getInstrumentation().getTargetContext().getString(resourceId));
    }

    public static void dismissPopup() throws Exception {
        String listen = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getString(R.string.custom_chord_listen);
        await("visible chord popup", 10000, () -> findWindowView(description(listen)) != null);
        // The emulator has already demonstrated that the visible controls can work
        // without window focus. Dispatch real BACK key events through that popup's
        // own decor, testing its dismissal handler without system focus arbitration.
        View popupRoot = onMain(() -> {
            View button = findWindowView(description(listen));
            assertNotNull("Visible chord popup", button);
            View root = button.getRootView();
            assertTrue("Popup root attached", root.isAttachedToWindow());
            ViewGroup.LayoutParams params = root.getLayoutParams();
            assertTrue("Expected a real window root", params instanceof android.view.WindowManager.LayoutParams);
            assertEquals("Chord popup window must be focusable", 0,
                    ((android.view.WindowManager.LayoutParams) params).flags
                            & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            long now = SystemClock.uptimeMillis();
            assertTrue("Popup must handle BACK down", root.dispatchKeyEvent(
                    new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)));
            assertTrue("Popup must handle BACK up", root.dispatchKeyEvent(
                    new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)));
            return root;
        });
        await("chord popup detached and dismissed", 10000,
                () -> !popupRoot.isAttachedToWindow() && findWindowView(description(listen)) == null);
    }

    @Override public void close() throws Exception {
        onMain(() -> {
            application.unregisterActivityLifecycleCallbacks(observer);
            if (created != null && !created.isDestroyed()) created.finish();
            return null;
        });
    }
}
