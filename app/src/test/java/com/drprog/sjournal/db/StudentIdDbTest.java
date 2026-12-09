package com.drprog.sjournal.db;

import android.content.Context;

import com.drprog.sjournal.db.entity.Student;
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

/** Student IDs, e.g. "A-1024"; in a DB of an older version, the key it had as its ID. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StudentIdDbTest {
    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context); // version 3: the key was the Student ID
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void studentsOfAnOlderDb_keepTheirIdAsText_andCanChangeIt() {
        SQLiteJournalHelper helper = SQLiteJournalHelper.getWritableInstance(context);
        List<Student> students = helper.students.getAll(null);
        assertFalse(students.isEmpty());
        for (Student student : students) {
            assertEquals(String.valueOf(student.getId()), student.getNumber());
        }

        Student student = students.get(0);
        student.setNumber("A-1024");
        helper.students.update(student.getId(), student);
        assertEquals("A-1024", helper.students.get(student.getId()).getNumber());

        student.setNumber(null);
        helper.students.update(student.getId(), student);
        assertNull("taken off", helper.students.get(student.getId()).getNumber());
    }
}
