package com.drprog.sjournal.usecase;

import android.Manifest;
import android.app.Application;
import android.content.pm.PackageManager;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.FakeCalendarProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * With calendar sync on, the app opens the journal of the class in the teacher's calendar now:
 * the event's title names the group, the subject and the class type.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CalendarUseCaseTest {

    private static final String EVENT = "IT-11 Math Lec";

    private JournalApp app;
    private JournalApp.Journal math;
    private long lecture;

    @Before
    public void setUp() {
        app = new JournalApp();
        math = app.givenJournal("Adams");
        lecture = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        FakeCalendarProvider.install();
        FakeCalendarProvider.eventTitles.add("Staff meeting");
        FakeCalendarProvider.eventTitles.add(EVENT);
        app.givenPref(PrefsManager.PREFS_CALENDAR_SYNC, true);
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void classInTheCalendarNow_opensItsJournal() {
        grantCalendar();

        app.launch();

        assertEquals("IT-11  |  Math - Math  |  Lec", app.topic());
        assertEquals(app.string(R.string.calendar_sync_with_event_complete, EVENT),
                     app.toast());
    }

    @Test
    public void sameEvent_doesNotTakeTheTeacherBack_afterTheyChoseAnotherJournal() {
        grantCalendar();
        app.launch();

        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, math.classTypeId);
        assertTrue(app.topic(), app.topic().endsWith("Lab"));
        app.backgroundAndBack();

        assertTrue("still the chosen one", app.topic().endsWith("Lab"));
    }

    @Test
    public void eventOfTheOpenJournal_changesNothing() {
        grantCalendar();
        FakeCalendarProvider.eventTitles.clear();
        FakeCalendarProvider.eventTitles.add("IT-11 Math Lab");

        app.launch();

        assertTrue(app.topic().endsWith("Lab"));
        assertNull("no message", app.toast());
    }

    @Test
    public void syncOff_theCalendarIsNotRead() {
        grantCalendar();
        app.givenPref(PrefsManager.PREFS_CALENDAR_SYNC, false);

        app.launch();

        assertEquals(0, FakeCalendarProvider.queries);
        assertTrue(app.topic().endsWith("Lab"));
    }

    @Test
    public void noPermissionYet_isAskedFor_thenTheJournalIsOpened() {
        app.launch();
        assertCalendarAskedFor();
        assertTrue("not read yet", app.topic().endsWith("Lab"));

        grantCalendar();
        answer(PackageManager.PERMISSION_GRANTED);

        assertTrue(app.topic(), app.topic().endsWith("Lec"));
    }

    @Test
    public void permissionDenied_turnsSyncOff() {
        app.launch();
        assertCalendarAskedFor();

        answer(PackageManager.PERMISSION_DENIED);

        assertFalse(PrefsManager.getInstance(app.context).getPrefs()
                            .getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, true));
        assertEquals("not silently", app.string(R.string.calendar_sync_permission_denied),
                     app.toast());
        assertTrue(app.topic().endsWith("Lab"));
    }

    @Test
    public void permissionRequestInterrupted_keepsSyncOn() {
        app.launch();
        assertCalendarAskedFor();

        // E.g. the screen was rotated: no answer, it is asked again
        app.blankFragment().onRequestPermissionsResult(
                BlankFragment.REQUEST_CODE_CHECK_CALENDAR_PERMISSION,
                new String[]{Manifest.permission.READ_CALENDAR}, new int[0]);
        app.settle();

        assertTrue(PrefsManager.getInstance(app.context).getPrefs()
                           .getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, false));
        assertEquals(0, FakeCalendarProvider.queries);
    }

    /** Android's permission screen was started, for the calendar. */
    private void assertCalendarAskedFor() {
        android.content.Intent request =
                shadowOf(app.activity).getNextStartedActivityForResult().intent;
        assertNotNull("asked", request);
        assertEquals("android.content.pm.action.REQUEST_PERMISSIONS", request.getAction());
        assertEquals(Manifest.permission.READ_CALENDAR, request.getStringArrayExtra(
                "android.content.pm.extra.REQUEST_PERMISSIONS_NAMES")[0]);
        assertEquals(0, FakeCalendarProvider.queries);
    }

    private void answer(int result) {
        app.blankFragment().onRequestPermissionsResult(
                BlankFragment.REQUEST_CODE_CHECK_CALENDAR_PERMISSION,
                new String[]{Manifest.permission.READ_CALENDAR}, new int[]{result});
        app.settle();
    }

    private void grantCalendar() {
        shadowOf((Application) app.context).grantPermissions(Manifest.permission.READ_CALENDAR);
    }
}
