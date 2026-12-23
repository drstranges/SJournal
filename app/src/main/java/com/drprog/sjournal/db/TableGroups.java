package com.drprog.sjournal.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.utils.DataCheck;
import com.drprog.sjournal.db.utils.SQLBaseTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Created by Romka on 30.01.14.
 */
public class TableGroups extends SQLBaseTable<StudyGroup> {

    public static final String TABLE_NAME = "Groups";
    public static final String KEY_CODE = "Code";
    public static final String KEY_SEMESTER = "Semester";
    /** The group leader (староста): a student of the group, or null. */
    public static final String KEY_LEADER_ID = "LeaderId";
    //public static final String KEY_SPECIALTY = "Specialty";
    //public static final String KEY_SPECIALTY_CODE = "SpecialtyCode";

    private static final String LEADER_COLUMN_TYPE = " integer references "
            + TableStudents.TABLE_NAME + "(" + TableStudents.KEY_ID + ") on delete set null";

    protected static final String SCRIPT_CREATE_TABLE = "create table " + TABLE_NAME + " ( " +
            KEY_ID + " integer primary key autoincrement, " +
            KEY_CODE + " text not null unique, " +
            KEY_SEMESTER + " integer not null default 1, " +
            KEY_LEADER_ID + LEADER_COLUMN_TYPE +
            //", " +
            //KEY_SPECIALTY_CODE + " text, " +
            //KEY_SPECIALTY + " text" +
            ");";

    protected static void onCreateDb(SQLiteDatabase db) {
        db.execSQL(SCRIPT_CREATE_TABLE);
    }

    /** Version 7 adds the group leader. */
    protected static void addLeader(SQLiteDatabase db) {
        db.execSQL("alter table " + TABLE_NAME + " add column " + KEY_LEADER_ID
                           + LEADER_COLUMN_TYPE);
    }

    protected static void onUpgradeDb(SQLiteDatabase db, int oldVersion, int newVersion) {
        //
    }

    @Override
    public String getTableName() {
        return TABLE_NAME;
    }

    @Override
    protected StudyGroup loadDbItem(Cursor cur) {
        StudyGroup item = new StudyGroup();
        item.setId(cur.getLong(cur.getColumnIndexOrThrow(KEY_ID)));
        item.setCode(cur.getString(cur.getColumnIndexOrThrow(KEY_CODE)));
        item.setSemester(cur.getInt(cur.getColumnIndexOrThrow(KEY_SEMESTER)));
        int leader = cur.getColumnIndexOrThrow(KEY_LEADER_ID);
        item.setLeaderId(cur.isNull(leader) ? null : cur.getLong(leader));
        //item.setSpecialtyCode(cur.getString(cur.getColumnIndexOrThrow(KEY_SPECIALTY_CODE)));
        //item.setSpecialty(cur.getString(cur.getColumnIndexOrThrow(KEY_SPECIALTY)));
        return item;
    }

    @Override
    protected ContentValues convertToCV(StudyGroup item) {
        ContentValues cv = new ContentValues();
        if (item.getId() != null) { cv.put(KEY_ID, item.getId()); }
        cv.put(KEY_CODE, item.getCode());
        cv.put(KEY_SEMESTER, item.getSemester());
        // Not the leader: a group renamed or moved to the next semester keeps it; see setLeader
//        if (item.getSpecialtyCode() != null)
//            cv.put(KEY_SPECIALTY_CODE, item.getSpecialtyCode());
//        if (item.getSpecialty() != null)
//            cv.put(KEY_SPECIALTY, item.getSpecialty());
        return cv;
    }

    public List<StudyGroup> getGroupsByStudentId(long studentId) {
        List<StudyGroup> itemList = new ArrayList<StudyGroup>();
        try (Cursor cur = TableGroupManagement.getGroups(sqlDatabase, studentId)) {
            if (DataCheck.checkCursor(cur)) {
                do {
                    StudyGroup item = loadDbItem(cur);
                    itemList.add(item);
                }
                while (cur.moveToNext());
            }
        }
        return itemList;
    }

    /**
     * Groups that have classes in the current semester of their group, with the given ones where
     * not null.
     */
    public List<StudyGroup> getAllWithCurrentClasses(Long subjectId, Long classTypeId) {
        StringBuilder where = new StringBuilder(" where 1 = 1");
        List<String> args = new ArrayList<String>();
        if (subjectId != null) {
            where.append(" and table2.").append(TableClasses.KEY_SUBJECT_ID).append(" = ?");
            args.add(String.valueOf(subjectId));
        }
        if (classTypeId != null) {
            where.append(" and table2.").append(TableClasses.KEY_CLASS_TYPE_ID).append(" = ?");
            args.add(String.valueOf(classTypeId));
        }
        String sqlQ = "select distinct table1.*"
                + " from " + TABLE_NAME + " as table1 inner join " + TableClasses.TABLE_NAME
                + " as table2 on table1." + KEY_ID + " = table2." + TableClasses.KEY_GROUP_ID
                + " and table2." + TableClasses.KEY_SEMESTER + " = table1." + KEY_SEMESTER
                + where + " order by " + alphabetically("table1." + KEY_CODE);
        Cursor cur = sqlDatabase.rawQuery(sqlQ, args.toArray(new String[args.size()]));
        return super.getList(cur);
    }

    /**
     * Makes the student the group's leader, in place of the one before, or leaves the group
     * without one if {@code studentId} is null.
     */
    public int setLeader(long groupId, Long studentId) {
        ContentValues cv = new ContentValues();
        if (studentId != null) {
            cv.put(KEY_LEADER_ID, studentId);
        } else {
            cv.putNull(KEY_LEADER_ID);
        }
        return sqlDatabase.update(TABLE_NAME, cv, KEY_ID + " = ?",
                                  new String[]{String.valueOf(groupId)});
    }

    /** Leaves the group without a leader if the student is the one. */
    static void clearLeader(SQLiteDatabase db, long groupId, long studentId) {
        ContentValues cv = new ContentValues();
        cv.putNull(KEY_LEADER_ID);
        db.update(TABLE_NAME, cv, KEY_ID + " = ? and " + KEY_LEADER_ID + " = ?",
                  new String[]{String.valueOf(groupId), String.valueOf(studentId)});
    }

    /** Takes the leader off every group the leader is no longer in. */
    static void clearLeadersOutsideGroups(SQLiteDatabase db) {
        db.execSQL("update " + TABLE_NAME + " set " + KEY_LEADER_ID + " = null where "
                           + KEY_LEADER_ID + " is not null and not exists (select 1 from "
                           + TableGroupManagement.TABLE_NAME + " as gm where gm."
                           + TableGroupManagement.KEY_GROUP_ID + " = " + TABLE_NAME + "." + KEY_ID
                           + " and gm." + TableGroupManagement.KEY_STUDENT_ID + " = " + TABLE_NAME
                           + "." + KEY_LEADER_ID + ")");
    }
}
