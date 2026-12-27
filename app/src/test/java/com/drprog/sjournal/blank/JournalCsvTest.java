package com.drprog.sjournal.blank;

import android.content.Context;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** A journal as CSV: what the blank shows, a row per student. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class JournalCsvTest {
    private Context context;
    private SQLiteJournalHelper db;
    private long group;
    private long subject;
    private long lab;
    private long potter;
    private long granger;
    private long l1;
    private long l2;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        db = SQLiteJournalHelper.getWritableInstance(context);
        group = db.groups.insert(new StudyGroup(null, "IT-11"));
        subject = db.subjects.insert(new StudySubject(null, "Mathematics", "Math", -1));
        lab = db.classTypes.insert(new StudyClassType(null, "Laboratory", "Lab", -1));
        potter = student("Potter", "Harry", "James", "A-1024");
        granger = student("Granger", "Hermione", null, null);
        l1 = db.classes.insert(new StudyClass(null, 1, group, subject, lab, "2026-09-01", null,
                                              "L1", null, null, null));
        l2 = db.classes.insert(new StudyClass(null, 1, group, subject, lab, "2026-09-08", null,
                                              null, null, null, null));
        db.marks.insert(new StudyMark(null, potter, l1, StudyMark.TYPE_MARK, 5, null, null));
        db.marks.insert(new StudyMark(potter, l2, StudyMark.TYPE_ABSENT));
        db.marks.insert(new StudyMark(null, granger, l1, StudyMark.TYPE_SYMBOL, null, "ok; \"!\"",
                                      null));
        db.marks.insert(new StudyMark(null, granger, l2, StudyMark.TYPE_ABSENT, null, "нп", null));
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    private long student(String last, String first, String middle, String id) {
        Student student = new Student(null, last, first, middle, null, null, null, null);
        student.setNumber(id);
        long studentId = db.students.insert(student);
        db.students.insertStudentInGroup(studentId, group);
        return studentId;
    }

    @Test
    public void marks_aRowPerStudent_thenTheAbsencesOfEachClass() {
        List<String> lines = csv(false);

        assertEquals("IT-11;Math - Mathematics;Lab;Semester 1", lines.get(0));
        assertEquals("No.;Student ID;Last Name;First Name;Middle Name;L1 2026-09-01;2026-09-08;"
                             + "Absences", lines.get(1));
        // Sorted by last name, as in the journal
        assertEquals("a symbol with ; and quotes is quoted",
                     "1;;Granger;Hermione;;\"ok; \"\"!\"\"\";нп;1", lines.get(2));
        assertEquals("2;A-1024;Potter;Harry;James;5;a;1", lines.get(3));
        assertEquals(";;;;Absent;0;2", lines.get(4));
        assertEquals(5, lines.size());
    }

    @Test
    public void rating_pointsOfEachColumn_thenTheResultAndTheAverage() {
        db.summaryEntries.insert(new SummaryEntry(1, group, subject, lab, l1));
        db.marks.insert(new StudyMark(null, granger, l2, StudyMark.TYPE_MARK, 4, null, null));
        db.summaryEntries.insert(new SummaryEntry(1, group, subject, lab, l2));

        List<String> lines = csv(true);

        assertEquals("IT-11;Math - Mathematics;Rating;Semester 1", lines.get(0));
        assertEquals("No.;Student ID;Last Name;First Name;Middle Name;L1;"
                             + ClassColumns.formatDate(context, "2026-09-08") + ";Results;Avg;Final",
                     lines.get(1));
        // A symbol with no rule and an absence have no points, as on screen
        assertEquals("1;;Granger;Hermione;;;4;4;4.0;4", lines.get(2));
        assertEquals("2;A-1024;Potter;Harry;James;5;;5;5.0;5", lines.get(3));
    }

    @Test
    public void rating_withoutTheAverageColumn_whenItIsOff() {
        db.summaryEntries.insert(new SummaryEntry(1, group, subject, lab, l1));
        PrefsManager.getInstance(context).getPrefs().edit()
                .putBoolean(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, false).commit();

        List<String> lines = csv(true);

        assertEquals("No.;Student ID;Last Name;First Name;Middle Name;L1;Results;Final", lines.get(1));
        assertEquals("2;A-1024;Potter;Harry;James;5;5;5", lines.get(3));
    }

    @Test
    public void finalGrades_aColumnPerSemester_thenTheColumnsAdded() {
        db.summaryEntries.insert(new SummaryEntry(1, group, subject, lab, l1));
        com.drprog.sjournal.db.entity.FinalColumn exam =
                new com.drprog.sjournal.db.entity.FinalColumn(
                        group, subject, null, "Exam", 0, null, null);
        db.finalColumns.add(exam);
        db.finalGrades.set(group, subject, potter, exam.key(), "pass; \"ok\"");
        db.finalGrades.set(group, subject, granger, "S1", "4");

        BlankData data = BlankData.load(context, group, subject, lab, BlankData.Type.FINAL);
        List<String> lines = Arrays.asList(JournalCsv.of(context, data).split("\r\n"));

        assertEquals("IT-11;Math - Mathematics;Final grades;Semester 1", lines.get(0));
        assertEquals("No.;Student ID;Last Name;First Name;Middle Name;Semester 1;Exam",
                     lines.get(1));
        assertEquals("1;;Granger;Hermione;;4;", lines.get(2));
        assertEquals("2;A-1024;Potter;Harry;James;5;\"pass; \"\"ok\"\"\"", lines.get(3));
        assertEquals(4, lines.size());
    }

    @Test
    public void theGroupLeader_isNamedInTheFirstLine() {
        db.groups.setLeader(group, potter);

        assertEquals("IT-11;Math - Mathematics;Lab;Semester 1;Group leader: Potter Harry",
                     csv(false).get(0));
        assertEquals("the rows stay as they were", "2;A-1024;Potter;Harry;James;5;a;1",
                     csv(false).get(3));
    }

    @Test
    public void field_quotedOnlyIfItNeedsIt() {
        assertEquals("Potter", JournalCsv.field("Potter"));
        assertEquals("1,5", JournalCsv.field("1,5"));
        assertEquals("\"a;b\"", JournalCsv.field("a;b"));
        assertEquals("\"two\nlines\"", JournalCsv.field("two\nlines"));
        assertEquals("", JournalCsv.field(null));
    }

    private List<String> csv(boolean isSummary) {
        BlankData data = BlankData.load(context, group, subject, lab, isSummary);
        String csv = JournalCsv.of(context, data);
        assertEquals("lines end with CRLF", true, csv.endsWith("\r\n"));
        return Arrays.asList(csv.split("\r\n"));
    }
}
