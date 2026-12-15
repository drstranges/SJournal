package com.drprog.sjournal.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteCursorDriver;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteQuery;

import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.utils.SQLBaseTable;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** A cursor is closed even when reading a row throws. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CursorCloseTest {

    private final FailingCursorFactory factory = new FailingCursorFactory();
    private SQLiteDatabase db;
    private final TableGroups groups = new TableGroups();
    private final TableSubjects subjects = new TableSubjects();
    private final TableClassTypes classTypes = new TableClassTypes();
    private final TableStudents students = new TableStudents();
    private final TableMarks marks = new TableMarks();
    private final TableRules rules = new TableRules();

    // A class with absent marks, its group etc.
    private long classId;
    private long groupId;
    private long subjectId;
    private long classTypeId;
    private int semester;
    private long studentId;
    private long entryId;
    private long ruleId;

    @Before
    public void setUp() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        File file = TestDb.copySampleDbTo(new File(context.getCacheDir(), "cursor-test.db"));
        db = SQLiteDatabase.openDatabase(file.getPath(), factory, SQLiteDatabase.OPEN_READWRITE);
        // The sample DB is of version 3: the queries read a column added since
        TableGroupManagement.addLeftSemester(db);
        TableGroupManagement.addJoinedSemester(db);
        for (SQLBaseTable<?> table : new SQLBaseTable<?>[]{groups, subjects, classTypes, students,
                marks, rules}) {
            table.onOpenDb(db);
        }
        try (Cursor cur = db.rawQuery(
                "SELECT c._id, c.GroupId, c.SubjectId, c.ClassTypeId, c.Semester, m.StudentId"
                        + " FROM Classes c JOIN Marks m ON m.ClassId = c._id WHERE m.Type = ?"
                        + " LIMIT 1", new String[]{String.valueOf(StudyMark.TYPE_ABSENT)})) {
            assertTrue("the sample DB has absent marks", cur.moveToFirst());
            classId = cur.getLong(0);
            groupId = cur.getLong(1);
            subjectId = cur.getLong(2);
            classTypeId = cur.getLong(3);
            semester = cur.getInt(4);
            studentId = cur.getLong(5);
        }
        try (Cursor cur = db.rawQuery("SELECT SummaryEntryId, RuleId FROM RuleManagement LIMIT 1",
                                      null)) {
            assertTrue("the sample DB has rules", cur.moveToFirst());
            entryId = cur.getLong(0);
            ruleId = cur.getLong(1);
        }
        // Hidden from the next semester: listed in this one, and in the list of the hidden
        TableGroupManagement.setLeftSemester(db, groupId, studentId, semester + 1);
        // And joined in this one
        TableGroupManagement.setJoinedSemester(db, groupId, studentId, semester);
        factory.cursors.clear();
        factory.failReads = true;
    }

    @After
    public void tearDown() {
        factory.failReads = false;
        db.close();
    }

    @Test
    public void baseTableQueries() {
        assertClosedOnError(() -> groups.get(groupId));
        assertClosedOnError(() -> groups.getAll(null));
        assertClosedOnError(() -> groups.getAllInColumn(TableGroups.KEY_CODE));
        assertClosedOnError(() -> groups.exists(groupId));
    }

    @Test
    public void filterQueries() {
        assertClosedOnError(() -> subjects.getAllByFilter(groupId, classTypeId));
        assertClosedOnError(() -> classTypes.getAllByFilter(subjectId, groupId));
        assertClosedOnError(() -> groups.getGroupsByStudentId(studentId));
    }

    @Test
    public void studentQueries() {
        assertClosedOnError(() -> students.getStudentsByGroupId(groupId));
        assertClosedOnError(() -> students.getStudentsByGroupId(groupId, semester));
        assertClosedOnError(() -> students.getHiddenStudents(groupId));
        assertClosedOnError(() -> students.getLeftSemester(studentId, groupId));
        assertClosedOnError(() -> students.getJoinedSemester(studentId, groupId));
        assertClosedOnError(() -> students.getAbsentList(classId));
    }

    @Test
    public void markQueries() {
        assertClosedOnError(() -> marks.getMarks(groupId, subjectId, classTypeId, semester));
        assertClosedOnError(() -> marks.getMarks(groupId, classId));
        assertClosedOnError(() -> marks.getAbsentNumInClass(groupId, classId));
        assertClosedOnError(() -> marks.hasMarksFromSemester(groupId, studentId, semester));
        assertClosedOnError(() -> marks.getAbsentNumInSemester(groupId, studentId, subjectId,
                                                               classTypeId, semester));
    }

    @Test
    public void ruleQueries() {
        assertClosedOnError(() -> rules.getRules(entryId));
        assertClosedOnError(() -> TableRuleManagement.exists(db, entryId, ruleId));
    }

    private void assertClosedOnError(Runnable query) {
        factory.cursors.clear();
        try {
            query.run();
            fail("the query should fail");
        } catch (IllegalStateException expected) {
        }
        assertFalse("a cursor was opened", factory.cursors.isEmpty());
        for (Cursor cur : factory.cursors) {
            assertTrue("the cursor is left open", cur.isClosed());
        }
    }

    /** Makes cursors whose getters throw while {@link #failReads} is set. */
    private static class FailingCursorFactory implements SQLiteDatabase.CursorFactory {
        final List<Cursor> cursors = new ArrayList<Cursor>();
        boolean failReads;

        @Override
        public Cursor newCursor(SQLiteDatabase db, SQLiteCursorDriver driver, String editTable,
                SQLiteQuery query) {
            Cursor cursor = new SQLiteCursor(driver, editTable, query) {
                @Override
                public String getString(int column) {
                    check();
                    return super.getString(column);
                }

                @Override
                public long getLong(int column) {
                    check();
                    return super.getLong(column);
                }

                @Override
                public int getInt(int column) {
                    check();
                    return super.getInt(column);
                }

                private void check() {
                    if (failReads) throw new IllegalStateException("read failed");
                }
            };
            cursors.add(cursor);
            return cursor;
        }
    }
}
