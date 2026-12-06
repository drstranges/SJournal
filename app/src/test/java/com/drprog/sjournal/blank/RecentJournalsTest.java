package com.drprog.sjournal.blank;

import android.app.FragmentManager;
import android.content.Context;
import android.os.Looper;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * The strip of recent journals under the choice bar (TODO 7.2): one tab per group and subject,
 * latest class first, that the user can hide and bring back from the menu.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class RecentJournalsTest {

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private SQLiteJournalHelper db;
    private ActivityController<MainActivity> controller;
    private MainActivity activity;

    // Journals of their own, with classes later than any in the sample data
    private long groupA, groupB, subjectX, subjectY, lecture, practice;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        db = SQLiteJournalHelper.getWritableInstance(context);
        BackgroundTasks.setExecutor(tasks::add);

        groupA = db.groups.insert(new StudyGroup(null, "AA-1"));
        groupB = db.groups.insert(new StudyGroup(null, "BB-2"));
        subjectX = db.subjects.insert(new StudySubject(null, "Physics", "PHY", 0));
        subjectY = db.subjects.insert(new StudySubject(null, "Biology", "", 0));
        lecture = db.classTypes.insert(new StudyClassType(null, "Lecture", "Lec", 0));
        practice = db.classTypes.insert(new StudyClassType(null, "Practice", "Pr", 0));
        addClass(groupA, subjectX, lecture, "2099-03-01");
        addClass(groupA, subjectX, practice, "2099-03-03"); // the latest of AA-1 · PHY
        addClass(groupB, subjectY, lecture, "2099-03-02");
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    //============================= The list =======================================================

    @Test
    public void latestJournals_onePerGroupAndSubject_withTheLatestClassType() {
        List<long[]> journals = db.classes.getLatestJournals(RecentJournals.MAX);

        assertArrayEquals(new long[]{groupA, subjectX, practice}, journals.get(0));
        assertArrayEquals(new long[]{groupB, subjectY, lecture}, journals.get(1));
        for (int i = 2; i < journals.size(); i++) {
            assertFalse("AA-1 · PHY is listed once",
                        journals.get(i)[0] == groupA && journals.get(i)[1] == subjectX);
        }
        assertTrue(journals.size() <= RecentJournals.MAX);
    }

    @Test
    public void latestJournals_leaveOutClassesOfDeletedGroups() {
        long gone = db.groups.insert(new StudyGroup(null, "GONE"));
        addClass(gone, subjectX, lecture, "2099-04-01");
        db.groups.delete(gone);

        assertArrayEquals(new long[]{groupA, subjectX, practice},
                          db.classes.getLatestJournals(RecentJournals.MAX).get(0));
    }

    //============================= The strip ======================================================

    @Test
    public void openJournal_showsTabs_withTheOpenOneSelected() {
        open(groupB, subjectY, lecture);

        assertEquals(View.VISIBLE, view(R.id.recentJournals).getVisibility());
        assertEquals("AA-1 · PHY", tab(0).getText().toString());
        // No short name: the subject's title
        assertEquals("BB-2 · Biology", tab(1).getText().toString());
        assertFalse(tab(0).isSelected());
        assertTrue(tab(1).isSelected());
    }

    @Test
    public void tapOnATab_opensItsLatestClassType() {
        open(groupB, subjectY, lecture);

        tab(0).performClick();
        runAllTasks();

        BlankSelection selection = fragment().selection;
        assertTrue(selection.is(groupA, subjectX, practice));
        assertTrue("the tab of the journal open now", tab(0).isSelected());
        assertFalse(tab(1).isSelected());
    }

    @Test
    public void journalWithNoClasses_isTheFirstTab() {
        long groupC = db.groups.insert(new StudyGroup(null, "CC-3"));
        open(groupC, subjectX, lecture);

        assertEquals("CC-3 · PHY", tab(0).getText().toString());
        assertTrue(tab(0).isSelected());
        assertEquals("AA-1 · PHY", tab(1).getText().toString());
    }

    @Test
    public void noJournalOpen_showsTabsToOpenOne() {
        start();

        assertEquals(View.VISIBLE, view(R.id.blankSetup).getVisibility());
        assertEquals(View.VISIBLE, view(R.id.recentJournals).getVisibility());
        tab(0).performClick();
        runAllTasks();

        assertTrue(fragment().selection.is(groupA, subjectX, practice));
        assertEquals(View.GONE, view(R.id.blankSetup).getVisibility());
    }

    @Test
    public void onlyTheOpenJournal_noStrip() {
        db.classes.deleteAll();
        open(groupA, subjectX, lecture);

        assertEquals(View.GONE, view(R.id.recentJournals).getVisibility());
    }

    //============================= Hide and show again ============================================

    @Test
    public void close_hidesForGood_andSaysWhereToShowItAgain() throws Exception {
        open(groupB, subjectY, lecture);

        view(R.id.recentJournalsClose).performClick();
        runAllTasks();

        assertEquals(View.GONE, view(R.id.recentJournals).getVisibility());
        assertEquals(View.VISIBLE, view(R.id.recentJournalsMessage).getVisibility());
        assertFalse(prefs().getBoolean(PrefsManager.PREFS_RECENT_JOURNALS_SHOWN, true));
        assertFalse(optionsMenu().findItem(R.id.menu_recent_journals).isChecked());

        // The message goes by itself
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(
                RecentJournals.MESSAGE_MILLIS));
        assertEquals(View.GONE, view(R.id.recentJournalsMessage).getVisibility());

        // Still hidden after a restart
        controller.pause().stop().destroy();
        start();
        assertEquals(View.GONE, view(R.id.recentJournals).getVisibility());
    }

    @Test
    public void undo_showsTheStripAgain() throws Exception {
        open(groupB, subjectY, lecture);
        view(R.id.recentJournalsClose).performClick();
        runAllTasks();

        view(R.id.recentJournalsUndo).performClick();
        runAllTasks();

        assertEquals(View.VISIBLE, view(R.id.recentJournals).getVisibility());
        assertEquals(View.GONE, view(R.id.recentJournalsMessage).getVisibility());
        assertTrue(prefs().getBoolean(PrefsManager.PREFS_RECENT_JOURNALS_SHOWN, false));
        assertTrue(optionsMenu().findItem(R.id.menu_recent_journals).isChecked());
    }

    @Test
    public void menuItem_hidesAndShowsTheStrip() throws Exception {
        open(groupB, subjectY, lecture);
        assertTrue(optionsMenu().findItem(R.id.menu_recent_journals).isChecked());

        fragment().onOptionsItemSelected(optionsMenu().findItem(R.id.menu_recent_journals));
        runAllTasks();
        assertEquals(View.GONE, view(R.id.recentJournals).getVisibility());
        assertEquals("no message: the user chose it in the menu",
                     View.GONE, view(R.id.recentJournalsMessage).getVisibility());

        fragment().onOptionsItemSelected(optionsMenu().findItem(R.id.menu_recent_journals));
        runAllTasks();
        assertEquals(View.VISIBLE, view(R.id.recentJournals).getVisibility());
        assertTrue(optionsMenu().findItem(R.id.menu_recent_journals).isChecked());
    }

    //============================= Helpers ========================================================

    private void addClass(long groupId, long subjectId, long classTypeId, String date) {
        db.classes.insert(new StudyClass(null, 1, groupId, subjectId, classTypeId, date, null,
                                         null, null, null, null));
    }

    /** Starts the app with this journal open, as the last one used. */
    private void open(long groupId, long subjectId, long classTypeId) {
        prefs().edit()
                .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, groupId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subjectId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classTypeId)
                .commit();
        start();
    }

    private void start() {
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
        runAllTasks();
    }

    private void runAllTasks() {
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }

    private Button tab(int index) {
        ViewGroup tabs = (ViewGroup) view(R.id.recentJournalsTabs);
        assertTrue("tab " + index, index < tabs.getChildCount());
        return (Button) tabs.getChildAt(index);
    }

    /** The blank's menu, made the way the action bar makes it (with its sub-menus). */
    private Menu optionsMenu() throws Exception {
        Menu menu = (Menu) Class.forName("com.android.internal.view.menu.MenuBuilder")
                .getConstructor(Context.class).newInstance(activity);
        fragment().onCreateOptionsMenu(menu, activity.getMenuInflater());
        return menu;
    }

    private android.content.SharedPreferences prefs() {
        return PrefsManager.getInstance(context).getPrefs();
    }

    private BlankFragment fragment() {
        return (BlankFragment) fm().findFragmentByTag(BlankFragment.TAG);
    }

    private View view(int id) {
        View view = activity.findViewById(id);
        assertNotNull(view);
        return view;
    }

    private FragmentManager fm() {
        return activity.getFragmentManager();
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        fm().executePendingTransactions();
        shadowOf(Looper.getMainLooper()).idle();
    }
}
