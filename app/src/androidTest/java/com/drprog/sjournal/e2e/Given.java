package com.drprog.sjournal.e2e;

import android.content.Context;

import androidx.test.platform.app.InstrumentationRegistry;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.preferences.PrefsManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * What the teacher already has in the app before a test starts. The app's data is cleared
 * before each test (the orchestrator's clearPackageData), so a test starts as a fresh install.
 */
final class Given {

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private static SQLiteJournalHelper db() {
        return SQLiteJournalHelper.getWritableInstance(context());
    }

    /** IT-11 | Math | Lab with these students (first name Ann), the journal the app opens on. */
    static Journal journal(String... lastNames) {
        return new Journal("IT-11", "Math", "Lab", lastNames);
    }

    static void pref(String key, Object value) {
        android.content.SharedPreferences.Editor editor =
                PrefsManager.getInstance(context()).getPrefs().edit();
        if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else editor.putString(key, String.valueOf(value));
        editor.commit();
    }

    /**
     * The sample journal DB of the unit tests (4 groups, 137 students, ~18,000 marks), like the
     * DB of a teacher who has used the app for a year.
     */
    static void sampleDb() throws IOException {
        File db = context().getDatabasePath(SQLiteJournalHelper.DB_NAME);
        db.getParentFile().mkdirs();
        try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext().getAssets()
                .open("SJournalDB-sample.db");
             OutputStream out = new FileOutputStream(db)) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        }
    }

    static final class Journal {
        final long groupId;
        final long subjectId;
        final long classTypeId;
        final List<Long> students = new ArrayList<Long>();

        Journal(String group, String subject, String classType, String... lastNames) {
            groupId = db().groups.insert(new StudyGroup(null, group));
            subjectId = db().subjects.insert(new StudySubject(null, subject, subject, -1));
            classTypeId = db().classTypes.insert(
                    new StudyClassType(null, classType, classType, -1));
            for (String lastName : lastNames) students.add(addStudent(lastName));
            open();
        }

        /** Makes it the journal the app opens on. */
        Journal open() {
            pref(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, groupId);
            pref(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subjectId);
            pref(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classTypeId);
            return this;
        }

        long student(int i) {
            return students.get(i);
        }

        long addStudent(String lastName) {
            long id = db().students.insert(
                    new Student(null, lastName, "Ann", null, null, null, null, null));
            db().students.insertStudentInGroup(id, groupId);
            return id;
        }

        /** A class of this journal in the group's current semester; date as yyyy-MM-dd. */
        long addClass(String abbr, String date) {
            int semester = db().groups.get(groupId).getSemester();
            return db().classes.insert(new StudyClass(null, semester, groupId, subjectId,
                                                      classTypeId, date, null, abbr, null, null,
                                                      null));
        }

        Journal mark(long studentId, long classId, int mark) {
            db().marks.insert(new StudyMark(null, studentId, classId, StudyMark.TYPE_MARK, mark,
                                            null, null));
            return this;
        }

        /**
         * A column of the rating, of the marks of this class, in the group's semester, with
         * "otherwise ⇒ 0": an empty cell or an absence is 0.
         */
        Journal ratingColumn(long classId) {
            int semester = db().groups.get(groupId).getSemester();
            SummaryEntry entry =
                    new SummaryEntry(semester, groupId, subjectId, classTypeId, classId);
            entry.setOtherwise(0);
            db().summaryEntries.insert(entry);
            return this;
        }

        Journal absent(long studentId, long classId) {
            db().marks.insert(new StudyMark(studentId, classId, StudyMark.TYPE_ABSENT));
            return this;
        }
    }
}
