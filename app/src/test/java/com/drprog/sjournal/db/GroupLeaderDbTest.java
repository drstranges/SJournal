package com.drprog.sjournal.db;

import android.content.Context;

import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

/** The group leader: one student of the group, or none. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class GroupLeaderDbTest {
    private Context context;
    private SQLiteJournalHelper db;
    private long group;
    private long other;
    private long potter;
    private long granger;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        db = SQLiteJournalHelper.getWritableInstance(context);
        group = db.groups.insert(new StudyGroup(null, "IT-11"));
        other = db.groups.insert(new StudyGroup(null, "IT-12"));
        potter = student("Potter", group, other);
        granger = student("Granger", group);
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

    private Long leaderOf(long groupId) {
        return db.groups.get(groupId).getLeaderId();
    }

    @Test
    public void aNewGroup_hasNoLeader_andANewLeaderReplacesTheOldOne() {
        assertNull(leaderOf(group));
        db.groups.setLeader(group, potter);
        assertEquals(Long.valueOf(potter), leaderOf(group));
        assertNull("only in the group set", leaderOf(other));

        db.groups.setLeader(group, granger);
        assertEquals(Long.valueOf(granger), leaderOf(group));

        db.groups.setLeader(group, null);
        assertNull(leaderOf(group));
    }

    @Test
    public void renamingTheGroupOrTheNextSemester_keepsTheLeader() {
        db.groups.setLeader(group, potter);
        StudyGroup renamed = new StudyGroup(group, "IT-21");
        renamed.setSemester(2);
        db.groups.update(group, renamed);
        assertEquals(Long.valueOf(potter), leaderOf(group));
    }

    @Test
    public void takenOutOfTheGroup_isNoLongerItsLeader_butStaysTheOtherGroups() {
        db.groups.setLeader(group, potter);
        db.groups.setLeader(other, potter);
        db.students.deleteStudentFromGroup(potter, group);
        assertNull(leaderOf(group));
        assertEquals(Long.valueOf(potter), leaderOf(other));
    }

    @Test
    public void groupsChangedInTheStudentDialog_keepTheLeaderOfTheGroupsStillIn() {
        db.groups.setLeader(group, potter);
        db.groups.setLeader(other, potter);
        // The student dialog takes the student out of every group, then puts them back
        db.students.deleteStudentFromAllGroup(potter);
        db.students.insertStudentInGroup(potter, other);
        db.groups.clearLeadersOutsideGroups();
        assertNull(leaderOf(group));
        assertEquals(Long.valueOf(potter), leaderOf(other));
    }

    @Test
    public void deletedStudent_isNoLongerTheLeader() {
        db.groups.setLeader(group, granger);
        db.students.delete(granger);
        assertNull(leaderOf(group));
    }

    @Test
    public void anOlderDb_getsTheColumn_withNoLeaders() throws Exception {
        TestDb.resetHelpers();
        TestDb.installSampleDb(context); // version 3
        db = SQLiteJournalHelper.getWritableInstance(context);
        List<StudyGroup> groups = db.groups.getAll(null);
        assertFalse(groups.isEmpty());
        for (StudyGroup g : groups) assertNull(g.getLeaderId());

        long groupId = groups.get(0).getId();
        long studentId = db.students.getStudentsByGroupId(groupId).get(0).getId();
        db.groups.setLeader(groupId, studentId);
        assertEquals(Long.valueOf(studentId), leaderOf(groupId));
        db.students.delete(studentId);
        assertNull("the key added by the upgrade works too", leaderOf(groupId));
    }
}
