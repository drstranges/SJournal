package com.drprog.sjournal.usecase;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import com.drprog.sjournal.BuildConfig;
import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.VersionRestrictionDialog;
import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * The pro version saves the journal shown as a PNG picture, to a file the teacher picks; the
 * free version offers the pro version instead.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ExportUseCaseTest {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G'};

    private JournalApp app;
    private File picture;

    @Before
    public void setUp() {
        app = new JournalApp();
        JournalApp.Journal journal = app.givenJournal("Adams", "Brown");
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(journal.student(0), lab, 5);
        picture = new File(app.context.getCacheDir(), "journal.png");
        picture.delete();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void journal_savedAsAPicture_underItsName() throws IOException {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        app.launch();

        ShadowActivity.IntentForResult request = exportMenu();
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.intent.getAction());
        assertEquals("image/png", request.intent.getType());
        assertEquals("IT-11_Math_Lab", request.intent.getStringExtra(Intent.EXTRA_TITLE));
        assertFalse("nothing saved before a file is picked", picture.exists());

        pick(request, picture);

        assertArrayEquals(PNG_SIGNATURE, firstBytes(picture));
        assertEquals(app.string(R.string.toast_blank_export_success), app.toast());
    }

    @Test
    public void summary_savedUnderTheGroupAndSubject() {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        app.launch();
        app.menu(R.id.menu_blank_type_select);

        assertEquals("IT-11_Math",
                     exportMenu().intent.getStringExtra(Intent.EXTRA_TITLE));
    }

    @Test
    public void noFilePicked_nothingIsSaved() {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        app.launch();
        ShadowActivity.IntentForResult request = exportMenu();

        shadowOf(app.activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null);
        app.settle();

        assertFalse(picture.exists());
        assertNull(app.toast());
    }

    @Test
    public void screenRotated_beforeTheJournalIsDrawnAgain_stillSaves() throws IOException {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        app.launch();
        ShadowActivity.IntentForResult request = exportMenu();
        shadowOf(app.activity).receiveResult(request.intent, Activity.RESULT_OK,
                                             new Intent().setData(Uri.fromFile(picture)));

        app.rotate();

        assertArrayEquals(PNG_SIGNATURE, firstBytes(picture));
    }

    @Test
    public void noJournalChosen_nothingToSave() {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        PrefsManager.getInstance(app.context).getPrefs().edit()
                .remove(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID)
                .remove(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID)
                .remove(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID)
                .commit();
        app.launch();
        assertEquals("the setup is shown", android.view.View.VISIBLE,
                     app.view(R.id.blankSetup).getVisibility());

        app.menu(R.id.menu_export_img);

        assertEquals(app.string(R.string.toast_blank_not_selected), app.toast());
        assertNull(shadowOf(app.activity).getNextStartedActivityForResult());
    }

    @Test
    public void freeVersion_offersTheProVersion() {
        assumeTrue(BuildConfig.IS_VERSION_FREE);
        app.launch();

        app.menu(R.id.menu_export_img);

        assertTrue(app.fragment("dialog") instanceof VersionRestrictionDialog);
        assertNull(shadowOf(app.activity).getNextStartedActivityForResult());
    }

    @Test
    public void journal_savedAsCsv_forASpreadsheet() throws IOException {
        assumeFalse(BuildConfig.IS_VERSION_FREE);
        File csv = new File(app.context.getCacheDir(), "journal.csv");
        csv.delete();
        app.launch();

        app.menu(R.id.menu_export_csv);
        ShadowActivity.IntentForResult request =
                shadowOf(app.activity).getNextStartedActivityForResult();
        assertTrue("a file is asked for", request != null);
        assertEquals("text/csv", request.intent.getType());
        assertTrue(request.intent.getStringExtra(Intent.EXTRA_TITLE)
                           .matches("IT-11_Math_Lab_\\d{4}-\\d{2}-\\d{2}\\.csv"));

        pick(request, csv);
        app.settle();

        String text = new String(java.nio.file.Files.readAllBytes(csv.toPath()),
                                 java.nio.charset.StandardCharsets.UTF_8);
        assertTrue("with a BOM, for Excel", text.startsWith("\uFEFF"));
        assertTrue(text, text.contains("\r\n1;;Adams;Ann;;5;0\r\n"));
        assertEquals(app.string(R.string.toast_blank_export_success), app.toast());
    }

    @Test
    public void freeVersion_csv_offersTheProVersion() {
        assumeTrue(BuildConfig.IS_VERSION_FREE);
        app.launch();

        app.menu(R.id.menu_export_csv);

        assertTrue(app.fragment("dialog") instanceof VersionRestrictionDialog);
        assertNull(shadowOf(app.activity).getNextStartedActivityForResult());
    }

    private ShadowActivity.IntentForResult exportMenu() {
        app.menu(R.id.menu_export_img);
        ShadowActivity.IntentForResult request =
                shadowOf(app.activity).getNextStartedActivityForResult();
        assertTrue("a file is asked for", request != null);
        return request;
    }

    private void pick(ShadowActivity.IntentForResult request, File file) {
        shadowOf(app.activity).receiveResult(request.intent, Activity.RESULT_OK,
                                             new Intent().setData(Uri.fromFile(file)));
        app.settle();
    }

    private static byte[] firstBytes(File file) throws IOException {
        assertTrue(file + " saved", file.exists());
        byte[] head = new byte[4];
        try (FileInputStream in = new FileInputStream(file)) {
            assertEquals(4, in.read(head));
        }
        return head;
    }
}
