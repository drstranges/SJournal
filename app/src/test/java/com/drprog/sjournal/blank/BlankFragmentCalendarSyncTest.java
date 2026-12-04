package com.drprog.sjournal.blank;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.FakeCalendarProvider;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentCalendarSyncTest {

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        BlankFragmentRotationTest.selectFirstBlank(context);
        PrefsManager.getInstance(context).getPrefs().edit()
                .putBoolean(PrefsManager.PREFS_CALENDAR_SYNC, true).commit();
        shadowOf((Application) context).grantPermissions(Manifest.permission.READ_CALENDAR);
        FakeCalendarProvider.install();
        BackgroundTasks.setExecutor(tasks::add);
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void eventNow_switchesToItsBlank_queryingCalendarInBackground() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(2);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(1);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);
        FakeCalendarProvider.eventTitles.add(
                group.getCode() + " " + subject.getAbbr() + " " + classType.getAbbr());

        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertEquals("onResume doesn't query the calendar", 0, FakeCalendarProvider.queries);
        runAllTasks();

        assertEquals(1, FakeCalendarProvider.queries);
        assertTrue(texts(activity.findViewById(R.id.blankLayout))
                           .contains(group.getCode() + "  |  " + subject + "  |  "
                                             + classType.getAbbr()));
    }

    /** Runs the background tasks, including the ones they start, like a background thread. */
    private void runAllTasks() {
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private static List<String> texts(View view) {
        List<String> texts = new ArrayList<String>();
        collectTexts(view, texts);
        return texts;
    }

    private static void collectTexts(View view, List<String> texts) {
        if (view instanceof TextView) texts.add(((TextView) view).getText().toString());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectTexts(group.getChildAt(i), texts);
        }
    }
}
