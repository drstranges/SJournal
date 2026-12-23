package com.drprog.sjournal.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.utils.SQLBaseTable;

/**
 * Created by Romka on 09.07.2014.
 */
public class TableGroupManagement {
    //private static TableGroupManagement ourInstance = null;
    public static final String KEY_ID = "_id";
    public static final String TABLE_NAME = "GroupManagement";
    public static final String KEY_GROUP_ID = "GroupId";
    public static final String KEY_STUDENT_ID = "StudentId";
    /**
     * The first semester of the group the student is not listed in, or null for a student who
     * is still in it: a student who left stays in the journals of the semesters before.
     */
    public static final String KEY_LEFT_SEMESTER = "LeftSemester";
    /**
     * The first semester of the group the student is listed in, or null for a student who was
     * in it from the start: a student who joined late is not in the journals of the semesters
     * before.
     */
    public static final String KEY_JOINED_SEMESTER = "JoinedSemester";

    private static final String SCRIPT_CREATE_TABLE = "create table " + TABLE_NAME + " ( " +
            KEY_ID + " integer primary key autoincrement, " +
            KEY_GROUP_ID + " integer not null, " +
            KEY_STUDENT_ID + " integer not null, " +
            KEY_LEFT_SEMESTER + " integer, " +
            KEY_JOINED_SEMESTER + " integer, " +
            //"primary key (" + KEY_GROUP_ID + ", " + KEY_STUDENT_ID + "), " +
            "foreign key (" + KEY_STUDENT_ID + ") references " +
            TableStudents.TABLE_NAME + "(" + TableStudents.KEY_ID +
            ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_GROUP_ID + ") references " + TableGroups.TABLE_NAME +
            "(" + TableGroups.KEY_ID + ") on delete cascade on update cascade);";


    protected static void onCreateDb(SQLiteDatabase db) {
        db.execSQL(SCRIPT_CREATE_TABLE);
    }

    /** Version 8 adds the semester a student is hidden from. */
    protected static void addLeftSemester(SQLiteDatabase db) {
        db.execSQL("alter table " + TABLE_NAME + " add column " + KEY_LEFT_SEMESTER + " integer");
    }

    /** Version 9 adds the semester a student joined in. */
    protected static void addJoinedSemester(SQLiteDatabase db) {
        db.execSQL("alter table " + TABLE_NAME + " add column " + KEY_JOINED_SEMESTER
                           + " integer");
    }

    /**
     * The condition of a membership listed in a semester: not hidden, or hidden from a later
     * one, and joined in it or before.
     *
     * @param alias    the alias of this table in the query
     * @param semester an SQL expression of the semester
     */
    static String listedIn(String alias, String semester) {
        return "((" + alias + "." + KEY_LEFT_SEMESTER + " is null or " + alias + "."
                + KEY_LEFT_SEMESTER + " > " + semester + ") and (" + alias + "."
                + KEY_JOINED_SEMESTER + " is null or " + alias + "." + KEY_JOINED_SEMESTER
                + " <= " + semester + "))";
    }

    protected static void onUpgradeDb(SQLiteDatabase db, int oldVersion, int newVersion) {
        //
    }

//    public static synchronized TableGroupManagement getInstance(Context context){
//        if (ourInstance == null) {
//            assert context != null;
//            ourInstance = new TableGroupManagement();
//        }
//        return ourInstance;
//    }

    /** Every student of the group, the hidden ones too. */
    public static Cursor getStudents(SQLiteDatabase db, long groupId) {
        return getStudents(db, groupId, "");
    }

    /** The students of the group listed in the semester. */
    public static Cursor getStudents(SQLiteDatabase db, long groupId, int semester) {
        return getStudents(db, groupId, " and " + listedIn("table2", String.valueOf(semester)));
    }

    /** The students of the group not listed in some of its semesters: who left or joined late. */
    public static Cursor getHiddenStudents(SQLiteDatabase db, long groupId) {
        return getStudents(db, groupId, " and (table2." + KEY_LEFT_SEMESTER
                + " is not null or table2." + KEY_JOINED_SEMESTER + " is not null)");
    }

    private static Cursor getStudents(SQLiteDatabase db, long groupId, String condition) {
        String sqlQ = "select table1.*"
                + " from " + TableStudents.TABLE_NAME + " as table1 inner join " +
                TableGroupManagement.TABLE_NAME
                + " as table2 on table1." + TableStudents.KEY_ID + " = table2." +
                TableGroupManagement.KEY_STUDENT_ID
                + " where table2." + TableGroupManagement.KEY_GROUP_ID + " = ?" + condition
                + " order by " + SQLBaseTable.alphabetically("table1." + TableStudents.KEY_NAME_LAST)
                + ", " + SQLBaseTable.alphabetically("table1." + TableStudents.KEY_NAME_FIRST);
        return db.rawQuery(sqlQ, new String[]{String.valueOf(groupId)});
    }

    /**
     * Hides the student from the semester on, or lists them in every semester again if
     * {@code semester} is null.
     */
    public static int setLeftSemester(SQLiteDatabase db, long groupId, long studentId,
            Integer semester) {
        return setSemester(db, KEY_LEFT_SEMESTER, groupId, studentId, semester);
    }

    /** The semester the student is hidden from in the group, or null if they aren't. */
    public static Integer getLeftSemester(SQLiteDatabase db, long groupId, long studentId) {
        return getSemester(db, KEY_LEFT_SEMESTER, groupId, studentId);
    }

    /**
     * Lists the student from the semester on only, or in the semesters before too if
     * {@code semester} is null.
     */
    public static int setJoinedSemester(SQLiteDatabase db, long groupId, long studentId,
            Integer semester) {
        return setSemester(db, KEY_JOINED_SEMESTER, groupId, studentId, semester);
    }

    /** The semester the student joined the group in, or null if they were in it before. */
    public static Integer getJoinedSemester(SQLiteDatabase db, long groupId, long studentId) {
        return getSemester(db, KEY_JOINED_SEMESTER, groupId, studentId);
    }

    private static int setSemester(SQLiteDatabase db, String column, long groupId,
            long studentId, Integer semester) {
        ContentValues cv = new ContentValues();
        if (semester != null) {
            cv.put(column, semester);
        } else {
            cv.putNull(column);
        }
        return db.update(TABLE_NAME, cv, KEY_GROUP_ID + " = ? and " + KEY_STUDENT_ID + " = ?",
                         new String[]{String.valueOf(groupId), String.valueOf(studentId)});
    }

    private static Integer getSemester(SQLiteDatabase db, String column, long groupId,
            long studentId) {
        try (Cursor cur = db.query(TABLE_NAME, new String[]{column},
                                   KEY_GROUP_ID + " = ? and " + KEY_STUDENT_ID + " = ?",
                                   new String[]{String.valueOf(groupId),
                                           String.valueOf(studentId)}, null, null, null)) {
            return cur.moveToFirst() && !cur.isNull(0) ? cur.getInt(0) : null;
        }
    }

    public static Cursor getGroups(SQLiteDatabase db, long studentId) {
        String sqlQ = "select table1.*"
                + " from " + TableGroups.TABLE_NAME + " as table1 inner join " +
                TableGroupManagement.TABLE_NAME
                + " as table2 on table1." + TableGroups.KEY_ID + " = table2." +
                TableGroupManagement.KEY_GROUP_ID
                + " where table2." + TableGroupManagement.KEY_STUDENT_ID + " = ?";
        return db.rawQuery(sqlQ, new String[]{String.valueOf(studentId)});
    }

    public static int delete(SQLiteDatabase db, long groupId, long studentId) {
        //TableMarks.deleteMarks(db,studentId,groupId);
        return db.delete(TABLE_NAME, KEY_GROUP_ID + " = ? and " + KEY_STUDENT_ID + " = ?",
                         new String[]{String.valueOf(groupId), String.valueOf(studentId)});
    }

//    public static int deleteAllStudentsFromAllGroups(SQLiteDatabase db) {
//        return db.delete(TABLE_NAME, null, null);
//    }

    public static long insert(SQLiteDatabase db, long groupId, long studentId) {
        ContentValues cv = new ContentValues();
        cv.put(KEY_STUDENT_ID, studentId);
        cv.put(KEY_GROUP_ID, groupId);
        return db.insert(TABLE_NAME, null, cv);
    }

//    public static int update(SQLiteDatabase db, long oldGroupId, long oldStudentId,
//            long newGroupId, long newStudentId) {
//        ContentValues cv = new ContentValues();
//        cv.put(KEY_STUDENT_ID, newStudentId);
//        cv.put(KEY_GROUP_ID, newGroupId);
//        return db.update(TABLE_NAME, cv,
//                         KEY_GROUP_ID + " = ? and " + KEY_STUDENT_ID + " = ?",
//                         new String[]{String.valueOf(oldGroupId), String.valueOf(oldStudentId)});
//    }

}
