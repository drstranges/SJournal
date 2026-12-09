package com.drprog.sjournal.e2e;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.net.Uri;

import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.drprog.sjournal.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A teacher backs up all journals to a file and brings them back, also onto a new phone. The
 * system's file picker is answered with a file of the test: the backup and the restore read and
 * write it as they do the file a teacher picks.
 */
@RunWith(AndroidJUnit4.class)
public class BackupRestoreTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private File backup;

    @Before
    public void setUp() {
        backup = new File(teacher.context.getCacheDir(), "sjournal_backup.dbk");
        backup.delete();
        Intents.init();
    }

    @After
    public void tearDown() {
        Intents.release();
    }

    @Test
    public void backup_thenChanges_thenRestore_bringsTheJournalBack() throws IOException {
        Given.Journal journal = Given.journal("Adams");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 7);
        teacher.launch();

        // Backup
        pickFileFor(Intent.ACTION_CREATE_DOCUMENT, backup);
        teacher.menu(R.id.menu_database, R.id.menu_database_export);
        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT),
                       hasExtra(Intent.EXTRA_TITLE, "sjournal_backup.dbk")));
        assertEquals("SQLite format 3", header(backup));

        // The mark is changed, a student added
        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.giveMark(2);
        teacher.menu(R.id.menu_student, R.id.menu_student_add);
        teacher.type(R.id.editLastName, "Brown").type(R.id.editFirstName, "Bob").ok();
        assertEquals("2", teacher.mark("Adams", "L1"));
        assertEquals(2, teacher.studentNames().size());

        // Restore: a warning first, then the file
        pickFileFor(Intent.ACTION_OPEN_DOCUMENT, backup);
        teacher.menu(R.id.menu_database, R.id.menu_database_restore);
        onView(withText(teacher.string(R.string.dialog_database_restore_title)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();

        assertEquals("7", teacher.mark("Adams", "L1"));
        assertEquals(1, teacher.studentNames().size());
        teacher.relaunch();
        assertEquals("7", teacher.mark("Adams", "L1"));
    }

    @Test
    public void backupOfAnotherPhone_restoredFromTheSetupOfAFreshInstall() throws IOException {
        copySampleDbTo(backup);
        teacher.launch();

        pickFileFor(Intent.ACTION_OPEN_DOCUMENT, backup);
        onView(withText(teacher.string(R.string.blank_setup_restore))).perform(click());
        teacher.alertOk();

        // The groups of the backup are there to choose
        teacher.tap(R.id.btn_group_choice);
        teacher.tile("КН-21");
        teacher.tile("Прог");
        teacher.tile("Лб");
        assertEquals("КН-21  |  Прог - Програмування  |  Лб", teacher.topic());
        assertEquals(34, teacher.studentNames().size());
    }

    @Test
    public void fileThatIsNotABackup_isNotRestored_andTheJournalStays() throws IOException {
        Given.Journal journal = Given.journal("Adams");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 7);
        try (OutputStream out = new FileOutputStream(backup)) {
            out.write("not a database".getBytes(StandardCharsets.UTF_8));
        }
        teacher.launch();

        pickFileFor(Intent.ACTION_OPEN_DOCUMENT, backup);
        teacher.menu(R.id.menu_database, R.id.menu_database_restore);
        teacher.alertOk();

        assertEquals("7", teacher.mark("Adams", "L1"));
        teacher.relaunch();
        assertEquals("7", teacher.mark("Adams", "L1"));
    }

    /** The system's file picker answers with this file. */
    private static void pickFileFor(String action, File file) {
        intending(hasAction(action)).respondWith(new Instrumentation.ActivityResult(
                Activity.RESULT_OK, new Intent().setData(Uri.fromFile(file))));
    }

    private static String header(File file) throws IOException {
        assertTrue(file + " saved", file.exists());
        byte[] head = new byte[15];
        try (InputStream in = new FileInputStream(file)) {
            assertEquals(15, in.read(head));
        }
        return new String(head, StandardCharsets.US_ASCII);
    }

    private static void copySampleDbTo(File file) throws IOException {
        try (InputStream in = InstrumentationRegistry.getInstrumentation().getContext().getAssets()
                .open("SJournalDB-sample.db");
             OutputStream out = new FileOutputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        }
    }
}
