package com.drprog.sjournal;

import android.app.Activity;
import android.app.DialogFragment;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.widget.LinearLayout;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.dialogs.ProgressDialogFragment;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MainActivityDbOperationTest {

    /** Background tasks, run by the test when it wants. */
    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private File workDir;
    private ActivityController<MainActivity> controller;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        TestDb.selectFirstBlank(context);
        workDir = new File(context.getCacheDir(), "db-operation-test");
        workDir.mkdirs();
        BackgroundTasks.setExecutor(tasks::add);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        runAllTasks();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void backup_runsInBackgroundBehindProgressDialog() throws Exception {
        File backup = new File(workDir, "backup.dbk");

        pickFile(MainActivity.REQUEST_CODE_PICK_DB_EXPORT_LOCATION, backup);

        assertFalse("nothing is written on the main thread", backup.exists());
        assertNotNull(progressDialog(controller.get()));
        runAllTasks();
        assertEquals(4, countGroups(backup));
        assertNull(progressDialog(controller.get()));
        assertEquals(context.getString(R.string.db_save_ok), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void restore_runsInBackgroundThenReloadsBlank() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        SQLiteJournalHelper.getInstance(context).groups.insert(new StudyGroup(null, "Нова"));

        pickFile(MainActivity.REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION, backup);

        assertEquals("nothing is restored on the main thread",
                     5, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
        assertNotNull(progressDialog(controller.get()));
        runAllTasks();
        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
        assertNull(progressDialog(controller.get()));
        assertEquals(context.getString(R.string.toast_db_restored_successfully),
                     ShadowToast.getTextOfLatestToast());
        LinearLayout blankLayout = (LinearLayout) controller.get().findViewById(R.id.blankLayout);
        assertTrue("the blank is loaded again", blankLayout.getChildCount() > 0);
    }

    @Test
    public void restore_keepsTheJournalOpen_ifTheBackupHasIt() throws Exception {
        long[] open = selectedJournal();
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));

        pickFile(MainActivity.REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION, backup);
        runAllTasks();
        LinearLayout blankLayout = (LinearLayout) controller.get().findViewById(R.id.blankLayout);
        assertTrue("its blank is shown", blankLayout.getChildCount() > 0);
        controller.pause().stop().destroy(); // saves the journal open

        assertArrayEquals(open, selectedJournal());
    }

    @Test
    public void restoreOnANewPhone_opensTheJournalOfTheLatestClass() throws Exception {
        File backup = TestDb.copySampleDbTo(new File(workDir, "sample.db"));
        long[] latest = latestClassJournal(backup);
        // A new phone: no journal, nothing chosen
        controller.pause().stop().destroy();
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
        context.deleteDatabase(SQLiteJournalHelper.DB_NAME);
        PrefsManager.getInstance(context).getPrefs().edit().clear().commit();
        BackgroundTasks.setExecutor(tasks::add);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        runAllTasks();

        pickFile(MainActivity.REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION, backup);
        runAllTasks();
        LinearLayout blankLayout = (LinearLayout) controller.get().findViewById(R.id.blankLayout);
        assertTrue("its blank is shown", blankLayout.getChildCount() > 0);
        controller.pause().stop().destroy(); // saves the journal open

        assertArrayEquals(latest, selectedJournal());
    }

    @Test
    public void failedRestore_showsError() throws Exception {
        File garbage = new File(workDir, "garbage.dbk");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(garbage)) {
            out.write(new byte[4096]);
        }

        pickFile(MainActivity.REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION, garbage);
        runAllTasks();

        assertEquals(context.getString(R.string.toast_db_restore_error),
                     ShadowToast.getTextOfLatestToast());
        assertNull(progressDialog(controller.get()));
        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
    }

    @Test
    public void failedBackup_showsError() throws Exception {
        pickFile(MainActivity.REQUEST_CODE_PICK_DB_EXPORT_LOCATION,
                 new File(workDir, "gone/backup.dbk"));
        runAllTasks();

        assertEquals(context.getString(R.string.error), ShadowToast.getTextOfLatestToast());
        assertNull(progressDialog(controller.get()));
        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
    }

    @Test
    public void cancelledFilePicker_doesNothing() {
        controller.get().onActivityResult(MainActivity.REQUEST_CODE_PICK_DB_EXPORT_LOCATION,
                                          Activity.RESULT_CANCELED, null);
        controller.get().onActivityResult(
                MainActivity.REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION,
                Activity.RESULT_OK, new Intent());
        shadowOf(Looper.getMainLooper()).idle();

        assertTrue(tasks.isEmpty());
        assertNull(progressDialog(controller.get()));
        assertNull(ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void backupFinishingAfterRotation_isShownInNewActivity() throws Exception {
        File backup = new File(workDir, "backup.dbk");
        pickFile(MainActivity.REQUEST_CODE_PICK_DB_EXPORT_LOCATION, backup);

        controller.recreate();
        assertNotNull("the dialog is still shown", progressDialog(controller.get()));
        runAllTasks();

        assertEquals(4, countGroups(backup));
        assertNull(progressDialog(controller.get()));
        assertEquals(context.getString(R.string.db_save_ok), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void backupFinishingInBackground_isShownWhenAppComesBack() throws Exception {
        File backup = new File(workDir, "backup.dbk");
        pickFile(MainActivity.REQUEST_CODE_PICK_DB_EXPORT_LOCATION, backup);
        // Android 9+ saves the state after onStop
        controller.pause().stop().saveInstanceState(new Bundle());

        runAllTasks();
        assertNull(ShadowToast.getTextOfLatestToast());
        controller.restart().resume();
        shadowOf(Looper.getMainLooper()).idle();

        assertNull(progressDialog(controller.get()));
        assertEquals(context.getString(R.string.db_save_ok), ShadowToast.getTextOfLatestToast());
    }

    private long[] selectedJournal() {
        android.content.SharedPreferences prefs = PrefsManager.getInstance(context).getPrefs();
        return new long[]{prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, -1L),
                prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, -1L),
                prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, -1L)};
    }

    private static long[] latestClassJournal(File dbFile) {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null,
                                                             SQLiteDatabase.OPEN_READONLY);
             Cursor cur = db.rawQuery("select GroupId, SubjectId, ClassTypeId from Classes"
                                              + " order by Date desc limit 1", null)) {
            assertTrue("the backup has classes", cur.moveToFirst());
            return new long[]{cur.getLong(0), cur.getLong(1), cur.getLong(2)};
        }
    }

    private void pickFile(int requestCode, File file) {
        Intent data = new Intent().setData(Uri.fromFile(file));
        controller.get().onActivityResult(requestCode, Activity.RESULT_OK, data);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void runAllTasks() {
        shadowOf(Looper.getMainLooper()).idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private static DialogFragment progressDialog(Activity activity) {
        activity.getFragmentManager().executePendingTransactions();
        return (DialogFragment) activity.getFragmentManager()
                .findFragmentByTag(ProgressDialogFragment.TAG);
    }

    private static int countGroups(File dbFile) {
        assertTrue(dbFile + " exists", dbFile.exists());
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(dbFile.getPath(), null,
                                                             SQLiteDatabase.OPEN_READONLY);
             Cursor cur = db.rawQuery("select count(*) from Groups", null)) {
            cur.moveToFirst();
            return cur.getInt(0);
        }
    }
}
