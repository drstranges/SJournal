package com.drprog.sjournal.e2e;

import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * With calendar sync on, the app asks Android for the calendar; the teacher answers in the
 * system's own permission dialog. The calendar of the emulator has no events: the journal stays.
 */
@RunWith(AndroidJUnit4.class)
public class CalendarSyncTest {

    private static final long TIMEOUT = 10_000;

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.journal("Adams").addClass("L1", "2026-09-01");
        Given.pref(PrefsManager.PREFS_CALENDAR_SYNC, true);
    }

    @Test
    public void accessAllowed_theCalendarIsRead_andSyncStaysOn() {
        teacher.launch();

        permissionButton("permission_allow.*button").click();
        teacher.device.waitForIdle();

        assertTrue(syncOn());
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
        teacher.relaunch();
        assertFalse("not asked again", teacher.device.wait(
                Until.hasObject(permissionDialog()), 2_000));
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
    }

    @Test
    public void accessDenied_turnsSyncOff_andTheJournalIsThere() {
        teacher.launch();

        permissionButton("permission_deny.*button").click();
        teacher.device.waitForIdle();

        assertTrue("sync is off", waitUntilSyncIsOff());
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
        teacher.relaunch();
        assertFalse("not asked again", teacher.device.wait(
                Until.hasObject(permissionDialog()), 2_000));
    }

    private UiObject2 permissionButton(String idPattern) {
        UiObject2 button = teacher.device.wait(Until.findObject(By.res(Pattern.compile(
                ".*permissioncontroller:id/" + idPattern))), TIMEOUT);
        assertNotNull("Android asks for the calendar", button);
        return button;
    }

    private static BySelector permissionDialog() {
        return By.pkg(Pattern.compile(".*permissioncontroller"));
    }

    /** Android tells the app the answer some time after its dialog has closed. */
    private boolean waitUntilSyncIsOff() {
        long end = SystemClock.uptimeMillis() + TIMEOUT;
        while (syncOn() && SystemClock.uptimeMillis() < end) SystemClock.sleep(50);
        return !syncOn();
    }

    private boolean syncOn() {
        return PrefsManager.getInstance(teacher.context).getPrefs()
                .getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, false);
    }
}
