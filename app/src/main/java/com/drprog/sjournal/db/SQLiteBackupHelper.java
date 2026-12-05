package com.drprog.sjournal.db;

import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Build;

import com.drprog.sjournal.db.exception.NotValidBackupDbException;
import com.drprog.sjournal.db.utils.DataCheck;
import com.drprog.sjournal.utils.IOFiles;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * Created by Romka on 26.08.23.
 */

public final class SQLiteBackupHelper {

    public static final String TEMP_DB_NAME = "SJournalDB-tmp.db";
    public static final String EXPORT_DB_NAME = "SJournalDB-export.db";
    public static final String BACKUP_DB_NAME_PREFIX = "SJournalDB-backup";
    /** How many copies of the journal saved before a restore are kept in the files dir. */
    static final int MAX_SAFETY_COPIES = 3;
    /** The oldest schema version that has all the tables checked in {@link #validateBackupDb}. */
    static final int MIN_RESTORABLE_DB_VERSION = 3;

    /** Moves a file into place. */
    interface FileMover {
        boolean move(File from, File to);
    }

    /** How a validated backup is moved into place: a rename. Tests replace it to make it fail. */
    static FileMover fileMover = File::renameTo;

    private SQLiteBackupHelper() {
    }

    /**
     * Saves a consistent snapshot of the journal DB to {@code targetFileUri}, including changes
     * still in the WAL file. The DB stays open: loaders may be reading it.
     */
    public static void backupDB(Context context, Uri targetFileUri) throws IOException {
        backupDB(context, targetFileUri, Build.VERSION.SDK_INT >= Build.VERSION_CODES.R);
    }

    static void backupDB(Context context, Uri targetFileUri, boolean useVacuumInto) throws IOException {
        SQLiteDatabase db = SQLiteJournalHelper.getWritableInstance(context).getWritableDatabase();
        File snapshot = context.getDatabasePath(EXPORT_DB_NAME);
        SQLiteDatabase.deleteDatabase(snapshot);
        try {
            if (useVacuumInto) {
                // SQLite 3.27+ (Android 11+): a transactional copy that doesn't block readers
                db.execSQL("VACUUM INTO ?", new Object[]{snapshot.getPath()});
            } else {
                checkpoint(db);
                IOFiles.copyFile(context.getDatabasePath(SQLiteJournalHelper.DB_NAME), snapshot);
            }
            IOFiles.copyFile(context, snapshot, targetFileUri);
        } catch (SQLException e) {
            throw new IOException("Can't make a snapshot of the DB", e);
        } finally {
            SQLiteDatabase.deleteDatabase(snapshot);
        }
    }

    /** Moves all the changes from the WAL file into the main DB file. No-op in rollback mode. */
    private static void checkpoint(SQLiteDatabase db) throws IOException {
        try (Cursor cur = db.rawQuery("PRAGMA wal_checkpoint(FULL);", null)) {
            if (cur.moveToFirst() && cur.getInt(0) != 0) {
                throw new IOException("DB is busy, can't checkpoint the WAL file");
            }
        }
    }

    /**
     * Replaces the journal DB with the backup at {@code sourceFileUri}.
     * <p>
     * The backup is copied once into a temp file, and that same file is validated and then moved
     * into place. The current DB is saved to the internal dir first; if anything fails after the
     * current DB was replaced, it is put back.
     */
    public static void restoreDB(Context context, Uri sourceFileUri) throws NotValidBackupDbException {
        File tempDb = context.getDatabasePath(TEMP_DB_NAME);
        try {
            //Copy the backup to a temp DB and validate it
            SQLiteDatabase.deleteDatabase(tempDb);
            try {
                IOFiles.restoreDB(context, TEMP_DB_NAME, sourceFileUri);
            } catch (IOException e) {
                throw new NotValidBackupDbException("Error while restoring db to temp: " + e.getMessage());
            }
            assertFileIsValidBackup(tempDb);

            //Force close current DB
            SQLiteJournalHelper.getInstance(context).forceClose();

            //Make an internal backup of current DB
            File currentDb = context.getDatabasePath(SQLiteJournalHelper.DB_NAME);
            File currentBackupFile = null;
            if (currentDb.exists()) {
                currentBackupFile = IOFiles.saveDbToInternalDir(
                        context,
                        SQLiteJournalHelper.DB_NAME,
                        newSafetyCopyName(context)
                );
                if (currentBackupFile == null) {
                    reopenQuietly(context);
                    throw new NotValidBackupDbException("Can't save a copy of the current DB");
                }
            }

            //Restore backup
            try {
                SQLiteDatabase.deleteDatabase(currentDb);
                if (!fileMover.move(tempDb, currentDb)) {
                    throw new IOException("Can't move " + tempDb + " to " + currentDb);
                }
                SQLiteJournalHelper.getWritableInstance(context);
            } catch (Exception e) {
                rollback(context, currentDb, currentBackupFile, e);
            }
            pruneSafetyCopies(context);
        } finally {
            SQLiteDatabase.deleteDatabase(tempDb);
        }
    }

    private static String newSafetyCopyName(Context context) {
        long stamp = System.currentTimeMillis();
        while (new File(context.getFilesDir(), safetyCopyName(stamp)).exists()) stamp++;
        return safetyCopyName(stamp);
    }

    private static String safetyCopyName(long stamp) {
        return BACKUP_DB_NAME_PREFIX + stamp + ".dbk";
    }

    /** Deletes all but the newest {@link #MAX_SAFETY_COPIES} copies saved before a restore. */
    static void pruneSafetyCopies(Context context) {
        File[] copies = context.getFilesDir().listFiles(
                (dir, name) -> name.startsWith(BACKUP_DB_NAME_PREFIX) && name.endsWith(".dbk"));
        if (copies == null || copies.length <= MAX_SAFETY_COPIES) return;
        Arrays.sort(copies, (a, b) -> Long.compare(safetyCopyStamp(b), safetyCopyStamp(a)));
        for (int i = MAX_SAFETY_COPIES; i < copies.length; i++) {
            copies[i].delete();
        }
    }

    private static long safetyCopyStamp(File copy) {
        String name = copy.getName();
        try {
            return Long.parseLong(name.substring(BACKUP_DB_NAME_PREFIX.length(),
                                                 name.length() - ".dbk".length()));
        } catch (NumberFormatException e) {
            return copy.lastModified();
        }
    }

    private static void rollback(Context context, File currentDb, File currentBackupFile,
            Exception cause) throws NotValidBackupDbException {
        try {
            SQLiteJournalHelper.getInstance(context).forceClose();
            SQLiteDatabase.deleteDatabase(currentDb);
            if (currentBackupFile != null) {
                IOFiles.copyFile(currentBackupFile, currentDb);
            }
            SQLiteJournalHelper.getWritableInstance(context);
        } catch (Exception ex) {
            throw new NotValidBackupDbException("Error while restoring DB to main file: " + cause.getMessage() + ". Rollback failed: " + ex.getMessage());
        }
        throw new NotValidBackupDbException("Error while restoring DB to main file: " + cause.getMessage());
    }

    private static void reopenQuietly(Context context) {
        try {
            SQLiteJournalHelper.getWritableInstance(context);
        } catch (Exception ignored) {
        }
    }

    private static void assertFileIsValidBackup(File dbFile) throws NotValidBackupDbException {
        // Opened directly: SQLiteOpenHelper would run onCreate/onUpgrade and rewrite user_version
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null,
                                                             SQLiteDatabase.OPEN_READWRITE)) {
            validateBackupDb(db);
        } catch (NotValidBackupDbException e) {
            throw e;
        } catch (Exception e) {
            throw new NotValidBackupDbException(e.getMessage());
        }
    }

    private static void validateBackupDb(SQLiteDatabase db) throws NotValidBackupDbException {
        int version = db.getVersion();
        if (version < MIN_RESTORABLE_DB_VERSION || version > SQLiteJournalHelper.DB_VERSION) {
            throw new NotValidBackupDbException("Unsupported DB version: " + version);
        }
        assertDbIsNotCorrupted(db);
        //Check that all tables exists
        assertBackupDbHasTable(db, TableGroups.TABLE_NAME);
        assertBackupDbHasTable(db, TableSubjects.TABLE_NAME);
        assertBackupDbHasTable(db, TableClassTypes.TABLE_NAME);
        assertBackupDbHasTable(db, TableStudents.TABLE_NAME);
        assertBackupDbHasTable(db, TableClasses.TABLE_NAME);
        assertBackupDbHasTable(db, TableMarks.TABLE_NAME);
        assertBackupDbHasTable(db, TableGroupManagement.TABLE_NAME);
        assertBackupDbHasTable(db, TableSummaryEntries.TABLE_NAME);
        assertBackupDbHasTable(db, TableRules.TABLE_NAME);
        assertBackupDbHasTable(db, TableRuleManagement.TABLE_NAME);
    }

    private static void assertDbIsNotCorrupted(SQLiteDatabase db) throws NotValidBackupDbException {
        try (Cursor cur = db.rawQuery("PRAGMA quick_check;", null)) {
            if (!cur.moveToFirst() || !"ok".equalsIgnoreCase(cur.getString(0))) {
                throw new NotValidBackupDbException(
                        "DB is corrupted: " + (cur.getCount() > 0 ? cur.getString(0) : "no result"));
            }
        }
    }

    private static void assertBackupDbHasTable(SQLiteDatabase db, String tableName) throws NotValidBackupDbException {
        if (!checkDbHasTable(db, tableName)) {
            throw new NotValidBackupDbException("Can't find table: " + tableName);
        }
    }

    private static boolean checkDbHasTable(SQLiteDatabase db, String tableName) {
        try (Cursor cur = db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name=?;", new String[]{tableName})) {
            return DataCheck.checkCursor(cur) && cur.getInt(0) == 1;
        }
    }
}
