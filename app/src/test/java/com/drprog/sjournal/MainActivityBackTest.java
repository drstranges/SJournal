package com.drprog.sjournal;

import android.app.Fragment;
import android.content.Context;
import android.os.Looper;
import android.util.Pair;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.shadows.ShadowWindowOnBackInvokedDispatcher;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/** Back closes the app only when pressed twice, and leaves that press to the system. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MainActivityBackTest {

    private Context context;
    private MainActivity activity;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        // As on a device with predictive back for this app: Robolectric turns it off and doesn't
        // read enableOnBackInvokedCallback from the manifest
        ReflectionHelpers.setStaticField(dispatcherClass(), "ENABLE_PREDICTIVE_BACK", true);
        ReflectionHelpers.setStaticField(dispatcherClass(), "ALWAYS_ENFORCE_PREDICTIVE_BACK", true);
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    @After
    public void tearDown() throws Exception {
        ShadowWindowOnBackInvokedDispatcher.reset();
        ReflectionHelpers.setStaticField(dispatcherClass(), "ALWAYS_ENFORCE_PREDICTIVE_BACK", false);
        TestDb.resetHelpers();
    }

    @Test
    public void firstBack_asksToPressAgain_andLeavesNextPressToSystem() {
        assertTrue("back is handled by the app", appHandlesBack());

        pressBack();

        assertEquals(context.getString(R.string.back_to_exit), ShadowToast.getTextOfLatestToast());
        assertFalse(activity.isFinishing());
        assertFalse("the next back press goes to the system (predictive back)", appHandlesBack());
    }

    @Test
    public void secondBackLater_asksAgain() {
        pressBack();
        ShadowToast.reset();

        shadowOf(Looper.getMainLooper())
                .idleFor(Duration.ofMillis(MainActivity.EXIT_CONFIRM_TIMEOUT_MS));

        assertTrue("back is handled by the app again", appHandlesBack());
        pressBack();
        assertEquals(context.getString(R.string.back_to_exit), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void backWithFragmentOnBackStack_popsIt() {
        pressBack(); // the next press would close the app...
        activity.getFragmentManager().beginTransaction()
                .add(new Fragment(), "panel").addToBackStack(null).commit();
        activity.getFragmentManager().executePendingTransactions();
        assertTrue("...but now it closes the fragment", appHandlesBack());

        pressBack();
        activity.getFragmentManager().executePendingTransactions();

        assertNull(activity.getFragmentManager().findFragmentByTag("panel"));
        assertFalse(activity.isFinishing());
    }

    /** Back the way the system sends it on API 33+, or to the Activity if not handled. */
    private void pressBack() {
        OnBackInvokedCallback callback = topCallback();
        if (callback != null) {
            callback.onBackInvoked();
        } else {
            activity.onBackPressed();
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    private boolean appHandlesBack() {
        boolean registered = topCallback() != null;
        assertEquals(registered, activity.isBackCallbackRegistered);
        return registered;
    }

    /** The app's callback the system would call; the Activity's default one doesn't count. */
    private OnBackInvokedCallback topCallback() {
        Object proxy = activity.getOnBackInvokedDispatcher();
        Map<OnBackInvokedCallback, Integer> callbacks = new LinkedHashMap<>();
        // The proxy keeps the callbacks until the window's dispatcher is attached
        List<Pair<OnBackInvokedCallback, Integer>> pending =
                ReflectionHelpers.getField(proxy, "mCallbacks");
        for (Pair<OnBackInvokedCallback, Integer> callback : pending) {
            callbacks.put(callback.first, callback.second);
        }
        Object windowDispatcher = ReflectionHelpers.getField(proxy, "mActualDispatcher");
        if (windowDispatcher != null) {
            Map<OnBackInvokedCallback, Integer> registered =
                    ReflectionHelpers.getField(windowDispatcher, "mAllCallbacks");
            callbacks.putAll(registered);
        }
        OnBackInvokedCallback top = null;
        for (Map.Entry<OnBackInvokedCallback, Integer> callback : callbacks.entrySet()) {
            // The Activity's own callback has PRIORITY_SYSTEM (negative)
            if (callback.getValue() >= OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                assertNull("one app callback at most", top);
                top = callback.getKey();
            }
        }
        return top;
    }

    private static Class<?> dispatcherClass() throws ClassNotFoundException {
        return Class.forName("android.window.WindowOnBackInvokedDispatcher");
    }
}
