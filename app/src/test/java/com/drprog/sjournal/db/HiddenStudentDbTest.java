package com.drprog.sjournal.db;

import android.content.Context;

import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A student hidden from a semester of a group: listed, with their marks, in the semesters
 * before; not listed from that semester on, where their marks are kept but not counted.
 * A student who joined in a semester is the same from the other end: not listed before it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class HiddenStudentDbTest {
    private Context context;
    private SQLiteJournalHelper db;
    private long group;
    private long other;
    private long subject;
    private long type;
    private long potter;
    private long granger;
    private long class1;
    private long class2;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        db = SQLiteJournalHelper.getWritableInstance(context);
        group = db.groups.insert(new StudyGroup(null, "IT-11"));
        other = db.groups.insert(new StudyGroup(null, "IT-12"));
        subject = db.subjects.insert(new StudySubject(null, "Math", "Math", -1));
        type = db.classTypes.insert(new StudyClassType(null, "Lab", "Lab", -1));
        potter = student("Potter", group, other);
        granger = student("Granger", group);
        class1 = studyClass(1);
        class2 = studyClass(2);
        for (long c : new long[]{class1, class2}) {
            db.marks.insert(new StudyMark(potter, c, StudyMark.TYPE_ABSENT));
            db.marks.insert(new StudyMark(null, granger, c, StudyMark.TYPE_MARK, 5, null, null));
        }
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    private long student(String last, long... groups) {
        long id = db.students.insert(new Student(null, last, "A", null, null, null, null, null));
        for (long g : groups) db.students.insertStudentInGroup(id, g);
        return id;
    }

    private long studyClass(int semester) {
        return db.classes.insert(new StudyClass(null, semester, group, subject, type,
                                                "2026-0" + semester + "-01", null, "L", null,
                                                null, null));
    }

    private List<String> listed(long groupId, int semester) {
        List<String> names = new ArrayList<String>();
        for (Student s : db.students.getStudentsByGroupId(groupId, semester)) {
            names.add(s.getLastName());
        }
        return names;
    }

    private List<Long> studentsWithMarks(List<StudyMark> marks) {
        List<Long> ids = new ArrayList<Long>();
        for (StudyMark mark : marks) ids.add(mark.getStudentId());
        Collections.sort(ids);
        return ids;
    }

    @Test
    public void nobodyHidden_everyoneIsListedInEverySemester() {
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 1));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 7));
        assertTrue(db.students.getHiddenStudents(group).isEmpty());
        assertNull(db.students.getLeftSemester(potter, group));
    }

    @Test
    public void hidden_isListedBeforeTheSemester_notFromItOn_andStaysInTheOtherGroup() {
        assertEquals(1, db.students.hideStudentInGroup(potter, group, 2));

        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 1));
        assertEquals(Arrays.asList("Granger"), listed(group, 2));
        assertEquals(Arrays.asList("Granger"), listed(group, 3));
        assertEquals("another group lists them as before", Arrays.asList("Potter"),
                     listed(other, 2));
        assertEquals("still a member", 2, db.students.getStudentsByGroupId(group).size());
        assertEquals(1, db.students.getHiddenStudents(group).size());
        assertEquals(Long.valueOf(potter), db.students.getHiddenStudents(group).get(0).getId());
        assertTrue(db.students.getHiddenStudents(other).isEmpty());
        assertEquals(Integer.valueOf(2), db.students.getLeftSemester(potter, group));
        assertNull(db.students.getLeftSemester(potter, other));
    }

    @Test
    public void marksOfTheHidden_areKept_shownBeforeTheSemester_notFromItOn() {
        db.students.hideStudentInGroup(potter, group, 2);

        assertNotNull("kept in the DB", db.marks.get(potter, class2));
        assertEquals(Arrays.asList(potter, granger),
                     studentsWithMarks(db.marks.getMarks(group, subject, type, 1)));
        assertEquals(Arrays.asList(granger),
                     studentsWithMarks(db.marks.getMarks(group, subject, type, 2)));
        assertEquals(Arrays.asList(potter, granger),
                     studentsWithMarks(db.marks.getMarks(group, class1)));
        assertEquals(Arrays.asList(granger),
                     studentsWithMarks(db.marks.getMarks(group, class2)));
        assertEquals("the absence before they left counts", 1,
                     db.marks.getAbsentNumInClass(group, class1));
        assertEquals(0, db.marks.getAbsentNumInClass(group, class2));
    }

    @Test
    public void hasMarksFromSemester_isOfThisGroupFromTheSemesterOn() {
        assertTrue(db.marks.hasMarksFromSemester(group, potter, 1));
        assertTrue(db.marks.hasMarksFromSemester(group, potter, 2));
        assertFalse(db.marks.hasMarksFromSemester(group, potter, 3));
        assertFalse(db.marks.hasMarksFromSemester(other, potter, 1));
    }

    @Test
    public void returned_isListedWithTheMarksAgain() {
        db.students.hideStudentInGroup(potter, group, 2);
        assertEquals(1, db.students.returnStudentToGroup(potter, group));

        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 2));
        assertTrue(db.students.getHiddenStudents(group).isEmpty());
        assertEquals(1, db.marks.getAbsentNumInClass(group, class2));
        assertEquals(2, db.marks.getMarks(group, subject, type, 2).size());
    }

    @Test
    public void hiddenLeader_isNoLongerTheLeader_ofThatGroupOnly() {
        db.groups.setLeader(group, potter);
        db.groups.setLeader(other, potter);
        db.students.hideStudentInGroup(potter, group, 2);
        assertNull(db.groups.get(group).getLeaderId());
        assertEquals(Long.valueOf(potter), db.groups.get(other).getLeaderId());

        db.groups.setLeader(group, granger);
        db.students.hideStudentInGroup(potter, group, 3);
        assertEquals("someone else stays", Long.valueOf(granger),
                     db.groups.get(group).getLeaderId());
    }

    @Test
    public void groupsSetAgain_keepTheHiddenHidden_andAddAndRemoveTheRest() {
        long third = db.groups.insert(new StudyGroup(null, "IT-13"));
        db.students.hideStudentInGroup(potter, group, 2);

        db.students.setGroupsOfStudent(potter, Arrays.asList(group, third));

        assertEquals(Integer.valueOf(2), db.students.getLeftSemester(potter, group));
        assertTrue(listed(other, 1).isEmpty());
        assertEquals(Arrays.asList("Potter"), listed(third, 1));
        assertEquals("one membership per group", 2,
                     db.groups.getGroupsByStudentId(potter).size());
    }

    @Test
    public void joinedLate_isListedFromTheSemesterOn_notBefore_andInTheOtherGroupAsBefore() {
        assertNull(db.students.getJoinedSemester(potter, group));
        assertEquals(1, db.students.setJoinedSemester(potter, group, 2));

        assertEquals(Arrays.asList("Granger"), listed(group, 1));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 2));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 3));
        assertEquals(Arrays.asList("Potter"), listed(other, 1));
        assertEquals("still a member", 2, db.students.getStudentsByGroupId(group).size());
        assertEquals(Integer.valueOf(2), db.students.getJoinedSemester(potter, group));
        assertNull(db.students.getJoinedSemester(potter, other));
        assertNull(db.students.getLeftSemester(potter, group));
        assertEquals("in the list of the hidden, to be returned", Long.valueOf(potter),
                     db.students.getHiddenStudents(group).get(0).getId());
        assertTrue(db.students.getHiddenStudents(other).isEmpty());
    }

    @Test
    public void marksBeforeTheyJoined_areKept_notShownNorCounted() {
        db.students.setJoinedSemester(potter, group, 2);

        assertNotNull("kept in the DB", db.marks.get(potter, class1));
        assertEquals(Arrays.asList(granger),
                     studentsWithMarks(db.marks.getMarks(group, subject, type, 1)));
        assertEquals(Arrays.asList(potter, granger),
                     studentsWithMarks(db.marks.getMarks(group, subject, type, 2)));
        assertEquals(Arrays.asList(granger),
                     studentsWithMarks(db.marks.getMarks(group, class1)));
        assertEquals(Arrays.asList(potter, granger),
                     studentsWithMarks(db.marks.getMarks(group, class2)));
        assertEquals(0, db.marks.getAbsentNumInClass(group, class1));
        assertEquals(1, db.marks.getAbsentNumInClass(group, class2));
    }

    @Test
    public void hasMarksBeforeSemester_isOfThisGroupBeforeTheSemester() {
        assertFalse(db.marks.hasMarksBeforeSemester(group, potter, 1));
        assertTrue(db.marks.hasMarksBeforeSemester(group, potter, 2));
        assertTrue(db.marks.hasMarksBeforeSemester(group, potter, 3));
        assertFalse(db.marks.hasMarksBeforeSemester(other, potter, 3));
    }

    @Test
    public void joinedInSemester1_isThereFromTheStart() {
        db.students.setJoinedSemester(potter, group, 3);
        db.students.setJoinedSemester(potter, group, 1);

        assertNull(db.students.getJoinedSemester(potter, group));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 1));
        assertTrue(db.students.getHiddenStudents(group).isEmpty());
    }

    @Test
    public void joinedAndLeft_isListedInBetween_andReturnedToEverySemester() {
        db.students.setJoinedSemester(potter, group, 2);
        db.students.hideStudentInGroup(potter, group, 4);

        assertEquals(Arrays.asList("Granger"), listed(group, 1));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 2));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 3));
        assertEquals(Arrays.asList("Granger"), listed(group, 4));
        assertEquals(1, db.students.getHiddenStudents(group).size());

        assertEquals(1, db.students.returnStudentToGroup(potter, group));
        assertNull(db.students.getJoinedSemester(potter, group));
        assertNull(db.students.getLeftSemester(potter, group));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 1));
        assertEquals(Arrays.asList("Granger", "Potter"), listed(group, 4));
        assertTrue(db.students.getHiddenStudents(group).isEmpty());
    }

    @Test
    public void groupsSetAgain_keepTheSemesterTheyJoinedIn() {
        db.students.setJoinedSemester(potter, group, 2);

        db.students.setGroupsOfStudent(potter, Arrays.asList(group));

        assertEquals(Integer.valueOf(2), db.students.getJoinedSemester(potter, group));
    }

    @Test
    public void anOlderDb_getsTheColumn_withNobodyHidden() throws Exception {
        TestDb.resetHelpers();
        TestDb.installSampleDb(context); // version 3
        db = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup g = db.groups.getAll(null).get(0);
        List<Student> all = db.students.getStudentsByGroupId(g.getId());
        assertFalse(all.isEmpty());
        assertTrue(db.students.getHiddenStudents(g.getId()).isEmpty());
        assertEquals(all.size(),
                     db.students.getStudentsByGroupId(g.getId(), g.getSemester()).size());

        db.students.hideStudentInGroup(all.get(0).getId(), g.getId(), g.getSemester());
        assertEquals(all.size() - 1,
                     db.students.getStudentsByGroupId(g.getId(), g.getSemester()).size());
        db.students.setJoinedSemester(all.get(1).getId(), g.getId(), g.getSemester() + 1);
        assertEquals(all.size() - 2,
                     db.students.getStudentsByGroupId(g.getId(), g.getSemester()).size());
    }
}
