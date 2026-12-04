package com.drprog.sjournal.blank;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/** The blank is loaded in the background, on whatever thread, and shown in the current Activity. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentRotationTest {

    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        selectFirstBlank(context);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void blankIsShownInActivity() throws Exception {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();

        LinearLayout blank = waitForBlank(controller.get());

        assertTrue(countViews(blank) > 100);
        assertAllViewsBelongTo(controller.get(), blank);
    }

    @Test
    public void afterRotation_blankViewsBelongToNewActivity() throws Exception {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        Activity oldActivity = controller.get();
        waitForBlank(oldActivity);

        controller.recreate();
        Activity newActivity = controller.get();
        LinearLayout blank = waitForBlank(newActivity);

        // Views of the destroyed Activity would leak it and use its stale resources
        assertTrue(oldActivity != newActivity);
        assertAllViewsBelongTo(newActivity, blank);
    }

    static void selectFirstBlank(Context context) {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);
        PrefsManager.getInstance(context).getPrefs().edit()
                .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, group.getId())
                .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subject.getId())
                .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classType.getId())
                .commit();
    }

    /** Runs the main looper until the blank is shown. */
    static LinearLayout waitForBlank(Activity activity) throws InterruptedException {
        LinearLayout blankLayout = (LinearLayout) activity.findViewById(R.id.blankLayout);
        assertNotNull(blankLayout);
        long deadline = System.currentTimeMillis() + 10_000;
        while (blankLayout.getChildCount() == 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(5);
        }
        assertTrue("the blank is not shown", blankLayout.getChildCount() > 0);
        return blankLayout;
    }

    private static void assertAllViewsBelongTo(Activity activity, View view) {
        assertSame(view.toString(), activity, view.getContext());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                assertAllViewsBelongTo(activity, group.getChildAt(i));
            }
        }
    }

    private static int countViews(View view) {
        int count = 1;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) count += countViews(group.getChildAt(i));
        }
        return count;
    }
}
