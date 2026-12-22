package com.drprog.sjournal.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.widget.LinearLayout;

import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.testutil.V2Db;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SQLiteJournalHelperUpgradeTest {

    private Context context;
    private File dbFile;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        context.deleteDatabase(SQLiteJournalHelper.DB_NAME);
        dbFile = context.getDatabasePath(SQLiteJournalHelper.DB_NAME);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void upgradeFromV2_keepsAllData() {
        V2Db.create(dbFile, 2);

        SQLiteDatabase db = SQLiteJournalHelper.getWritableInstance(context).getWritableDatabase();

        assertEquals(SQLiteJournalHelper.DB_VERSION, db.getVersion());
        assertEquals(V2Db.GROUPS, count(db, "Groups"));
        assertEquals(V2Db.STUDENTS, count(db, "Students"));
        assertEquals(V2Db.GROUP_MEMBERS, count(db, "GroupManagement"));
        assertEquals(V2Db.SUBJECTS, count(db, "Subjects"));
        assertEquals(V2Db.CLASSES, count(db, "Classes"));
        assertEquals(V2Db.MARKS, count(db, "Marks where Type = " + StudyMark.TYPE_MARK));
        assertEquals(V2Db.SYMBOLS, count(db, "Marks where Type = " + StudyMark.TYPE_SYMBOL));
        assertEquals(V2Db.ABSENCES, count(db, "Marks where Type = " + StudyMark.TYPE_ABSENT));
        assertEquals(1, count(db, "Students where LastName = 'O''Brien'"));
        assertEquals(0, count(db, "sqlite_master where name like 'old%' or name = 'Profiles'"));
    }

    @Test
    public void upgradeFromV2_convertsClasses() {
        V2Db.create(dbFile, 2);

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);

        StudyClass first = dbHelper.classes.get(1L);
        assertEquals("2014-09-05", first.getDate());
        assertEquals("Л1", first.getAbbr());
        assertNull("RowColor 0 meant no color", first.getRowColor());
        StudyClass second = dbHelper.classes.get(2L);
        assertEquals(Integer.valueOf(-16711936), second.getRowColor());
        assertEquals("Нотатка", second.getNote());
        assertEquals(0, count(dbHelper.getWritableDatabase(), "Classes where Abbr is null"));
    }

    @Test
    public void upgradeFromV2_addsDefaultClassTypes() {
        V2Db.create(dbFile, 2);

        List<StudyClassType> types =
                SQLiteJournalHelper.getWritableInstance(context).classTypes.getAll(null);

        assertEquals(3, types.size());
        assertClassType(types, 0, "Les", "Lesson");
        assertClassType(types, 1, "Pr", "Practice work");
        assertClassType(types, 2, "Lab", "Laboratory work");
    }

    @Test
    @Config(qualifiers = "uk")
    public void upgradeFromV2_addsTranslatedClassTypes() {
        V2Db.create(dbFile, 2);

        List<StudyClassType> types =
                SQLiteJournalHelper.getWritableInstance(context).classTypes.getAll(null);

        assertClassType(types, 0, "Лк", "Лекція");
        assertClassType(types, 1, "Пз", "Практичне заняття");
        assertClassType(types, 2, "Лб", "Лабораторна робота");
    }

    @Test
    public void upgradeFromV2_migratedJournalRenders() {
        V2Db.create(dbFile, 2);
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);

        for (StudyClass studyClass : dbHelper.classes.getAll(null)) {
            LinearLayout blank = TestDb.renderBlank(context, studyClass.getGroupId(),
                                                     studyClass.getSubjectId(),
                                                     studyClass.getClassTypeId(), false);
            assertNotNull("class " + studyClass.getId(), blank);
        }
    }

    @Test
    public void upgradeFromV2_savesCopyOfOldDb() {
        V2Db.create(dbFile, 2);

        SQLiteJournalHelper.getWritableInstance(context);

        List<File> copies = oldDbCopies();
        assertEquals(1, copies.size());
        assertIsV2Db(copies.get(0));
    }

    @Test
    public void upgradeFromV2_whenOldCopyExists_keepsItAndSavesNewOne() throws IOException {
        File earlierCopy = new File(context.getFilesDir(), "old_SJournalDB.db");
        earlierCopy.getParentFile().mkdirs();
        byte[] earlierContent = "an earlier copy".getBytes("UTF-8");
        try (FileOutputStream out = new FileOutputStream(earlierCopy)) {
            out.write(earlierContent);
        }
        V2Db.create(dbFile, 2);

        SQLiteJournalHelper.getWritableInstance(context);

        List<File> copies = oldDbCopies();
        assertEquals(2, copies.size());
        assertArrayEquals(earlierContent, readAll(earlierCopy));
        copies.remove(earlierCopy);
        assertIsV2Db(copies.get(0));
    }

    @Test
    public void upgradeFromV1_withV2Tables_keepsAllData() {
        V2Db.create(dbFile, 1);

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);

        assertEquals(V2Db.GROUPS, dbHelper.groups.getAll(null).size());
        assertEquals(V2Db.CLASSES, dbHelper.classes.getAll(null).size());
    }

    /** The DB of 0.12.0: the sample journal of 0.11.0 (version 3) as 0.12.0 upgraded it. */
    @Test
    public void upgradeFromV7_keepsTheJournal_andAddsHidingAndTheFinalGrades() throws IOException {
        File file = TestDb.installSampleDb(context);
        int marks;
        int memberships;
        try (SQLiteDatabase old = SQLiteDatabase.openDatabase(
                file.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
            assertEquals(3, old.getVersion());
            TableSummaryEntries.addOtherwise(old);
            TableRules.addHidden(old);
            TableStudents.addNumber(old);
            TableStudents.fillNumbersFromIds(old);
            TableGroups.addLeader(old);
            old.setVersion(7);
            marks = count(old, "Marks");
            memberships = count(old, "GroupManagement");
        }

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        assertEquals(SQLiteJournalHelper.DB_VERSION, db.getVersion());
        assertEquals(marks, count(db, "Marks"));
        assertEquals(memberships, count(db, "GroupManagement"));
        assertEquals("nobody is hidden", 0, count(db,
                "GroupManagement where LeftSemester is not null or JoinedSemester is not null"));
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        List<com.drprog.sjournal.db.entity.Student> students =
                dbHelper.students.getStudentsByGroupId(group.getId());
        assertFalse(students.isEmpty());
        assertEquals("everyone is listed in the semester", students.size(), dbHelper.students
                .getStudentsByGroupId(group.getId(), group.getSemester()).size());

        // What the upgrade added works
        long studentId = students.get(0).getId();
        dbHelper.students.hideStudentInGroup(studentId, group.getId(), group.getSemester());
        assertEquals(students.size() - 1, dbHelper.students
                .getStudentsByGroupId(group.getId(), group.getSemester()).size());
        long subjectId = dbHelper.subjects.getAll(null).get(0).getId();
        dbHelper.finalGrades.set(group.getId(), subjectId, studentId, "S1", "5");
        assertEquals(1, dbHelper.finalGrades.getGrades(group.getId(), subjectId).size());
        assertTrue(dbHelper.finalColumns.getColumns(group.getId(), subjectId).isEmpty());
    }

    @Test
    public void upgradeFromV9_addsTheFinalGrades_andKeepsTheJournal() {
        SQLiteJournalHelper v10 = SQLiteJournalHelper.getWritableInstance(context);
        long groupId = v10.groups.insert(new StudyGroup(null, "КН-21"));
        SQLiteDatabase old = v10.getWritableDatabase();
        old.execSQL("drop table FinalGrades");
        old.execSQL("drop table FinalColumns");
        old.setVersion(9);
        TestDb.resetHelpers();

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();

        assertEquals(SQLiteJournalHelper.DB_VERSION, db.getVersion());
        assertEquals(1, dbHelper.groups.getAll(null).size());
        long subjectId = dbHelper.subjects.insert(
                new com.drprog.sjournal.db.entity.StudySubject(null, "Math", "Math", -1));
        long studentId = dbHelper.students.insert(new com.drprog.sjournal.db.entity.Student(
                null, "Adams", "Ann", null, null, null, null, null));
        dbHelper.finalGrades.set(groupId, subjectId, studentId, "S1", "9");
        assertEquals(1, dbHelper.finalGrades.getGrades(groupId, subjectId).size());
        assertEquals("AVG", dbHelper.finalColumns.getSemesterSource(groupId, subjectId, 1));

        // The grades go with the student
        dbHelper.students.delete(studentId);
        assertEquals(0, dbHelper.finalGrades.getGrades(groupId, subjectId).size());
    }

    @Test
    public void upgradeFromUnknownFormat_givesWorkingJournalAndKeepsCopy() {
        dbFile.getParentFile().mkdirs();
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)) {
            db.execSQL("create table Groups (_id integer primary key, Name text)");
            db.execSQL("insert into Groups values (1, 'from version 1')");
            db.setVersion(1);
        }

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        dbHelper.groups.insert(new StudyGroup(null, "КН-21"));

        assertEquals(1, dbHelper.groups.getAll(null).size());
        List<File> copies = oldDbCopies();
        assertEquals(1, copies.size());
        try (SQLiteDatabase copy = SQLiteDatabase.openDatabase(copies.get(0).getPath(), null,
                                                               SQLiteDatabase.OPEN_READONLY)) {
            assertEquals(1, count(copy, "Groups where Name = 'from version 1'"));
        }
    }

    private static void assertClassType(List<StudyClassType> types, long id, String abbr,
            String title) {
        for (StudyClassType type : types) {
            if (type.getId() == id) {
                assertEquals(abbr, type.getAbbr());
                assertEquals(title, type.getTitle());
                return;
            }
        }
        throw new AssertionError("No class type " + id + " in " + types);
    }

    private List<File> oldDbCopies() {
        List<File> copies = new ArrayList<File>();
        File[] files = context.getFilesDir().listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().startsWith("old_SJournalDB")) copies.add(file);
            }
        }
        return copies;
    }

    private static void assertIsV2Db(File file) {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null,
                                                             SQLiteDatabase.OPEN_READONLY)) {
            assertEquals(V2Db.STUDENTS, count(db, "Students"));
            assertEquals(V2Db.GROUPS, count(db, "sGroups"));
            assertTrue(db.getVersion() <= 2);
        }
    }

    private static byte[] readAll(File file) throws IOException {
        byte[] bytes = new byte[(int) file.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            int off = 0;
            while (off < bytes.length) off += in.read(bytes, off, bytes.length - off);
        }
        return bytes;
    }

    private static int count(SQLiteDatabase db, String tableAndWhere) {
        try (Cursor cur = db.rawQuery("select count(*) from " + tableAndWhere, null)) {
            cur.moveToFirst();
            return cur.getInt(0);
        }
    }
}
