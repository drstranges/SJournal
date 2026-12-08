package com.drprog.sjournal.dialogs;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.graphics.Typeface;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.ListView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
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
import org.robolectric.shadows.ShadowAlertDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ImportDialogTest {

    private static final int STUDENTS_IN_FILE = 25;

    /** Background tasks, run by the test when it wants. */
    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private ActivityController<MainActivity> controller;
    private long groupId;
    private Uri file;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        groupId = SQLiteJournalHelper.getWritableInstance(context).groups
                .insert(new StudyGroup(null, "Нова група"));
        file = Uri.fromFile(writeStudentsFile());
        BackgroundTasks.setExecutor(tasks::add);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        runAllTasks();
        ImportDialog.newInstance(null, null, groupId)
                .show(controller.get().getFragmentManager(), "import");
        idle();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void fileIsParsedInBackground() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));

        assertEquals("the file is read on the background thread", 0, listedStudents());
        runAllTasks();
        assertEquals(STUDENTS_IN_FILE, listedStudents());
    }

    @Test
    public void importAddsStudentsAndShowsResult() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();

        dialog().getView().findViewById(R.id.button_ok).performClick();
        assertEquals("the import waits for the background thread",
                     0, studentsInGroup());
        runAllTasks();

        assertEquals(STUDENTS_IN_FILE, studentsInGroup());
        assertNull("the dialog is closed", dialog());
        assertResultShown();
    }

    @Test
    public void importFinishingAfterRotation_showsResultInNewActivity() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();
        dialog().getView().findViewById(R.id.button_ok).performClick();

        controller.recreate();
        idle();
        assertNotNull("the dialog is retained", dialog());
        assertEquals(View.GONE, dialog().getView().findViewById(R.id.button_ok).getVisibility());
        runAllTasks();

        assertEquals(STUDENTS_IN_FILE, studentsInGroup());
        assertNull(dialog());
        assertResultShown();
    }

    @Test
    public void importFinishingWhileAppInBackground_showsResultWhenBack() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();
        dialog().getView().findViewById(R.id.button_ok).performClick();
        // Android 9+ saves the state after onStop
        controller.pause().stop().saveInstanceState(new Bundle());

        runAllTasks();
        assertEquals(STUDENTS_IN_FILE, studentsInGroup());
        controller.restart().resume();
        idle();

        assertNull(dialog());
        assertResultShown();
    }

    @Test
    public void fileWithoutStudents_hasNothingToImport() throws Exception {
        File empty = new File(context.getCacheDir(), "empty.csv");
        try (FileOutputStream out = new FileOutputStream(empty)) {
            out.write(new byte[0]);
        }

        dialog().onActivityResult(301, Activity.RESULT_OK,
                                  new Intent().setData(Uri.fromFile(empty)));
        runAllTasks();

        assertEquals(0, listedStudents());
        assertEquals(context.getString(R.string.dialog_import_data_empty),
                     org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        assertFalse(dialog().getView().findViewById(R.id.button_ok).isEnabled());
    }

    @Test
    public void anotherFile_replacesTheList() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();
        assertEquals(STUDENTS_IN_FILE, listedStudents());

        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        assertEquals("cleared while the new one is read", 0, listedStudents());
        assertFalse(dialog().getView().findViewById(R.id.button_ok).isEnabled());
        runAllTasks();

        assertEquals(STUDENTS_IN_FILE, listedStudents());
    }

    @Test
    public void noFilePicked_nothingIsListed() {
        dialog().onActivityResult(301, Activity.RESULT_CANCELED, null);
        dialog().onActivityResult(301, Activity.RESULT_OK, null);
        runAllTasks();

        assertEquals(0, listedStudents());
        assertTrue("nothing started", tasks.isEmpty());
    }

    @Test
    public void importCancelled_beforeItRuns_addsNobody_andShowsNoResult() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();
        dialog().getView().findViewById(R.id.button_ok).performClick();
        ShadowAlertDialog.reset();

        // Back pressed while it waits for the background thread
        dialog().getDialog().cancel();
        runAllTasks();

        assertEquals(0, studentsInGroup());
        assertNull("no result", ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void pastedList_isListedInBackground() {
        copy("1. Шевченко Тарас Григорович\n2. Українка Леся");

        dialog().getView().findViewById(R.id.pasteButton).performClick();
        assertEquals("1. Шевченко Тарас Григорович\n2. Українка Леся", text());
        assertEquals(0, listedStudents());
        runAllTasks();

        assertEquals(2, listedStudents());
        assertTrue(dialog().getView().findViewById(R.id.button_ok).isEnabled());
        assertEquals(context.getString(R.string.import_summary, 2, 0), summary());
    }

    @Test
    public void pasteAgain_addsTheTextOnANewLine() {
        copy("Шевченко Тарас");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        copy("Українка Леся");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();

        assertEquals("Шевченко Тарас\nУкраїнка Леся", text());
        assertEquals(2, listedStudents());
    }

    @Test
    public void pasteAboveOtherLines_keepsThemApart() { // was one student of two
        copy("Шевченко Тарас");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        ((EditText) dialog().getView().findViewById(R.id.importText)).setSelection(0);
        copy("Українка Леся");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();

        assertEquals("Українка Леся\nШевченко Тарас", text());
        assertEquals(2, listedStudents());
    }

    @Test
    public void anotherGroupChosen_noImportUntilTheListIsCheckedAgainstIt() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        long id = dbHelper.students.insert(
                new Student(null, "Шевченко", "Тарас", null, null, null, null, null));
        dbHelper.students.insertStudentInGroup(id, groupId);
        copy("Шевченко Тарас\nУкраїнка Леся");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();
        assertEquals(context.getString(R.string.import_summary, 1, 1), summary());

        Spinner groups = (Spinner) dialog().getView().findViewById(R.id.spinner3);
        int other = groups.getSelectedItemPosition() == 0 ? 1 : 0;
        long otherGroupId = ((StudyGroup) groups.getItemAtPosition(other)).getId();
        int before = dbHelper.students.getStudentsByGroupId(otherGroupId).size();
        groups.setSelection(other);
        groups.getOnItemSelectedListener().onItemSelected(groups, null, other, other);

        assertFalse("the list is of the group before",
                    dialog().getView().findViewById(R.id.button_ok).isEnabled());
        runAllTasks();
        assertEquals("nobody is in the other group yet",
                     context.getString(R.string.import_summary, 2, 0), summary());
        dialog().getView().findViewById(R.id.button_ok).performClick();
        runAllTasks();

        assertEquals(before + 2, dbHelper.students.getStudentsByGroupId(otherGroupId).size());
        assertEquals("the group before is as it was", 1, studentsInGroup());
    }

    @Test
    public void whileAFileIsRead_theTextIsLocked_andAnEditWaitingDoesNotDropIt() {
        EditText box = (EditText) dialog().getView().findViewById(R.id.importText);
        View progress = dialog().getView().findViewById(R.id.progressBar);
        box.setText("Шевченко Тарас"); // to be read when typing pauses

        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        assertFalse(box.isEnabled());
        assertFalse(dialog().getView().findViewById(R.id.pasteButton).isEnabled());
        assertEquals(View.VISIBLE, progress.getVisibility());
        shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(ImportDialog.EDIT_DELAY_MS));
        runAllTasks();

        assertEquals("the file, not the text before", STUDENTS_IN_FILE, listedStudents());
        assertEquals(View.GONE, progress.getVisibility());
        assertTrue(box.isEnabled());
        assertTrue(dialog().getView().findViewById(R.id.pasteButton).isEnabled());
    }

    @Test
    public void rotatedWhileAFileIsRead_theFileIsShownAllTheSame() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));

        controller.recreate();
        idle();
        assertEquals(View.VISIBLE,
                     dialog().getView().findViewById(R.id.progressBar).getVisibility());
        runAllTasks();

        assertEquals(STUDENTS_IN_FILE, listedStudents());
        assertEquals(View.GONE,
                     dialog().getView().findViewById(R.id.progressBar).getVisibility());
        assertTrue(dialog().getView().findViewById(R.id.importText).isEnabled());
    }

    @Test
    public void emptyClipboard_saysSo() {
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();

        assertEquals(context.getString(R.string.import_clipboard_empty),
                     org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        assertEquals(0, listedStudents());
    }

    @Test
    public void editedText_isListedAgainWhenTypingPauses() {
        EditText box = (EditText) dialog().getView().findViewById(R.id.importText);
        box.setText("Шевченко Тарас");
        runAllTasks();
        assertEquals("waits for typing to pause", 0, listedStudents());

        shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(ImportDialog.EDIT_DELAY_MS));
        runAllTasks();
        assertEquals(1, listedStudents());

        box.append("\nУкраїнка Леся");
        assertFalse("the old list is not imported",
                    dialog().getView().findViewById(R.id.button_ok).isEnabled());
        shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(ImportDialog.EDIT_DELAY_MS));
        runAllTasks();
        assertEquals(2, listedStudents());
    }

    @Test
    public void studentsAlreadyInGroupOrListedTwice_areSkipped() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        long id = dbHelper.students.insert(
                new Student(null, "Шевченко", "Тарас", null, null, null, null, null));
        dbHelper.students.insertStudentInGroup(id, groupId);
        copy("шевченко тарас\nУкраїнка Леся\nУкраїнка Леся\nФранко");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();
        assertEquals(4, listedStudents());
        assertEquals(context.getString(R.string.import_summary, 1, 3), summary());

        dialog().getView().findViewById(R.id.button_ok).performClick();
        runAllTasks();

        assertEquals("Шевченко and Українка Леся once", 2, studentsInGroup());
        AlertDialog result = ShadowAlertDialog.getLatestAlertDialog();
        assertEquals(String.format(context.getString(R.string.dialog_result_format), 1, 4, 1),
                     String.valueOf(shadowOf(result).getMessage()));
    }

    @Test
    public void file_isShownInTheTextBox() {
        dialog().onActivityResult(301, Activity.RESULT_OK, new Intent().setData(file));
        runAllTasks();

        assertTrue(text().startsWith("Прізвище0;Ім'я0;"));
        assertEquals(View.VISIBLE,
                     dialog().getView().findViewById(R.id.encodingRow).getVisibility());
        shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(ImportDialog.EDIT_DELAY_MS));
        assertTrue("not read again", tasks.isEmpty());
    }

    @Test
    public void listedNames_showWhichPartIsWhich() {
        copy("Шевченко Тарас Григорович\n\"Бонем Картер\"");
        dialog().getView().findViewById(R.id.pasteButton).performClick();
        runAllTasks();

        ListView list = (ListView) dialog().getView().findViewById(R.id.listView);
        Spanned three = (Spanned) nameOfRow(list, 0);
        assertEquals("Шевченко Тарас Григорович", three.toString());
        assertEquals("last name bold", Typeface.BOLD,
                     three.getSpans(0, 1, StyleSpan.class)[0].getStyle());
        assertEquals("first name plain", 0,
                     three.getSpans(9, 10, StyleSpan.class).length);
        assertEquals("middle name italic", Typeface.ITALIC,
                     three.getSpans(16, 17, StyleSpan.class)[0].getStyle());

        assertEquals("one last name, no first name", "Бонем Картер [???]",
                     nameOfRow(list, 1).toString());
    }

    private static CharSequence nameOfRow(ListView list, int position) {
        View row = list.getAdapter().getView(position, null, list);
        return ((TextView) row.findViewById(R.id.viewName)).getText();
    }

    private void copy(String text) {
        ClipboardManager clipboard =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(null, text));
    }

    private String text() {
        return ((EditText) dialog().getView().findViewById(R.id.importText)).getText()
                .toString();
    }

    private String summary() {
        return ((TextView) dialog().getView().findViewById(R.id.importSummary)).getText()
                .toString();
    }

    private void assertResultShown() {
        AlertDialog result = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(result);
        assertTrue(result.isShowing());
        assertEquals(String.format(context.getString(R.string.dialog_result_format),
                                   STUDENTS_IN_FILE, STUDENTS_IN_FILE, STUDENTS_IN_FILE),
                     String.valueOf(shadowOf(result).getMessage()));
    }

    private ImportDialog dialog() {
        controller.get().getFragmentManager().executePendingTransactions();
        return (ImportDialog) controller.get().getFragmentManager().findFragmentByTag("import");
    }

    private int listedStudents() {
        ListView list = (ListView) dialog().getView().findViewById(R.id.listView);
        return list.getAdapter() == null ? 0 : list.getAdapter().getCount();
    }

    private int studentsInGroup() {
        return SQLiteJournalHelper.getInstance(context).students.getStudentsByGroupId(groupId)
                .size();
    }

    private File writeStudentsFile() throws Exception {
        // Windows-1251 is the default encoding in the dialog
        File csv = new File(context.getCacheDir(), "students.csv");
        try (Writer out = new OutputStreamWriter(new FileOutputStream(csv), "windows-1251")) {
            for (int i = 0; i < STUDENTS_IN_FILE; i++) {
                out.write("Прізвище" + i + ";Ім'я" + i + ";По батькові;;;;Примітка\r\n");
            }
        }
        return csv;
    }

    private void runAllTasks() {
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }
}
