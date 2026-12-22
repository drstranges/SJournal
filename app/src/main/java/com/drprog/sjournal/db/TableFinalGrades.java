package com.drprog.sjournal.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.FinalGrade;

import java.util.ArrayList;
import java.util.List;

/**
 * The final grades set by hand: a student's grade of a semester (no column), or in a column of
 * the final grades table. A calculated grade is not stored. Since DB version 10.
 */
public class TableFinalGrades {
    public static final String TABLE_NAME = "FinalGrades";

    public static final String KEY_ID = "_id";
    public static final String KEY_GROUP_ID = "GroupId";
    public static final String KEY_SUBJECT_ID = "SubjectId";
    public static final String KEY_STUDENT_ID = "StudentId";
    public static final String KEY_COLUMN_ID = "ColumnId";
    public static final String KEY_SEMESTER = "Semester";
    public static final String KEY_VALUE = "Value";

    private static final String SCRIPT_CREATE_TABLE = "create table " + TABLE_NAME + " ( " +
            KEY_ID + " integer primary key autoincrement, " +
            KEY_GROUP_ID + " integer not null, " +
            KEY_SUBJECT_ID + " integer not null, " +
            KEY_STUDENT_ID + " integer not null, " +
            KEY_COLUMN_ID + " integer, " +
            KEY_SEMESTER + " integer, " +
            KEY_VALUE + " text not null, " +
            "foreign key (" + KEY_GROUP_ID + ") references " + TableGroups.TABLE_NAME +
            "(" + TableGroups.KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_SUBJECT_ID + ") references " + TableSubjects.TABLE_NAME +
            "(" + TableSubjects.KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_STUDENT_ID + ") references " + TableStudents.TABLE_NAME +
            "(" + TableStudents.KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_COLUMN_ID + ") references " + TableFinalColumns.TABLE_NAME +
            "(" + TableFinalColumns.KEY_ID + ") on delete cascade on update cascade);";

    private SQLiteDatabase db;

    protected static void onCreateDb(SQLiteDatabase db) {
        db.execSQL(SCRIPT_CREATE_TABLE);
    }

    public void onOpenDb(SQLiteDatabase db) {
        this.db = db;
    }

    /** The grades set by hand for the group and subject. */
    public List<FinalGrade> getGrades(long groupId, long subjectId) {
        List<FinalGrade> grades = new ArrayList<FinalGrade>();
        try (Cursor cur = db.query(TABLE_NAME,
                                   new String[]{KEY_STUDENT_ID, KEY_COLUMN_ID, KEY_SEMESTER,
                                           KEY_VALUE},
                                   KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ?",
                                   new String[]{String.valueOf(groupId),
                                           String.valueOf(subjectId)}, null, null, null)) {
            while (cur.moveToNext()) {
                String key = cur.isNull(1) ? FinalColumn.semesterKey(cur.getInt(2))
                        : FinalColumn.columnKey(cur.getLong(1));
                grades.add(new FinalGrade(cur.getLong(0), key, cur.getString(3)));
            }
        }
        return grades;
    }

    /**
     * Sets a student's grade by hand, or takes it off.
     *
     * @param key   {@link FinalColumn#semesterKey} or {@link FinalColumn#columnKey}
     * @param value the grade, or null (or empty) for none: the calculated one shows again
     */
    public void set(long groupId, long subjectId, long studentId, String key, String value) {
        Long columnId = FinalColumn.columnIdOf(key);
        Integer semester = FinalColumn.semesterOf(key);
        if (columnId == null && semester == null) return;
        String where = KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ? and "
                + KEY_STUDENT_ID + " = ? and "
                + (columnId != null ? KEY_COLUMN_ID + " = ?"
                : KEY_COLUMN_ID + " is null and " + KEY_SEMESTER + " = ?");
        String[] args = {String.valueOf(groupId), String.valueOf(subjectId),
                String.valueOf(studentId),
                String.valueOf(columnId != null ? columnId : (long) semester)};
        db.delete(TABLE_NAME, where, args);
        if (value == null || value.trim().isEmpty()) return;
        ContentValues cv = new ContentValues();
        cv.put(KEY_GROUP_ID, groupId);
        cv.put(KEY_SUBJECT_ID, subjectId);
        cv.put(KEY_STUDENT_ID, studentId);
        cv.put(KEY_COLUMN_ID, columnId);
        cv.put(KEY_SEMESTER, semester);
        cv.put(KEY_VALUE, value.trim());
        db.insert(TABLE_NAME, null, cv);
    }

    /** Takes off every grade set by hand for the semester, or in the column. */
    public void deleteAll(long groupId, long subjectId, String key) {
        Long columnId = FinalColumn.columnIdOf(key);
        Integer semester = FinalColumn.semesterOf(key);
        if (columnId == null && semester == null) return;
        db.delete(TABLE_NAME, KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ? and "
                          + (columnId != null ? KEY_COLUMN_ID + " = ?"
                          : KEY_COLUMN_ID + " is null and " + KEY_SEMESTER + " = ?"),
                  new String[]{String.valueOf(groupId), String.valueOf(subjectId),
                          String.valueOf(columnId != null ? columnId : (long) semester)});
    }
}
