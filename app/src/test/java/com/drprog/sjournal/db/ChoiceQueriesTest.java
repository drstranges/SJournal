package com.drprog.sjournal.db;

import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.utils.BaseJournalEntity;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * What the choice panels list for what is chosen already: the groups, subjects and class types
 * with classes in their group's current semester; and, in the summary, every class type of a
 * subject and group.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ChoiceQueriesTest {

    private SQLiteJournalHelper db;
    private long groupA; // semester 1
    private long groupB; // semester 2
    private long math;
    private long physics;
    private long lab;
    private long lecture;

    @Before
    public void setUp() {
        TestDb.resetHelpers();
        db = SQLiteJournalHelper.getWritableInstance(RuntimeEnvironment.getApplication());
        groupA = group("A", 1);
        groupB = group("B", 2);
        math = db.subjects.insert(new StudySubject(null, "Mathematics", "Math", -1));
        physics = db.subjects.insert(new StudySubject(null, "Physics", "Phys", -1));
        lab = db.classTypes.insert(new StudyClassType(null, "Laboratory", "Lab", -1));
        lecture = db.classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        addClass(1, groupA, math, lab);       // A now
        addClass(2, groupA, physics, lecture); // A next semester
        addClass(2, groupB, physics, lab);    // B now
        addClass(1, groupB, math, lecture);   // B last semester
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void groups_withClassesNow() {
        assertEquals(ids(groupA, groupB), ids(db.groups.getAllWithCurrentClasses(null, null)));
        assertEquals(ids(groupA), ids(db.groups.getAllWithCurrentClasses(math, null)));
        assertEquals(ids(groupA, groupB), ids(db.groups.getAllWithCurrentClasses(null, lab)));
        assertEquals(ids(groupB), ids(db.groups.getAllWithCurrentClasses(physics, lab)));
        assertEquals("only in other semesters", ids(),
                     ids(db.groups.getAllWithCurrentClasses(null, lecture)));
    }

    @Test
    public void subjects_withClassesNow() {
        assertEquals(ids(math, physics), ids(db.subjects.getAllWithCurrentClasses(null, null)));
        assertEquals(ids(math), ids(db.subjects.getAllWithCurrentClasses(groupA, null)));
        assertEquals(ids(physics), ids(db.subjects.getAllWithCurrentClasses(groupB, lab)));
        assertEquals(ids(), ids(db.subjects.getAllWithCurrentClasses(null, lecture)));
    }

    @Test
    public void classTypes_withClassesNow() {
        assertEquals(ids(lab), ids(db.classTypes.getAllWithCurrentClasses(null, null)));
        assertEquals(ids(lab), ids(db.classTypes.getAllWithCurrentClasses(math, null)));
        assertEquals(ids(lab), ids(db.classTypes.getAllWithCurrentClasses(null, groupB)));
        assertEquals(ids(), ids(db.classTypes.getAllWithCurrentClasses(physics, groupA)));
    }

    @Test
    public void subjects_withClassesInAnySemester() {
        assertEquals(ids(math, physics), ids(db.subjects.getAllByFilter(null, null)));
        assertEquals(ids(math, physics), ids(db.subjects.getAllByFilter(groupA, null)));
        assertEquals(ids(math, physics), ids(db.subjects.getAllByFilter(null, lecture)));
        assertEquals(ids(physics), ids(db.subjects.getAllByFilter(groupA, lecture)));
    }

    @Test
    public void classTypes_withClassesInAnySemester() {
        assertEquals(ids(lab, lecture), ids(db.classTypes.getAllByFilter(null, null)));
        assertEquals(ids(lab, lecture), ids(db.classTypes.getAllByFilter(math, null)));
        assertEquals(ids(lab, lecture), ids(db.classTypes.getAllByFilter(null, groupB)));
        assertEquals(ids(lecture), ids(db.classTypes.getAllByFilter(math, groupB)));
    }

    private long group(String code, int semester) {
        StudyGroup group = new StudyGroup(null, code);
        group.setSemester(semester);
        return db.groups.insert(group);
    }

    private void addClass(int semester, long groupId, long subjectId, long classTypeId) {
        db.classes.insert(new StudyClass(null, semester, groupId, subjectId, classTypeId,
                                         "2026-09-01", null, "C", null, null, null));
    }

    private static List<Long> ids(long... ids) {
        List<Long> list = new ArrayList<Long>();
        for (long id : ids) list.add(id);
        return list;
    }

    private static List<Long> ids(List<? extends BaseJournalEntity> items) {
        List<Long> list = new ArrayList<Long>();
        for (BaseJournalEntity item : items) list.add(item.getId());
        return list;
    }
}
