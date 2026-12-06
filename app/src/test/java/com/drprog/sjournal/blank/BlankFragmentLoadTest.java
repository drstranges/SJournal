package com.drprog.sjournal.blank;

import android.content.Context;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.utils.DialogClickListener;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.Constants;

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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentLoadTest {

    /** Background tasks, run by the test when it wants. */
    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private MainActivity activity;
    private BlankFragment fragment;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        TestDb.selectFirstBlank(context);
        BackgroundTasks.setExecutor(tasks::add);
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        fragment = (BlankFragment) activity.getFragmentManager().findFragmentByTag(BlankFragment.TAG);
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void blankIsLoadedInBackground() {
        assertEquals("the first load is waiting for the background thread", 1, tasks.size());
        assertEquals(0, blankLayout().getChildCount());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.progressBar).getVisibility());

        runTasks(0);

        assertTrue(blankLayout().getChildCount() > 0);
        assertEquals(View.GONE, activity.findViewById(R.id.progressBar).getVisibility());
    }

    @Test
    public void olderLoadFinishingLast_doesNotReplaceNewerBlank() {
        runTasks(0);
        // The first blank is shown; what it starts (the recent journals) doesn't matter here
        tasks.clear();
        StudyGroup otherGroup = SQLiteJournalHelper.getInstance(context).groups.getAll(null).get(1);
        selectBlankOf(otherGroup); // the user picks another group...
        selectBlankOf(SQLiteJournalHelper.getInstance(context).groups.getAll(null).get(0));
        selectBlankOf(otherGroup); // ...and back again quickly
        assertEquals(3, tasks.size());

        // The newest load finishes first, the one for the first group last
        runTasks(2, 0, 1);

        assertTrue(blankShowsGroup(otherGroup));
    }

    @Test
    public void loadFinishingAfterViewIsDestroyed_isIgnored() {
        activity.getFragmentManager().beginTransaction().remove(fragment).commitNow();

        runTasks(0);

        assertFalse(fragment.isAdded());
    }

    private void selectBlankOf(StudyGroup group) {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);
        Bundle bundle = new Bundle();
        bundle.putLong(Constants.KEY_GROUP_ID, group.getId());
        bundle.putLong(Constants.KEY_SUBJECT_ID, subject.getId());
        bundle.putLong(Constants.KEY_CLASS_TYPE_ID, classType.getId());
        fragment.onDialogResult(BlankFragment.CODE_DIALOG_CHOICE_GROUP,
                                DialogClickListener.DialogResultCode.RESULT_OK, bundle);
    }

    private void runTasks(int... indexes) {
        for (int index : indexes) tasks.get(index).run();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private LinearLayout blankLayout() {
        return (LinearLayout) activity.findViewById(R.id.blankLayout);
    }

    private boolean blankShowsGroup(StudyGroup group) {
        List<String> texts = new ArrayList<String>();
        collectTexts(blankLayout(), texts);
        for (String text : texts) {
            if (text.startsWith(group.getCode() + "  |  ")) return true;
        }
        return false;
    }

    private static void collectTexts(View view, List<String> texts) {
        if (view instanceof TextView) texts.add(((TextView) view).getText().toString());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collectTexts(group.getChildAt(i), texts);
        }
    }
}
