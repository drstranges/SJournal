package com.drprog.sjournal.blank;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentPermissionTest {

    private static final String[] CALENDAR = {Manifest.permission.READ_CALENDAR};

    private Context context;
    private BlankFragment fragment;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        prefs().edit().putBoolean(PrefsManager.PREFS_CALENDAR_SYNC, true).commit();
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        fragment = (BlankFragment) activity.getFragmentManager().findFragmentByTag(BlankFragment.TAG);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void interruptedPermissionRequest_keepsCalendarSyncOn() {
        // An interrupted request (e.g. by rotation) delivers empty arrays
        fragment.onRequestPermissionsResult(BlankFragment.REQUEST_CODE_CHECK_CALENDAR_PERMISSION,
                                            new String[0], new int[0]);

        assertTrue(prefs().getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, false));
    }

    @Test
    public void deniedPermission_turnsCalendarSyncOff() {
        fragment.onRequestPermissionsResult(BlankFragment.REQUEST_CODE_CHECK_CALENDAR_PERMISSION,
                                            CALENDAR, new int[]{PackageManager.PERMISSION_DENIED});

        assertFalse(prefs().getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, true));
    }

    private SharedPreferences prefs() {
        return PrefsManager.getInstance(context).getPrefs();
    }
}
