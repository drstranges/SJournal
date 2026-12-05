package com.drprog.sjournal;

import android.app.Fragment;
import android.content.Intent;
import android.preference.PreferenceActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** The fragment extra of the intent can open only the app's own settings screens. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PrefsActivityTest {

    @Test
    public void opensOwnSettingsScreens() {
        for (Class<?> screen : new Class<?>[]{PrefsActivity.PrefsFragmentGeneral.class,
                PrefsActivity.PrefsFragmentBlank.class,
                PrefsActivity.PrefsFragmentBlankSummary.class}) {
            PrefsActivity activity = start(screen.getName());
            boolean shown = false;
            for (Fragment fragment : activity.getFragmentManager().getFragments()) {
                shown |= screen.isInstance(fragment);
            }
            assertTrue(screen.getSimpleName(), shown);
        }
    }

    @Test
    public void refusesOtherFragments() {
        try {
            start(Fragment.class.getName());
            fail("any fragment of the app could be opened with its arguments");
        } catch (IllegalArgumentException expected) {
        }
    }

    private static PrefsActivity start(String fragmentName) {
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), PrefsActivity.class)
                .putExtra(PreferenceActivity.EXTRA_SHOW_FRAGMENT, fragmentName);
        return Robolectric.buildActivity(PrefsActivity.class, intent).setup().get();
    }
}
