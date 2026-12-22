package com.drprog.sjournal.blank;

import android.app.Fragment;
import android.content.ContentValues;
import android.content.Context;
import android.os.Looper;
import android.widget.GridView;
import android.widget.ListAdapter;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableGroups;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.GroupChoiceFragment;
import com.drprog.sjournal.dialogs.SubjectChoiceFragment;
import com.drprog.sjournal.dialogs.utils.BaseChoiceAdapter;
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
import static org.robolectric.Shadows.shadowOf;

/**
 * What the group, subject and class type panels offer: what has classes this semester, with
 * More for the rest; everything, without More, until there are such classes.
 *
 * <p>In the sample, КН-21 is in its 2nd semester, with classes in 5 of the 10 subjects, and in
 * 3 of the 4 class types for ВМ.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ChoicePanelsTest {

    private static final long KN21 = 1L;
    private static final long VM = 1L;
    private static final String MORE = "More";
    private static final String ADD = "Add";

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private MainActivity activity;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        BackgroundTasks.setExecutor(tasks::add);
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void noGroupsYet_onlyAdd() {
        start();
        List<String> tiles = tiles(GroupChoiceFragment.newInstance(
                fragment(), BlankFragment.CODE_DIALOG_CHOICE_GROUP, null, null));
        assertEquals(List.of(ADD), tiles);
    }

    @Test
    public void groupWithClassesThisSemester_showsItsSubjectsAndMore() throws Exception {
        TestDb.installSampleDb(context);
        start();
        List<String> tiles = subjectTiles(KN21);
        assertEquals(tiles.toString(), 5 + 2, tiles.size());
        assertEquals(MORE, tiles.get(5));
        assertEquals(ADD, tiles.get(6));
    }

    @Test
    public void groupWithoutClasses_showsAllSubjects() throws Exception {
        TestDb.installSampleDb(context);
        long groupId = db().groups.insert(new StudyGroup(null, "NEW-1"));
        start();
        List<String> tiles = subjectTiles(groupId);
        assertEquals(tiles.toString(), 10 + 1, tiles.size());
        assertEquals(ADD, tiles.get(10));
    }

    @Test
    public void classesOfPastSemestersOnly_showsAllSubjects() throws Exception {
        TestDb.installSampleDb(context);
        ContentValues values = new ContentValues();
        values.put(TableGroups.KEY_SEMESTER, 3);
        db().getWritableDatabase().update(TableGroups.TABLE_NAME, values,
                                          TableGroups.KEY_ID + " = " + KN21, null);
        start();
        assertEquals(10 + 1, subjectTiles(KN21).size());
    }

    @Test
    public void pairWithClasses_showsItsClassTypesAndMore() throws Exception {
        TestDb.installSampleDb(context);
        start();
        List<String> tiles = tiles(ClassTypeChoiceFragment.newInstance(
                fragment(), BlankFragment.CODE_DIALOG_CHOICE_CLASS_TYPE, VM, KN21));
        assertEquals(tiles.toString(), 2 + 3 + 2, tiles.size());
        assertEquals("Rating after the class types", "-3", tiles.get(3));
        assertEquals("then Final grades", "-4", tiles.get(4));
        assertEquals(MORE, tiles.get(5));
    }

    @Test
    public void pairWithoutClasses_showsAllClassTypes() throws Exception {
        TestDb.installSampleDb(context);
        long groupId = db().groups.insert(new StudyGroup(null, "NEW-1"));
        start();
        List<String> tiles = tiles(ClassTypeChoiceFragment.newInstance(
                fragment(), BlankFragment.CODE_DIALOG_CHOICE_CLASS_TYPE, VM, groupId));
        assertEquals(tiles.toString(), 2 + 4 + 1, tiles.size());
        assertEquals("Rating after the class types", "-3", tiles.get(4));
        assertEquals("then Final grades", "-4", tiles.get(5));
        assertEquals(ADD, tiles.get(6));
    }

    @Test
    public void groupsOfASubject_withClassesThisSemester_andMore() throws Exception {
        TestDb.installSampleDb(context);
        long subjectId = db().subjects.getAllWithCurrentClasses(KN21, null).get(0).getId();
        start();
        List<String> tiles = tiles(GroupChoiceFragment.newInstance(
                fragment(), BlankFragment.CODE_DIALOG_CHOICE_GROUP, subjectId, null));
        int groups = db().groups.getAllWithCurrentClasses(subjectId, null).size();
        assertEquals(tiles.toString(), groups + 2, tiles.size());
        assertEquals(MORE, tiles.get(groups));
    }

    //============================= Helpers ========================================================

    private List<String> subjectTiles(long groupId) {
        return tiles(SubjectChoiceFragment.newInstance(
                fragment(), BlankFragment.CODE_DIALOG_CHOICE_SUBJECT, groupId, null));
    }

    /** The panel's tiles: an item's id, or More and Add. */
    private List<String> tiles(Fragment panel) {
        activity.getFragmentManager().beginTransaction()
                .add(R.id.dialogContainer, panel, "panel").commitNow();
        idle();
        ListAdapter adapter = ((GridView) panel.getView().findViewById(R.id.grid1)).getAdapter();
        List<String> tiles = new ArrayList<String>();
        for (int i = 0; i < adapter.getCount(); i++) {
            long id = adapter.getItemId(i);
            tiles.add(id == BaseChoiceAdapter.TYPE_MORE ? MORE
                              : id == BaseChoiceAdapter.TYPE_ADD ? ADD : String.valueOf(id));
        }
        return tiles;
    }

    private SQLiteJournalHelper db() {
        return SQLiteJournalHelper.getWritableInstance(context);
    }

    private void start() {
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }

    private BlankFragment fragment() {
        return (BlankFragment) activity.getFragmentManager().findFragmentByTag(BlankFragment.TAG);
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }
}
