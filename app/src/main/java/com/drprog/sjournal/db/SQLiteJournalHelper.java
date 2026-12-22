package com.drprog.sjournal.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;

import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.IOFiles;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Created by Romka on 30.01.14.
 */

public class SQLiteJournalHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "SJournalDB.db";
    public static final int DB_VERSION = 10;

    //private static final String OLD_DB_NAME = "SJournalDB.db";
    //private static final String DB_TEST = "com.drprog.test.tdb";    // Test db-file

    private static final String OLD_DB_SAVED_FILE_NAME = "old_SJournalDB.db";
    private static SQLiteJournalHelper ourInstance = null;
    public final TableGroups groups = new TableGroups();
    public final TableSubjects subjects = new TableSubjects();
    public final TableClassTypes classTypes = new TableClassTypes();
    public final TableStudents students = new TableStudents();
    public final TableClasses classes = new TableClasses();
    public final TableMarks marks = new TableMarks();
    public final TableSummaryEntries summaryEntries = new TableSummaryEntries();

    //public TableMarkTypes markTypes;
    //public TableGroupManagement groupManagement;  -- > Only static.
    public final TableRules rules = new TableRules();
    public final TableFinalColumns finalColumns = new TableFinalColumns();
    public final TableFinalGrades finalGrades = new TableFinalGrades();
    private Context mainContext;
    private volatile boolean requestToClose = false;
    private final List<String> frozeList = new ArrayList<String>();

    private SQLiteJournalHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.mainContext = context;
    }

    public static synchronized SQLiteJournalHelper getInstance(Context context) {
        if (ourInstance == null) {
            assert context != null;
            ourInstance = new SQLiteJournalHelper(context.getApplicationContext());
        }
//        Log.d(TAG_DEBUG,
//              "-----SQLiteJournalHelper.getInstance (" + context.getApplicationContext() +
//                      ")-----");
        return ourInstance;
    }

    public static synchronized SQLiteJournalHelper getWritableInstance(Context context) {
        ourInstance = getInstance(context);
        ourInstance.getWritableDatabase();
        return ourInstance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        TableGroups.onCreateDb(db);
        TableSubjects.onCreateDb(db);
        TableClassTypes.onCreateDb(db);
        TableStudents.onCreateDb(db);
        TableClasses.onCreateDb(db);
        TableMarks.onCreateDb(db);
        TableGroupManagement.onCreateDb(db);
        TableSummaryEntries.onCreateDb(db);
        TableRules.onCreateDb(db);
        TableRuleManagement.onCreateDb(db);
        TableFinalColumns.onCreateDb(db);
        TableFinalGrades.onCreateDb(db);
        //TableMarkTypes.onCreate(db);
        //Log.d(TAG_DEBUG, "-----SQLiteJournalHelper.onCreate-----");
    }


    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
       /* TableGroups.onUpgrade(db, oldVersion, newVersion);
        TableGroups.onUpgrade(db, oldVersion, newVersion);
        TableStudents.onUpgrade(db, oldVersion, newVersion);
        TableSubjects.onUpgrade(db, oldVersion, newVersion);
        TableClassTypes.onUpgrade(db, oldVersion, newVersion);
        TableMarkTypes.onUpgrade(db, oldVersion, newVersion);
        TableGroupManagement.onUpgrade(db, oldVersion, newVersion);
        TableClasses.onUpgrade(db, oldVersion, newVersion);
        TableMarks.onUpgrade(db, oldVersion, newVersion);*/
        // Runs in a transaction: if the migration fails, the old DB stays as it was
        if (oldVersion < 3) {
            File copy = saveCopyOfOldDb();
            if (hasTable(db, "sGroups")) {
                migrateFromFirstBeta(db);
            } else {
                // Not a format any released version had: start a new journal, the old file is kept
                if (copy == null) throw new SQLiteException("Can't save a copy of the old DB");
                dropAllTables(db);
                onCreate(db);
            }
        }
        // A DB made again above already has the columns of the latest version
        if (oldVersion >= 3 && oldVersion < 4) {
            TableSummaryEntries.addOtherwise(db);
        }
        if (oldVersion >= 3 && oldVersion < 5) {
            TableRules.addHidden(db);
        }
        if (oldVersion >= 3 && oldVersion < 6) {
            TableStudents.addNumber(db);
        }
        if (oldVersion < 6) {
            // Students migrated from version 2 above too
            TableStudents.fillNumbersFromIds(db);
        }
        if (oldVersion >= 3 && oldVersion < 7) {
            TableGroups.addLeader(db);
        }
        if (oldVersion >= 3 && oldVersion < 8) {
            TableGroupManagement.addLeftSemester(db);
        }
        if (oldVersion >= 3 && oldVersion < 9) {
            TableGroupManagement.addJoinedSemester(db);
        }
        if (oldVersion >= 3 && oldVersion < 10) {
            TableFinalColumns.onCreateDb(db);
            TableFinalGrades.onCreateDb(db);
        }
        //Log.d(TAG_DEBUG, "-----SQLiteJournalHelper.onUpgrade-----");
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        if (!db.isReadOnly()) {
            db.setForeignKeyConstraintsEnabled(true);
        }
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        if (!db.isReadOnly()) {
            db.setForeignKeyConstraintsEnabled(true);
        }
//        super.onOpen(db);
//        if (!db.isReadOnly()) {
//            db.execSQL("PRAGMA foreign_keys = ON;");
//        }
        groups.onOpenDb(db);
        subjects.onOpenDb(db);
        classTypes.onOpenDb(db);
        groups.onOpenDb(db);
        students.onOpenDb(db);
        subjects.onOpenDb(db);
        classes.onOpenDb(db);
        marks.onOpenDb(db);
        summaryEntries.onOpenDb(db);
        rules.onOpenDb(db);
        finalColumns.onOpenDb(db);
        finalGrades.onOpenDb(db);
        //markTypes = new TableMarkTypes(db);
        //groupManagement = new TableGroupManagement(db);

        requestToClose = false;
        //Log.d(TAG_DEBUG, "-----SQLiteJournalHelper.onOpen-----");
    }

    @Override
    public synchronized void close() {
        if (isFrozen()) {
            requestToClose = true;
        } else {
            super.close();
        }
    }

    // Loaders and imports freeze the DB from background threads; all access is under the
    // helper lock, the same one close() and getWritableDatabase() use
    public synchronized boolean isFrozen() {
        return !frozeList.isEmpty();
    }

    public synchronized void setFrozenOn(String senderKey) {
        frozeList.add(senderKey);
    }

    public synchronized void setFrozenOff(String senderKey) {
        frozeList.remove(senderKey);
        if (frozeList.isEmpty() && requestToClose) {
            requestToClose = false;
            close();
        }
    }

    public synchronized int clearFrozeList() {
        int size = frozeList.size();
        frozeList.clear();
        return size;
    }

    public synchronized void forceClose() {
        clearFrozeList();
        super.close();
    }


    //=============================== Migrate from v.0.1b ==========================================

    /**
     * Copies the DB file (and its -wal file) to the internal files dir before the upgrade.
     * Never overwrites an earlier copy.
     *
     * @return the copy, or null if it can't be saved
     */
    private File saveCopyOfOldDb() {
        File dbFile = mainContext.getDatabasePath(DB_NAME);
        File dir = mainContext.getFilesDir();
        File copy = new File(dir, OLD_DB_SAVED_FILE_NAME);
        if (copy.exists()) {
            copy = new File(dir, OLD_DB_SAVED_FILE_NAME.replace(".db", "-" +
                    System.currentTimeMillis() + ".db"));
        }
        try {
            dir.mkdirs();
            IOFiles.copyFile(dbFile, copy);
            File wal = new File(dbFile.getPath() + "-wal");
            if (wal.exists()) IOFiles.copyFile(wal, new File(copy.getPath() + "-wal"));
            return copy;
        } catch (IOException e) {
            e.printStackTrace();
            copy.delete();
            return null;
        }
    }

    private static boolean hasTable(SQLiteDatabase db, String table) {
        try (Cursor cur = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?",
                                      new String[]{table})) {
            return cur.moveToFirst();
        }
    }

    private static void dropAllTables(SQLiteDatabase db) {
        List<String> tables = new ArrayList<String>();
        try (Cursor cur = db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'" +
                                              " AND name NOT LIKE 'sqlite_%'" +
                                              " AND name <> 'android_metadata'", null)) {
            while (cur.moveToNext()) tables.add(cur.getString(0));
        }
        for (String table : tables) {
            db.execSQL("DROP TABLE IF EXISTS \"" + table + "\"");
        }
    }

    private void migrateFromFirstBeta(SQLiteDatabase db) {
        //------------- Delete Triggers ------------------------------------------------------------
        db.setLocale(Locale.getDefault());
        db.execSQL("DROP TRIGGER IF EXISTS tr_Profiles");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Subjects");
        db.execSQL("DROP TRIGGER IF EXISTS tr_sGroups");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Students");
        db.execSQL("DROP TRIGGER IF EXISTS tr_GroupMembers");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Classes");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Marks");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Symbols");
        db.execSQL("DROP TRIGGER IF EXISTS tr_Absent");

        //------------- Rename existing tables -----------------------------------------------------

        final String oldSubjects = "oldSubjects";
        final String oldGroups = "oldGroups";
        final String oldStudents = "oldStudents";
        final String oldGroupMembers = "oldGroupMembers";
        final String oldClasses = "oldClasses";
        final String oldMarks = "oldMarks";
        final String oldSymbols = "oldSymbols";
        final String oldAbsent = "oldAbsent";
        //Profiles table

        db.execSQL("ALTER TABLE Subjects RENAME TO " + oldSubjects);
        db.execSQL("ALTER TABLE sGroups RENAME TO " + oldGroups);
        db.execSQL("ALTER TABLE Students RENAME TO " + oldStudents);
        db.execSQL("ALTER TABLE GroupMembers RENAME TO " + oldGroupMembers);
        db.execSQL("ALTER TABLE Classes RENAME TO " + oldClasses);
        db.execSQL("ALTER TABLE Marks RENAME TO " + oldMarks);
        db.execSQL("ALTER TABLE Symbols RENAME TO " + oldSymbols);
        db.execSQL("ALTER TABLE Absent RENAME TO " + oldAbsent);

        //----------------- Create New Tables ------------------------------------------------------
        onCreate(db);

        //------------------ Transfer Data ---------------------------------------------------------

        db.execSQL("INSERT INTO " + TableSubjects.TABLE_NAME + "(" +
                           TableSubjects.KEY_ID + ", " +
                           TableSubjects.KEY_ABBR + ", " +
                           TableSubjects.KEY_TITLE + ")" +
                           "SELECT _id, Abbr, Subject FROM " + oldSubjects);

        db.execSQL("INSERT INTO " + TableGroups.TABLE_NAME + "(" +
                           TableGroups.KEY_ID + ", " +
                           TableGroups.KEY_CODE + ")" +
                           "SELECT _id, sGroup FROM " + oldGroups);

        db.execSQL("INSERT INTO " + TableStudents.TABLE_NAME + "(" +
                           TableStudents.KEY_ID + ", " +
                           TableStudents.KEY_NAME_LAST + ", " +
                           TableStudents.KEY_NAME_FIRST + ", " +
                           TableStudents.KEY_NAME_MIDDLE + ")" +
                           "SELECT _id, LastName, FirstName, MiddleName FROM " + oldStudents);

        db.execSQL("INSERT INTO " + TableGroupManagement.TABLE_NAME + "(" +
                           TableGroupManagement.KEY_GROUP_ID + ", " +
                           TableGroupManagement.KEY_STUDENT_ID + ")" +
                           "SELECT GroupID, StudentID FROM " + oldGroupMembers);

        String lesson_abr = mainContext.getResources().getString(R.string.lesson_abr);
        String lesson_title = mainContext.getResources().getString(R.string.lesson_title);
        String practice_abr = mainContext.getResources().getString(R.string.practice_abr);
        String practice_title = mainContext.getResources().getString(R.string.practice_title);
        String lab_abr = mainContext.getResources().getString(R.string.lab_abr);
        String lab_title = mainContext.getResources().getString(R.string.lab_title);

        String insertClassType = "INSERT INTO " + TableClassTypes.TABLE_NAME + "( " +
                TableClassTypes.KEY_ID + ", " +
                TableClassTypes.KEY_ABBR + ", " +
                TableClassTypes.KEY_TITLE + " ) VALUES ( ?, ?, ? )";
        db.execSQL(insertClassType, new Object[]{0, lesson_abr, lesson_title});
        db.execSQL(insertClassType, new Object[]{1, practice_abr, practice_title});
        db.execSQL(insertClassType, new Object[]{2, lab_abr, lab_title});


        //Change date format from "dd.MM.yyyy" to "yyyy-MM-dd" (Defined in TableClasses.java)
        db.execSQL("UPDATE " + oldClasses +
                           " SET DATE = SUBSTR( DATE,7) || \"-\" || SUBSTR( DATE,4,2) || \"-\" || SUBSTR ( DATE,1,2)");
        db.execSQL("UPDATE " + oldClasses +
                           " SET RowColor = NULL WHERE RowColor = 0;");

        db.execSQL("INSERT INTO " + TableClasses.TABLE_NAME + "(" +
                           TableClasses.KEY_ID + ", " +
                           TableClasses.KEY_SUBJECT_ID + ", " +
                           TableClasses.KEY_GROUP_ID + ", " +
                           TableClasses.KEY_CLASS_TYPE_ID + ", " +
                           TableClasses.KEY_DATE + ", " +
                           TableClasses.KEY_TITLE + ", " +
                           TableClasses.KEY_ABBR + ", " +
                           TableClasses.KEY_ROW_COLOR + ", " +
                           TableClasses.KEY_NOTE + ")" +
                           // The app saves "" for no abbreviation
                           "SELECT _id, SubjectID, GroupID, Type, DATE, Title, IFNULL(Abbr, ''), RowColor," +
                           " Note FROM " + oldClasses);

        db.execSQL("INSERT INTO " + TableMarks.TABLE_NAME + "(" +
                           TableMarks.KEY_STUDENT_ID + ", " +
                           TableMarks.KEY_CLASS_ID + ", " +
                           TableMarks.KEY_TYPE + ", " +
                           TableMarks.KEY_MARK + ", " +
                           TableMarks.KEY_NOTE + ")" +
                           "SELECT StudentID, ClassID, " + StudyMark.TYPE_MARK +
                           ", Mark, Note FROM " + oldMarks);

        db.execSQL("INSERT INTO " + TableMarks.TABLE_NAME + "(" +
                           TableMarks.KEY_STUDENT_ID + ", " +
                           TableMarks.KEY_CLASS_ID + ", " +
                           TableMarks.KEY_TYPE + ", " +
                           TableMarks.KEY_SYMBOL + ", " +
                           TableMarks.KEY_NOTE + ")" +
                           "SELECT StudentID, ClassID, " + StudyMark.TYPE_SYMBOL +
                           ", Symbol, Note FROM " + oldSymbols);

        db.execSQL("INSERT INTO " + TableMarks.TABLE_NAME + "(" +
                           TableMarks.KEY_STUDENT_ID + ", " +
                           TableMarks.KEY_CLASS_ID + ", " +
                           TableMarks.KEY_TYPE + ", " +
                           TableMarks.KEY_NOTE + ")" +
                           "SELECT StudentID, ClassID, " + StudyMark.TYPE_ABSENT +
                           ", Note FROM " + oldAbsent);


        //------------------ Drop old tables -------------------------------------------------------

        db.execSQL("DROP TABLE IF EXISTS Profiles");
        db.execSQL("DROP TABLE IF EXISTS " + oldAbsent);
        db.execSQL("DROP TABLE IF EXISTS " + oldMarks);
        db.execSQL("DROP TABLE IF EXISTS " + oldSymbols);
        db.execSQL("DROP TABLE IF EXISTS " + oldClasses);
        db.execSQL("DROP TABLE IF EXISTS " + oldGroupMembers);
        db.execSQL("DROP TABLE IF EXISTS " + oldStudents);
        db.execSQL("DROP TABLE IF EXISTS " + oldSubjects);
        db.execSQL("DROP TABLE IF EXISTS " + oldGroups);
    }


}
