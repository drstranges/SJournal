package com.drprog.sjournal.dialogs;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.SQLiteJournalHelper;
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

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ImportStudentsTest {

    private Context context;
    private SQLiteJournalHelper dbHelper;
    private long groupId;
    private int studentsBefore;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        groupId = dbHelper.groups.insert(new StudyGroup(null, "Нова група"));
        studentsBefore = dbHelper.students.getAll(null).size();
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void importsValidNewStudentsIntoGroup() {
        List<Student> students = newStudents(30);
        Student existing = dbHelper.students.getAll(null).get(0);
        students.add(new Student(existing.getId(), "Вже", "Є", null, null, null, null, null));
        students.add(new Student(null, "", "Без прізвища", null, null, null, null, null));
        students.add(new Student(777001L, "Коваль", "Ірина", null, null, null, null, null));

        ImportDialog.ImportResult result = importStudents(students, new Progress());

        assertEquals(31, result.numImported);
        assertEquals(30, result.numGeneratedId);
        assertEquals(31, dbHelper.students.getStudentsByGroupId(groupId).size());
        assertEquals(studentsBefore + 31, dbHelper.students.getAll(null).size());
        assertFalse(dbHelper.isFrozen());
    }

    @Test
    public void reportsProgressForEveryRecord() {
        Progress progress = new Progress();

        importStudents(newStudents(12), progress);

        assertEquals(12, progress.lastProgress);
    }

    @Test
    public void cancelled_keepsStudentsImportedSoFar() {
        Progress progress = new Progress();
        progress.cancelAfter = 5;

        ImportDialog.ImportResult result = importStudents(newStudents(20), progress);

        assertEquals(5, result.numImported);
        assertEquals(5, dbHelper.students.getStudentsByGroupId(groupId).size());
        assertFalse(dbHelper.isFrozen());
    }

    @Test
    public void failure_importsNothingAndReleasesDb() {
        Progress progress = new Progress();
        progress.failAfter = 7;

        try {
            importStudents(newStudents(20), progress);
            fail("The failure should be passed on");
        } catch (IllegalStateException expected) {
            // ok
        }

        assertEquals(0, dbHelper.students.getStudentsByGroupId(groupId).size());
        assertEquals(studentsBefore, dbHelper.students.getAll(null).size());
        assertFalse("a failed import must not keep the DB frozen", dbHelper.isFrozen());
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        assertFalse(db.inTransaction());
        dbHelper.close();
        assertFalse("close is not deferred forever", db.isOpen());
    }

    @Test
    public void groupDeletedDuringImport_leavesNoStudentsWithoutGroup() {
        dbHelper.groups.delete(groupId);

        ImportDialog.ImportResult result = importStudents(newStudents(3), new Progress());

        assertEquals(0, result.numImported);
        assertEquals(studentsBefore, dbHelper.students.getAll(null).size());
    }

    @Test
    public void runsInOneTransaction() {
        Progress progress = new Progress();
        progress.checkTransaction = dbHelper.getWritableDatabase();

        importStudents(newStudents(3), progress);

        assertTrue(progress.alwaysInTransaction);
    }

    private ImportDialog.ImportResult importStudents(List<Student> students, Progress progress) {
        return ImportDialog.importStudents(dbHelper, students, groupId, progress);
    }

    private static List<Student> newStudents(int count) {
        List<Student> students = new ArrayList<Student>();
        for (int i = 0; i < count; i++) {
            students.add(new Student(null, "Прізвище" + i, "Ім'я" + i, null, null, null, null,
                                     null));
        }
        return students;
    }

    private static class Progress implements ImportDialog.ImportProgress {
        int lastProgress;
        int cancelAfter = Integer.MAX_VALUE;
        int failAfter = Integer.MAX_VALUE;
        SQLiteDatabase checkTransaction;
        boolean alwaysInTransaction = true;

        @Override
        public boolean isCancelled() {
            return lastProgress >= cancelAfter;
        }

        @Override
        public void onProgress(int processed) {
            lastProgress = processed;
            if (checkTransaction != null && !checkTransaction.inTransaction()) {
                alwaysInTransaction = false;
            }
            if (processed >= failAfter) throw new IllegalStateException("DB failure");
        }
    }
}
