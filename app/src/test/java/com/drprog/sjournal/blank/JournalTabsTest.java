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
import com.drprog.sjournal.db.prefs.DimensionsContainer;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * The journal tabs under the choice bar (TODO 7.2): one per group and subject with classes this
 * semester, by group and subject, that the user can hide and bring back from the menu.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class JournalTabsTest {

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
    public void journalsOfThisSemester_onePerGroupAndSubject_withTheLatestClassType() {
        List<long[]> journals = db.classes.getJournalsOfCurrentSemester();

        assertEquals(practice, journal(journals, groupA, subjectX)[2]);
        assertEquals(lecture, journal(journals, groupB, subjectY)[2]);
        int count = 0;
        for (long[] j : journals) if (j[0] == groupA && j[1] == subjectX) count++;
        assertEquals("AA-1 · PHY is listed once", 1, count);
    }

    @Test
    public void journalsOfThisSemester_leaveOutOtherSemesters() {
        StudyGroup b = db.groups.get(groupB);
        b.setSemester(2); // its classes are in the 1st
        db.groups.update(groupB, b);

        assertEquals(null, journal(db.classes.getJournalsOfCurrentSemester(), groupB, subjectY));
    }

    @Test
    public void journalsOfThisSemester_leaveOutClassesOfDeletedGroups() {
        long gone = db.groups.insert(new StudyGroup(null, "GONE"));
        addClass(gone, subjectX, lecture, "2099-04-01");
        db.groups.delete(gone);

        for (long[] j : db.classes.getJournalsOfCurrentSemester()) {
            assertFalse(j[0] == gone);
        }
    }

    //============================= The strip ======================================================

    @Test
    public void openJournal_showsTabs_withTheOpenOneSelected() {
        open(groupB, subjectY, lecture);

        assertEquals(View.VISIBLE, view(R.id.journalTabs).getVisibility());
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
    public void tabs_byGroupThenSubject_notByDate() {
        addClass(groupA, subjectY, lecture, "2099-01-01"); // older than AA-1 · PHY
        open(groupB, subjectY, lecture);

        assertEquals("AA-1 · Biology", tab(0).getText().toString());
        assertEquals("AA-1 · PHY", tab(1).getText().toString());
        assertEquals("BB-2 · Biology", tab(2).getText().toString());
    }

    @Test
    public void journalWithNoClasses_hasATabWhileOpen() {
        long groupC = db.groups.insert(new StudyGroup(null, "CC-3"));
        open(groupC, subjectX, lecture);

        assertEquals("AA-1 · PHY", tab(0).getText().toString());
        assertEquals("BB-2 · Biology", tab(1).getText().toString());
        assertEquals("CC-3 · PHY", tab(2).getText().toString());
        assertTrue(tab(2).isSelected());
    }

    @Test
    public void noJournalOpen_showsTabsToOpenOne() {
        start();

        assertEquals(View.VISIBLE, view(R.id.blankSetup).getVisibility());
        assertEquals(View.VISIBLE, view(R.id.journalTabs).getVisibility());
        tab(0).performClick();
        runAllTasks();

        assertTrue(fragment().selection.is(groupA, subjectX, practice));
        assertEquals(View.GONE, view(R.id.blankSetup).getVisibility());
    }

    @Test
    public void onlyTheOpenJournal_noStrip() {
        db.classes.deleteAll();
        open(groupA, subjectX, lecture);

        assertEquals(View.GONE, view(R.id.journalTabs).getVisibility());
    }

    //============================= Hide and show again ============================================

    @Test
    public void close_hidesForGood_andSaysWhereToShowItAgain() throws Exception {
        open(groupB, subjectY, lecture);

        view(R.id.journalTabsClose).performClick();
        runAllTasks();

        assertEquals(View.GONE, view(R.id.journalTabs).getVisibility());
        assertEquals(View.VISIBLE, view(R.id.journalTabsMessage).getVisibility());
        assertFalse(prefs().getBoolean(PrefsManager.PREFS_JOURNAL_TABS_SHOWN, true));
        assertFalse(optionsMenu().findItem(R.id.menu_journal_tabs).isChecked());

        // The message goes by itself
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(
                JournalTabs.MESSAGE_MILLIS));
        assertEquals(View.GONE, view(R.id.journalTabsMessage).getVisibility());

        // Still hidden after a restart
        controller.pause().stop().destroy();
        start();
        assertEquals(View.GONE, view(R.id.journalTabs).getVisibility());
    }

    @Test
    public void undo_showsTheStripAgain() throws Exception {
        open(groupB, subjectY, lecture);
        view(R.id.journalTabsClose).performClick();
        runAllTasks();

        view(R.id.journalTabsUndo).performClick();
        runAllTasks();

        assertEquals(View.VISIBLE, view(R.id.journalTabs).getVisibility());
        assertEquals(View.GONE, view(R.id.journalTabsMessage).getVisibility());
        assertTrue(prefs().getBoolean(PrefsManager.PREFS_JOURNAL_TABS_SHOWN, false));
        assertTrue(optionsMenu().findItem(R.id.menu_journal_tabs).isChecked());
    }

    @Test
    public void menuItem_hidesAndShowsTheStrip() throws Exception {
        open(groupB, subjectY, lecture);
        assertTrue(optionsMenu().findItem(R.id.menu_journal_tabs).isChecked());

        fragment().onOptionsItemSelected(optionsMenu().findItem(R.id.menu_journal_tabs));
        runAllTasks();
        assertEquals(View.GONE, view(R.id.journalTabs).getVisibility());
        assertEquals("no message: the user chose it in the menu",
                     View.GONE, view(R.id.journalTabsMessage).getVisibility());

        fragment().onOptionsItemSelected(optionsMenu().findItem(R.id.menu_journal_tabs));
        runAllTasks();
        assertEquals(View.VISIBLE, view(R.id.journalTabs).getVisibility());
        assertTrue(optionsMenu().findItem(R.id.menu_journal_tabs).isChecked());
    }

    //============================= Helpers ========================================================

    @Test
    public void blankRedrawnByTheStyleEditor_tabsAreNotLoadedAgain() {
        open(groupB, subjectY, lecture);
        Button first = tab(0);

        fragment().refreshBlank(
                new DimensionsContainer(activity).loadCurrentDimensionProfile());
        idle();

        assertTrue("nothing is loaded for a redraw", tasks.isEmpty());
        assertSame("the tabs are not built again", first, tab(0));
        assertEquals(View.VISIBLE, view(R.id.journalTabs).getVisibility());
    }

    private static long[] journal(List<long[]> journals, long groupId, long subjectId) {
        for (long[] j : journals) if (j[0] == groupId && j[1] == subjectId) return j;
        return null;
    }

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
        ViewGroup tabs = (ViewGroup) view(R.id.journalTabsList);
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
