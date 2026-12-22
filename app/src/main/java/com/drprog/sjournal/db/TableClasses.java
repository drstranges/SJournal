package com.drprog.sjournal.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.utils.SQLBaseTable;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Created by Romka on 01.02.14.
 */
public class TableClasses extends SQLBaseTable<StudyClass> {
    public static final String TABLE_NAME = "Classes";

    public static final String KEY_SEMESTER = "Semester";
    public static final String KEY_GROUP_ID = "GroupId";
    public static final String KEY_SUBJECT_ID = "SubjectId";
    public static final String KEY_CLASS_TYPE_ID = "ClassTypeId";
    public static final String KEY_DATE = "Date";
    public static final String KEY_TITLE = "Title";
    public static final String KEY_ABBR = "Abbr"; //Abbreviation
    public static final String KEY_ROW_COLOR = "RowColor";
    public static final String KEY_ROW_TEXT_COLOR = "RowTextColor";
    public static final String KEY_NOTE = "Note";
    protected static final String SCRIPT_CREATE_TABLE = "create table " + TABLE_NAME + " ( " +
            KEY_ID + " integer primary key autoincrement, " +
            KEY_SEMESTER + " integer not null default 1, " +
            KEY_GROUP_ID + " integer not null, " +
            KEY_SUBJECT_ID + " integer not null, " +
            KEY_CLASS_TYPE_ID + " integer not null, " +
            KEY_DATE + " text not null, " +
            KEY_TITLE + " text, " +
            KEY_ABBR + " text, " +
            KEY_ROW_COLOR + " integer, " +
            KEY_ROW_TEXT_COLOR + " integer, " +
            KEY_NOTE + " text, " +
            "foreign key (" + KEY_GROUP_ID + ") references " + TableGroups.TABLE_NAME +
            "(" + TableGroups.KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_SUBJECT_ID + ") references " + TableSubjects.TABLE_NAME +
            "(" + KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_CLASS_TYPE_ID + ") references " + TableClassTypes.TABLE_NAME +
            "(" + TableClassTypes.KEY_ID + ") on delete cascade on update cascade);";
    //not change dateFormat
    public static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");

    protected static void onCreateDb(SQLiteDatabase db) {
        db.execSQL(SCRIPT_CREATE_TABLE);
    }

    protected static void onUpgradeDb(SQLiteDatabase db, int oldVersion, int newVersion) {
        //
    }

    @Override
    public String getTableName() {
        return TABLE_NAME;
    }

    @Override
    protected StudyClass loadDbItem(Cursor cur) {
        StudyClass item = new StudyClass();
        item.setId(cur.getLong(cur.getColumnIndexOrThrow(KEY_ID)));
        item.setSemester(cur.getInt(cur.getColumnIndexOrThrow(KEY_SEMESTER)));
        item.setGroupId(cur.getLong(cur.getColumnIndexOrThrow(KEY_GROUP_ID)));
        item.setSubjectId(cur.getLong(cur.getColumnIndexOrThrow(KEY_SUBJECT_ID)));
        item.setClassTypeId(cur.getLong(cur.getColumnIndexOrThrow(KEY_CLASS_TYPE_ID)));
        item.setDate(cur.getString(cur.getColumnIndexOrThrow(KEY_DATE)));
        item.setTheme(cur.getString(cur.getColumnIndexOrThrow(KEY_TITLE)));
        // The app saves "" for no abbreviation, but DBs migrated from v2 can have NULL
        String abbr = cur.getString(cur.getColumnIndexOrThrow(KEY_ABBR));
        item.setAbbr(abbr != null ? abbr : "");
        if (!cur.isNull(cur.getColumnIndexOrThrow(KEY_ROW_COLOR))) {
            item.setRowColor(cur.getInt(cur.getColumnIndexOrThrow(KEY_ROW_COLOR)));
        }
        //TODO: Add if (! cur.isNull) to All Nullable entries in any tables
        if (!cur.isNull(cur.getColumnIndexOrThrow(KEY_ROW_TEXT_COLOR))) {
            item.setTextColor(cur.getInt(cur.getColumnIndexOrThrow(KEY_ROW_TEXT_COLOR)));
        }
        item.setNote(cur.getString(cur.getColumnIndexOrThrow(KEY_NOTE)));
        return item;
    }

    @Override
    protected ContentValues convertToCV(StudyClass item) {
        ContentValues cv = new ContentValues();
        if (item.getId() != null) { cv.put(KEY_ID, item.getId()); }
        cv.put(KEY_SEMESTER, item.getSemester());
        cv.put(KEY_GROUP_ID, item.getGroupId());
        cv.put(KEY_SUBJECT_ID, item.getSubjectId());
        cv.put(KEY_CLASS_TYPE_ID, item.getClassTypeId());
        cv.put(KEY_DATE, item.getDate());
        if (item.getTheme() != null) { cv.put(KEY_TITLE, item.getTheme()); }
        if (item.getAbbr() != null) { cv.put(KEY_ABBR, item.getAbbr()); }
        if (item.getRowColor() != null) { cv.put(KEY_ROW_COLOR, item.getRowColor()); }
        if (item.getTextColor() != null) { cv.put(KEY_ROW_TEXT_COLOR, item.getTextColor()); }
        if (item.getNote() != null) { cv.put(KEY_NOTE, item.getNote()); }
        return cv;
    }

    public List<StudyClass> getClasses(long groupId, long subjectId, long classTypeId,
            int semester) {
        return super.getList(KEY_GROUP_ID + " = ? and "
                                     + KEY_SUBJECT_ID + " = ? and "
                                     + KEY_CLASS_TYPE_ID + " = ? and "
                                     + KEY_SEMESTER + " = ?",
                             new String[]{String.valueOf(groupId),
                                     String.valueOf(subjectId),
                                     String.valueOf(classTypeId),
                                     String.valueOf(semester)},
                             "date(" + KEY_DATE + "), " + KEY_ABBR
        );
    }

    /** The semesters in which the group has classes in the subject, in order. */
    public List<Integer> getSemesters(long groupId, long subjectId) {
        List<Integer> semesters = new ArrayList<Integer>();
        try (Cursor cur = sqlDatabase.rawQuery(
                "select distinct " + KEY_SEMESTER + " from " + TABLE_NAME + " where "
                        + KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ? order by "
                        + KEY_SEMESTER,
                new String[]{String.valueOf(groupId), String.valueOf(subjectId)})) {
            while (cur.moveToNext()) semesters.add(cur.getInt(0));
        }
        return semesters;
    }

    /**
     * The journals with classes in the current semester of their group: one per group and
     * subject, with the class type of its latest class. Classes whose group, subject or class
     * type no longer exists are left out.
     *
     * @return {group id, subject id, class type id} of each, in no particular order
     */
    public List<long[]> getJournalsOfCurrentSemester() {
        List<long[]> journals = new ArrayList<long[]>();
        Set<String> seen = new HashSet<String>();
        Cursor cur = sqlDatabase.rawQuery(
                "SELECT c." + KEY_GROUP_ID + ", c." + KEY_SUBJECT_ID + ", c." + KEY_CLASS_TYPE_ID
                        + " FROM " + TABLE_NAME + " c"
                        + " JOIN " + TableGroups.TABLE_NAME + " g ON g." + KEY_ID + " = c."
                        + KEY_GROUP_ID + " AND g." + TableGroups.KEY_SEMESTER + " = c."
                        + KEY_SEMESTER
                        + " JOIN " + TableSubjects.TABLE_NAME + " s ON s." + KEY_ID + " = c."
                        + KEY_SUBJECT_ID
                        + " JOIN " + TableClassTypes.TABLE_NAME + " t ON t." + KEY_ID + " = c."
                        + KEY_CLASS_TYPE_ID
                        // The latest class of a group and subject comes first, for its type
                        + " ORDER BY date(c." + KEY_DATE + ") DESC, c." + KEY_ID + " DESC",
                null);
        try {
            while (cur.moveToNext()) {
                long groupId = cur.getLong(0), subjectId = cur.getLong(1);
                if (seen.add(groupId + ":" + subjectId)) {
                    journals.add(new long[]{groupId, subjectId, cur.getLong(2)});
                }
            }
        } finally {
            cur.close();
        }
        return journals;
    }

    public boolean isClassContain(String key, long id) {
        return super.get(key + " = ?", new String[]{String.valueOf(id)}) != null;
    }
}
