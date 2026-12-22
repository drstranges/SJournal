package com.drprog.sjournal.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.utils.SQLBaseTable;

import java.util.ArrayList;
import java.util.List;

/** The columns of the final grades tables, see {@link FinalColumn}. Since DB version 10. */
public class TableFinalColumns extends SQLBaseTable<FinalColumn> {
    public static final String TABLE_NAME = "FinalColumns";

    public static final String KEY_GROUP_ID = "GroupId";
    public static final String KEY_SUBJECT_ID = "SubjectId";
    public static final String KEY_SEMESTER = "Semester";
    public static final String KEY_POSITION = "Position";
    public static final String KEY_TITLE = "Title";
    public static final String KEY_KIND = "Kind";
    public static final String KEY_SOURCES = "Sources";
    public static final String KEY_SCALE = "Scale";

    private static final String SCRIPT_CREATE_TABLE = "create table " + TABLE_NAME + " ( " +
            KEY_ID + " integer primary key autoincrement, " +
            KEY_GROUP_ID + " integer not null, " +
            KEY_SUBJECT_ID + " integer not null, " +
            KEY_SEMESTER + " integer, " +
            KEY_POSITION + " integer not null default 0, " +
            KEY_TITLE + " text, " +
            KEY_KIND + " integer not null default 0, " +
            KEY_SOURCES + " text, " +
            KEY_SCALE + " text, " +
            "foreign key (" + KEY_GROUP_ID + ") references " + TableGroups.TABLE_NAME +
            "(" + TableGroups.KEY_ID + ") on delete cascade on update cascade, " +
            "foreign key (" + KEY_SUBJECT_ID + ") references " + TableSubjects.TABLE_NAME +
            "(" + KEY_ID + ") on delete cascade on update cascade);";

    protected static void onCreateDb(SQLiteDatabase db) {
        db.execSQL(SCRIPT_CREATE_TABLE);
    }

    @Override
    public String getTableName() {
        return TABLE_NAME;
    }

    @Override
    protected FinalColumn loadDbItem(Cursor cur) {
        FinalColumn item = new FinalColumn();
        item.setId(cur.getLong(cur.getColumnIndexOrThrow(KEY_ID)));
        item.setGroupId(cur.getLong(cur.getColumnIndexOrThrow(KEY_GROUP_ID)));
        item.setSubjectId(cur.getLong(cur.getColumnIndexOrThrow(KEY_SUBJECT_ID)));
        int semester = cur.getColumnIndexOrThrow(KEY_SEMESTER);
        item.setSemester(cur.isNull(semester) ? null : cur.getInt(semester));
        item.setPosition(cur.getInt(cur.getColumnIndexOrThrow(KEY_POSITION)));
        item.setTitle(cur.getString(cur.getColumnIndexOrThrow(KEY_TITLE)));
        item.setKind(cur.getInt(cur.getColumnIndexOrThrow(KEY_KIND)));
        item.setSources(cur.getString(cur.getColumnIndexOrThrow(KEY_SOURCES)));
        item.setScale(cur.getString(cur.getColumnIndexOrThrow(KEY_SCALE)));
        return item;
    }

    @Override
    protected ContentValues convertToCV(FinalColumn item) {
        ContentValues cv = new ContentValues();
        if (item.getId() != null) cv.put(KEY_ID, item.getId());
        cv.put(KEY_GROUP_ID, item.getGroupId());
        cv.put(KEY_SUBJECT_ID, item.getSubjectId());
        cv.put(KEY_SEMESTER, item.getSemester());
        cv.put(KEY_POSITION, item.getPosition());
        cv.put(KEY_TITLE, item.getTitle());
        cv.put(KEY_KIND, item.getKind());
        cv.put(KEY_SOURCES, item.getSources());
        cv.put(KEY_SCALE, item.getScale());
        return cv;
    }

    private List<FinalColumn> getAll(long groupId, long subjectId) {
        return getList(KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ?",
                       new String[]{String.valueOf(groupId), String.valueOf(subjectId)},
                       KEY_POSITION + ", " + KEY_ID);
    }

    /** The columns the teacher added, in their order. */
    public List<FinalColumn> getColumns(long groupId, long subjectId) {
        List<FinalColumn> columns = new ArrayList<FinalColumn>();
        for (FinalColumn column : getAll(groupId, subjectId)) {
            if (column.getKind() != FinalColumn.KIND_SEMESTER) columns.add(column);
        }
        return columns;
    }

    /** Adds the column after the others. */
    public long add(FinalColumn column) {
        int position = 0;
        for (FinalColumn other : getAll(column.getGroupId(), column.getSubjectId())) {
            position = Math.max(position, other.getPosition() + 1);
        }
        column.setPosition(position);
        long id = insert(column);
        column.setId(id);
        return id;
    }

    /** The columns calculated from this one directly, in their order. */
    public List<FinalColumn> getColumnsUsing(FinalColumn column) {
        List<FinalColumn> using = new ArrayList<FinalColumn>();
        for (FinalColumn other : getColumns(column.getGroupId(), column.getSubjectId())) {
            if (other.sourceKeys().contains(column.key())) using.add(other);
        }
        return using;
    }

    /**
     * Deletes the column with the grades set by hand in it. The columns calculated from it are
     * calculated without it from now on, not left empty for a column that is no more.
     */
    public void deleteColumn(FinalColumn column) {
        sqlDatabase.beginTransaction();
        try {
            for (FinalColumn other : getColumnsUsing(column)) {
                List<String> keys = other.sourceKeys();
                keys.remove(column.key());
                other.setSourceKeys(keys);
                update(other.getId(), other);
            }
            delete(column.getId());
            sqlDatabase.setTransactionSuccessful();
        } finally {
            sqlDatabase.endTransaction();
        }
    }

    /** What the grade of the semester is calculated from: a FinalColumn.SOURCE_*. */
    public String getSemesterSource(long groupId, long subjectId, int semester) {
        FinalColumn row = semesterRow(groupId, subjectId, semester);
        return row != null && row.getSources() != null ? row.getSources()
                : FinalColumn.SOURCE_AVG;
    }

    public void setSemesterSource(long groupId, long subjectId, int semester, String source) {
        FinalColumn row = semesterRow(groupId, subjectId, semester);
        if (row == null) {
            insert(new FinalColumn(groupId, subjectId, semester, null,
                                   FinalColumn.KIND_SEMESTER, source, null));
        } else {
            row.setSources(source);
            update(row.getId(), row);
        }
    }

    private FinalColumn semesterRow(long groupId, long subjectId, int semester) {
        return get(KEY_GROUP_ID + " = ? and " + KEY_SUBJECT_ID + " = ? and " + KEY_SEMESTER
                           + " = ? and " + KEY_KIND + " = " + FinalColumn.KIND_SEMESTER,
                   new String[]{String.valueOf(groupId), String.valueOf(subjectId),
                           String.valueOf(semester)});
    }
}
