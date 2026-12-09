package com.drprog.sjournal.usecase;

import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.NumberPicker;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.dialogs.SumEntryAUDDialog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * A new semester starts: the teacher moves the group on, and its journals start empty, with the
 * same students. The past semester is still there to look back at.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SemesterUseCaseTest {

    private JournalApp app;
    private JournalApp.Journal journal;
    private long firstSemesterClass;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        firstSemesterClass = journal.addClass("L1", "2026-02-01");
        journal.mark(journal.student(0), firstSemesterClass, 9);
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void nextSemester_startsAnEmptyJournal_andThePastOneStays() {
        app.launch();
        assertEquals(app.string(R.string.menu_semester_format, 1), semesterMenuTitle());

        chooseSemester(2);

        assertEquals(2, app.db().groups.get(journal.groupId).getSemester());
        assertEquals(app.string(R.string.menu_semester_format, 2), semesterMenuTitle());
        assertTrue(app.cells(CeilType.CLASS).isEmpty());
        assertEquals("the same students", 2, app.cells(CeilType.STUDENT).size());
        assertEquals(app.string(R.string.blank_no_classes_title),
                     app.text(R.id.blankPlaceholderTitle));

        // A class now is in the 2nd semester
        app.tap(app.cell(CeilType.ADD_COL_CEIL));
        app.form(BlankFragment.KEY_DIALOG_CLASS_AUD).type(R.id.editAbbr, "L1").ok();
        StudyClass added = app.db().classes.getAll(null).get(1);
        assertEquals(2, added.getSemester());
        assertEquals(1, app.cells(CeilType.CLASS).size());

        // Back to the 1st: its classes and marks
        chooseSemester(1);
        assertEquals(1, app.cells(CeilType.CLASS).size());
        assertEquals("9", app.mark(journal.student(0), firstSemesterClass));
    }

    @Test
    public void summaryOfASemester_isOfItsOwnColumns() {
        app.launch();
        app.menu(R.id.menu_blank_type_select);
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        app.form(SumEntryAUDDialog.TAG).select(R.id.spinner2, app.db().classTypes.get(
                journal.classTypeId)).select(R.id.spinner3, app.db().classes.get(
                firstSemesterClass)).ok();
        assertEquals(1, app.cells(CeilType.SUM_ENTRY).size());

        chooseSemester(2);
        assertTrue(app.cells(CeilType.SUM_ENTRY).isEmpty());

        chooseSemester(1);
        List<SummaryEntry> entries = app.db().summaryEntries.getEntries(journal.groupId,
                                                                        journal.subjectId, 1);
        assertEquals(1, entries.size());
        assertEquals("9", app.mark(journal.student(0), entries.get(0).getId()));
    }

    @Test
    public void choosingTheSameSemester_changesNothing() {
        app.launch();
        chooseSemester(1);

        assertEquals(1, app.db().groups.get(journal.groupId).getSemester());
        assertEquals(1, app.cells(CeilType.CLASS).size());
    }

    @Test
    public void semesterItem_isShown_whenTheMenuIsMadeAfterTheJournalLoaded() {
        app.launch();

        app.rebuildMenu();

        assertEquals(app.string(R.string.menu_semester_format, 1), semesterMenuTitle());
    }

    private void chooseSemester(int semester) {
        app.menu(R.id.menu_semester_select);
        assertEquals(app.string(R.string.dialog_semester_choice_title), app.alertTitle());
        NumberPicker picker = findPicker(shadowOf(app.alert()).getView());
        assertNotNull("semester picker", picker);
        picker.setValue(semester);
        app.confirm();
    }

    private String semesterMenuTitle() {
        Menu menu = app.optionsMenu;
        assertTrue(menu.findItem(R.id.menu_semester_select).isVisible());
        return menu.findItem(R.id.menu_semester_select).getTitle().toString();
    }

    private static NumberPicker findPicker(View view) {
        if (view instanceof NumberPicker) return (NumberPicker) view;
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                NumberPicker found = findPicker(((ViewGroup) view).getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
