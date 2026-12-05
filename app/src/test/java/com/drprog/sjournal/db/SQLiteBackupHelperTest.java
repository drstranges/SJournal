package com.drprog.sjournal.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.exception.NotValidBackupDbException;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.IOFiles;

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
import java.io.RandomAccessFile;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SQLiteBackupHelperTest {

    private static final String CURRENT_GROUP = "Current group";

    private Context context;
    private File workDir;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        context.deleteDatabase(SQLiteJournalHelper.DB_NAME);
        workDir = new File(context.getCacheDir(), "backup-test");
        workDir.mkdirs();
        // The "current" journal the user has before restoring
        SQLiteJournalHelper.getWritableInstance(context).groups
                .insert(new StudyGroup(null, CURRENT_GROUP));
    }

    @After
    public void tearDown() {
        SQLiteBackupHelper.fileMover = File::renameTo;
        context.getFilesDir().setWritable(true);
        TestDb.resetHelpers();
    }

    @Test
    public void restoreValidBackup_replacesJournal() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));

        SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        assertEquals(4, dbHelper.groups.getAll(null).size());
        assertEquals(17933, count(dbHelper.getWritableDatabase(), "Marks"));
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.TEMP_DB_NAME).exists());
    }

    @Test
    public void restoreValidBackup_savesCopyOfCurrentDb() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));

        SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));

        File[] copies = context.getFilesDir().listFiles(
                (dir, name) -> name.startsWith(SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX));
        assertNotNull(copies);
        assertEquals(1, copies.length);
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(copies[0].getPath(), null,
                                                             SQLiteDatabase.OPEN_READONLY)) {
            assertEquals(1, count(db, "Groups"));
        }
    }

    @Test
    public void restoreValidBackup_ignoresWalOfReplacedDb() throws Exception {
        // A -wal file left from the old DB must not be applied on top of the restored one
        File staleWal = new File(context.getDatabasePath(SQLiteJournalHelper.DB_NAME).getPath() + "-wal");
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        SQLiteJournalHelper.getInstance(context).forceClose();
        writeBytes(staleWal, new byte[4096]);

        SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));

        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
    }

    @Test
    public void manyRestores_keepOnlyNewestCopiesOfJournal() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        File oldestCopy = writeBytes(new File(context.getFilesDir(),
                                              SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX + "1000.dbk"),
                                     new byte[16]);

        for (int i = 0; i < SQLiteBackupHelper.MAX_SAFETY_COPIES + 2; i++) {
            SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));
        }

        File[] copies = context.getFilesDir().listFiles(
                (dir, name) -> name.startsWith(SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX));
        assertNotNull(copies);
        assertEquals(SQLiteBackupHelper.MAX_SAFETY_COPIES, copies.length);
        assertFalse(oldestCopy.exists());
        // The newest copy is the journal as it was before the last restore
        Arrays.sort(copies);
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(copies[copies.length - 1].getPath(),
                                                             null, SQLiteDatabase.OPEN_READONLY)) {
            assertEquals(4, count(db, "Groups"));
        }
    }

    @Test
    public void pruneSafetyCopies_keepsOtherFiles() throws Exception {
        File oldDb = writeBytes(new File(context.getFilesDir(), "old_SJournalDB.db"), new byte[16]);
        for (int i = 0; i < SQLiteBackupHelper.MAX_SAFETY_COPIES + 3; i++) {
            writeBytes(new File(context.getFilesDir(),
                                SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX + (1000 + i) + ".dbk"),
                       new byte[16]);
        }

        SQLiteBackupHelper.pruneSafetyCopies(context);

        assertTrue(oldDb.exists());
        for (int i = 0; i < SQLiteBackupHelper.MAX_SAFETY_COPIES + 3; i++) {
            File copy = new File(context.getFilesDir(),
                                 SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX + (1000 + i) + ".dbk");
            assertEquals(copy.getName(), i >= 3, copy.exists());
        }
    }

    @Test
    public void restoreGarbageFile_keepsCurrentJournal() throws Exception {
        byte[] garbage = new byte[64 * 1024];
        Arrays.fill(garbage, (byte) 0x5A);
        File backup = writeBytes(new File(workDir, "garbage.db"), garbage);

        assertRestoreRejected(backup);
    }

    @Test
    public void restoreEmptyFile_keepsCurrentJournal() throws Exception {
        assertRestoreRejected(writeBytes(new File(workDir, "empty.db"), new byte[0]));
    }

    @Test
    public void restoreDbWithoutJournalTables_keepsCurrentJournal() throws Exception {
        File backup = new File(workDir, "other.db");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(backup, null)) {
            db.execSQL("create table Notes (_id integer primary key, Text text)");
            db.setVersion(SQLiteJournalHelper.DB_VERSION);
        }

        assertRestoreRejected(backup);
    }

    @Test
    public void restoreDbWithoutVersion_keepsCurrentJournal() throws Exception {
        // Opening it would run onCreate over existing tables and crash on every launch
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        setVersion(backup, 0);

        assertRestoreRejected(backup);
    }

    @Test
    public void restoreDbFromNewerAppVersion_keepsCurrentJournal() throws Exception {
        // Opening it would fail with "Can't downgrade database" on every launch
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        setVersion(backup, SQLiteJournalHelper.DB_VERSION + 1);

        assertRestoreRejected(backup);
    }

    @Test
    public void restoreCorruptedDb_keepsCurrentJournal() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        // Overwrite a few pages in the middle of the Marks data
        try (RandomAccessFile file = new RandomAccessFile(backup, "rw")) {
            byte[] junk = new byte[4096 * 4];
            Arrays.fill(junk, (byte) 0xA5);
            file.seek(file.length() / 2);
            file.write(junk);
        }

        assertRestoreRejected(backup);
    }

    @Test
    public void restoreMissingFile_keepsCurrentJournal() throws Exception {
        assertRestoreRejected(new File(workDir, "does-not-exist.db"));
    }

    @Test
    public void backup_includesChangesStillInWalFile() throws Exception {
        assertBackupIncludesChangesStillInWalFile(true);
    }

    @Test
    public void backupWithCheckpoint_includesChangesStillInWalFile() throws Exception {
        // The path for devices before Android 11, without VACUUM INTO
        assertBackupIncludesChangesStillInWalFile(false);
    }

    private void assertBackupIncludesChangesStillInWalFile(boolean useVacuumInto) throws Exception {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        // Android 9+ opens app DBs in WAL mode
        dbHelper.getWritableDatabase().enableWriteAheadLogging();
        dbHelper.setFrozenOn("loader"); // a blank is being loaded
        dbHelper.groups.insert(new StudyGroup(null, "Added just now"));
        File mainFile = context.getDatabasePath(SQLiteJournalHelper.DB_NAME);
        File plainCopy = new File(workDir, "plain-copy.db");
        IOFiles.copyFile(mainFile, plainCopy);
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(plainCopy.getPath(), null,
                                                             SQLiteDatabase.OPEN_READWRITE)) {
            assertEquals("precondition: the change is only in the WAL file", 1, count(db, "Groups"));
        }
        File backup = new File(workDir, "backup.db");

        SQLiteBackupHelper.backupDB(context, Uri.fromFile(backup), useVacuumInto);

        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(backup.getPath(), null,
                                                             SQLiteDatabase.OPEN_READWRITE)) {
            assertEquals(2, count(db, "Groups"));
            assertEquals(SQLiteJournalHelper.DB_VERSION, db.getVersion());
        }
        assertTrue("the DB stays open for the loader", dbHelper.getWritableDatabase().isOpen());
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.EXPORT_DB_NAME).exists());
        dbHelper.setFrozenOff("loader");
    }

    @Test
    public void backupThenRestore_bringsBackTheSameJournal() throws Exception {
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        File backup = new File(workDir, "backup.db");
        SQLiteBackupHelper.backupDB(context, Uri.fromFile(backup));
        SQLiteJournalHelper.getInstance(context).getWritableDatabase().delete("Marks", null, null);

        SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));

        assertEquals(17933, count(SQLiteJournalHelper.getInstance(context).getWritableDatabase(), "Marks"));
    }

    //============================= When something fails on the way ===============================

    @Test
    public void restore_whenTheBackupCantBeMovedIntoPlace_putsTheJournalBack() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        SQLiteBackupHelper.fileMover = (from, to) -> false;

        NotValidBackupDbException e = assertThrows(NotValidBackupDbException.class,
                () -> SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup)));

        assertTrue(e.getMessage(), e.getMessage().contains("Can't move"));
        assertCurrentJournalIsOpen();
        assertEquals("the copy made before the restore is kept", 1, safetyCopies().length);
    }

    @Test
    public void restore_whenPuttingTheJournalBackFails_saysSo() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        SQLiteBackupHelper.fileMover = (from, to) -> {
            for (File copy : safetyCopies()) copy.delete();
            return false;
        };

        NotValidBackupDbException e = assertThrows(NotValidBackupDbException.class,
                () -> SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup)));

        assertTrue(e.getMessage(), e.getMessage().contains("Rollback failed"));
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.TEMP_DB_NAME).exists());
    }

    @Test
    public void restoreOnAFreshInstall_whenTheBackupCantBeMovedIntoPlace_leavesAnEmptyJournal()
            throws Exception {
        TestDb.resetHelpers();
        context.deleteDatabase(SQLiteJournalHelper.DB_NAME);
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        SQLiteBackupHelper.fileMover = (from, to) -> false;

        assertThrows(NotValidBackupDbException.class,
                     () -> SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup)));

        assertEquals("nothing to keep a copy of", 0, safetyCopies().length);
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        assertTrue(dbHelper.getWritableDatabase().isOpen());
        assertTrue(dbHelper.groups.getAll(null).isEmpty());
    }

    @Test
    public void restore_whenNoCopyOfTheJournalCanBeSaved_keepsTheJournal() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        assertTrue(context.getFilesDir().setWritable(false));

        NotValidBackupDbException e = assertThrows(NotValidBackupDbException.class,
                () -> SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup)));

        assertTrue(e.getMessage(), e.getMessage().contains("Can't save a copy"));
        assertCurrentJournalIsOpen();
    }

    @Test
    public void backup_toAFolderThatIsGone_fails_andKeepsTheJournalOpen() {
        File target = new File(workDir, "gone/backup.dbk");

        assertThrows(IOException.class,
                     () -> SQLiteBackupHelper.backupDB(context, Uri.fromFile(target)));

        assertFalse(context.getDatabasePath(SQLiteBackupHelper.EXPORT_DB_NAME).exists());
        assertCurrentJournalIsOpen();
    }

    @Test
    public void backup_whenTheSnapshotCantBeMade_fails() throws Exception {
        // Something that isn't a file sits where the snapshot goes
        File snapshot = context.getDatabasePath(SQLiteBackupHelper.EXPORT_DB_NAME);
        assertTrue(snapshot.mkdirs());
        File inside = writeBytes(new File(snapshot, "x"), new byte[1]);
        try {
            IOException e = assertThrows(IOException.class, () -> SQLiteBackupHelper.backupDB(
                    context, Uri.fromFile(new File(workDir, "backup.dbk")), true));

            assertTrue(e.getMessage(), e.getMessage().contains("snapshot"));
            assertFalse(new File(workDir, "backup.dbk").exists());
            assertCurrentJournalIsOpen();
        } finally {
            inside.delete();
            snapshot.delete();
        }
    }

    @Test
    public void backupWithCheckpoint_whileTheJournalIsBeingRead_failsInsteadOfMissingChanges()
            throws Exception {
        SQLiteDatabase db = SQLiteJournalHelper.getInstance(context).getWritableDatabase();
        db.enableWriteAheadLogging();
        // Another connection in the middle of reading an older state of the journal
        try (SQLiteDatabase reader = SQLiteDatabase.openDatabase(
                context.getDatabasePath(SQLiteJournalHelper.DB_NAME).getPath(), null,
                SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING)) {
            reader.beginTransactionReadOnly();
            try {
                assertEquals(1, count(reader, "Groups"));
                SQLiteJournalHelper.getInstance(context).groups
                        .insert(new StudyGroup(null, "Added just now"));

                IOException e = assertThrows(IOException.class, () -> SQLiteBackupHelper.backupDB(
                        context, Uri.fromFile(new File(workDir, "backup.dbk")), false));

                assertTrue(e.getMessage(), e.getMessage().contains("busy"));
            } finally {
                reader.endTransaction();
            }
        }
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.EXPORT_DB_NAME).exists());
    }

    private void assertCurrentJournalIsOpen() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getInstance(context);
        assertTrue("the journal is open", dbHelper.getWritableDatabase().isOpen());
        assertEquals(1, dbHelper.groups.getAll(null).size());
        assertEquals(CURRENT_GROUP, dbHelper.groups.getAll(null).get(0).getCode());
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.TEMP_DB_NAME).exists());
    }

    private File[] safetyCopies() {
        File[] copies = context.getFilesDir().listFiles(
                (dir, name) -> name.startsWith(SQLiteBackupHelper.BACKUP_DB_NAME_PREFIX));
        return copies != null ? copies : new File[0];
    }

    private void assertRestoreRejected(File backup) {
        try {
            SQLiteBackupHelper.restoreDB(context, Uri.fromFile(backup));
            fail("Restore of " + backup.getName() + " should be rejected");
        } catch (NotValidBackupDbException expected) {
            // ok
        }
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        assertEquals(1, dbHelper.groups.getAll(null).size());
        assertEquals(CURRENT_GROUP, dbHelper.groups.getAll(null).get(0).getCode());
        assertFalse(context.getDatabasePath(SQLiteBackupHelper.TEMP_DB_NAME).exists());
        assertTrue(context.getDatabasePath(SQLiteJournalHelper.DB_NAME).exists());
    }

    private static void setVersion(File dbFile, int version) {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null,
                                                             SQLiteDatabase.OPEN_READWRITE)) {
            db.setVersion(version);
        }
    }

    private static File writeBytes(File file, byte[] bytes) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
        return file;
    }

    private static int count(SQLiteDatabase db, String table) {
        try (Cursor cur = db.rawQuery("select count(*) from " + table, null)) {
            cur.moveToFirst();
            return cur.getInt(0);
        }
    }
}
