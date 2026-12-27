package com.drprog.sjournal.usecase;

import android.app.DialogFragment;
import android.graphics.Typeface;
import android.widget.GridView;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.FinalColumnDialog;
import com.drprog.sjournal.dialogs.FinalGradeDialog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * A teacher gives the final grades: the grade of the semester in the Rating, calculated until
 * set by hand; then, in the Final grades table, the grades of every semester with the columns
 * the school or university asks for: a year grade, an exam, a total, a grade by a scale.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class FinalGradesUseCaseTest {
    /** The menu of a semester's grades. */
    private static final int KEEP = 0;
    private static final int SOURCE = 1;
    private static final int DELETE_ALL = 2;
    /** The ready sets of "+". */
    private static final int SET_YEAR = 0;
    private static final int SET_YEAR_EXAM = 1;
    private static final int SET_EXAM_100 = 2;
    private static final int SET_CREDIT = 3;
    private static final int SET_OWN = 4;

    private JournalApp app;
    private JournalApp.Journal journal;
    private long ann;
    private long bob;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        ann = journal.student(0);
        bob = journal.student(1);
        long lab1 = journal.addClass("L1", "2026-09-01");
        long lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(ann, lab1, 5);
        journal.mark(bob, lab1, 4);
        journal.mark(ann, lab2, 4);
        journal.absent(bob, lab2);
        // The rating of semester 1: Adams 9 points, avg 4.5; Brown 4 points, avg 2.0
        entry(lab1, 0);
        entry(lab2, 0);
    }

    @After
    public void tearDown() {
        app.close();
    }

    /** A column of the rating; otherwise: the points of an absence or an empty cell, or null. */
    private void entry(long classId, Integer otherwise) {
        SummaryEntry entry = new SummaryEntry(
                app.db().groups.get(journal.groupId).getSemester(), journal.groupId,
                journal.subjectId, journal.classTypeId, classId);
        entry.setOtherwise(otherwise);
        app.db().summaryEntries.insert(entry);
    }

    /** A review of v0.14.1: "all fives, and the grade came out as 4". */
    @Test
    public void allFives_giveAFive_withAnEmptyCellAnAbsenceOrANoteAmongThem() {
        for (SummaryEntry entry : app.db().summaryEntries.getAll(null)) {
            app.db().summaryEntries.delete(entry.getId());
        }
        for (int i = 1; i <= 4; i++) {
            long quiz = journal.addClass("Q" + i, "2026-10-0" + i);
            journal.mark(ann, quiz, 5);
            journal.mark(bob, quiz, 5);
            entry(quiz, null);
        }
        long missed = journal.addClass("Q5", "2026-10-05"); // empty for ann
        journal.absent(bob, missed);
        entry(missed, null);
        long note = journal.addClass("Q6", "2026-10-06");
        journal.symbol(ann, note, "5-");
        entry(note, null);

        openRating();

        String semester = FinalColumn.semesterKey(1);
        assertEquals("5", text(ann, semester));
        assertEquals("5", text(bob, semester));
        assertEquals(List.of("20", "5.0"), app.summaryResults(ann));
        assertEquals(List.of("20", "5.0"), app.summaryResults(bob));
    }

    private void openRating() {
        app.launch();
        app.menu(R.id.menu_blank_type_select);
    }

    private void openFinal() {
        app.launch();
        app.menu(R.id.menu_blank_final);
    }

    private TextView grade(long studentId, String key) {
        for (TextView cell : app.cells(CeilType.FINAL)) {
            BlankTagHandler tag = (BlankTagHandler) cell.getTag();
            if (tag.getStudentId() == studentId && key.equals(tag.getKey())) return cell;
        }
        throw new AssertionError("no grade " + key + " of " + studentId);
    }

    private String text(long studentId, String key) {
        return grade(studentId, key).getText().toString();
    }

    private static int style(TextView cell) {
        return cell.getTypeface() == null ? Typeface.NORMAL : cell.getTypeface().getStyle();
    }

    private List<String> headers() {
        List<String> titles = new ArrayList<String>();
        for (TextView cell : app.cells(CeilType.FINAL_COLUMN)) {
            titles.add(cell.getText().toString());
        }
        return titles;
    }

    private TextView header(String title) {
        for (TextView cell : app.cells(CeilType.FINAL_COLUMN)) {
            if (title.contentEquals(cell.getText())) return cell;
        }
        throw new AssertionError("no column " + title + " in " + headers());
    }

    private List<FinalColumn> columns() {
        return app.db().finalColumns.getColumns(journal.groupId, journal.subjectId);
    }

    private String key(String title) {
        for (FinalColumn column : columns()) {
            if (title.equals(column.getTitle())) return column.key();
        }
        throw new AssertionError("no column " + title);
    }

    private GridView markTiles() {
        DialogFragment dialog = (DialogFragment) app.fragment(FinalGradeDialog.TAG);
        GridView grid = (GridView) dialog.getDialog().findViewById(R.id.gridViewMarks);
        assertNotNull(grid);
        return grid;
    }

    /** Taps the grade and picks the mark of the default scale, 1 to 12. */
    private void setGrade(long studentId, String key, int mark) {
        app.tap(grade(studentId, key));
        GridView grid = markTiles();
        grid.performItemClick(null, mark - 1, grid.getAdapter().getItemId(mark - 1));
        app.settle();
    }

    /** Taps the grade and types it in "…". */
    private void typeGrade(long studentId, String key, String text) {
        app.tap(grade(studentId, key));
        GridView grid = markTiles();
        int last = grid.getAdapter().getCount() - 1;
        grid.performItemClick(null, last, grid.getAdapter().getItemId(last));
        app.settle();
        app.enterAndConfirm(text);
    }

    private void addSet(int set) {
        app.tap(app.cell(CeilType.ADD_COL_CEIL_FINAL));
        app.menuItem(set);
    }

    private void startSemester(int semester) {
        StudyGroup group = app.db().groups.get(journal.groupId);
        group.setSemester(semester);
        app.db().groups.update(journal.groupId, group);
    }

    //============================= The Rating =====================================================

    @Test
    public void rating_hasTheFinalGradeOfTheSemester_theAverageRounded() {
        openRating();

        assertEquals(List.of("Final"), headers());
        assertEquals("4.5 rounds up", "5", text(ann, "S1"));
        assertEquals("2", text(bob, "S1"));
        assertEquals("calculated: italic", Typeface.ITALIC, style(grade(ann, "S1")));
        assertEquals("the results before it", List.of("9", "4.5"), app.summaryResults(ann));
    }

    @Test
    public void aGradeSetByHand_isBold_andDeleteBringsTheCalculatedBack() {
        openRating();

        setGrade(bob, "S1", 3);

        assertFalse(app.isShown(FinalGradeDialog.TAG));
        assertEquals("3", text(bob, "S1"));
        assertEquals(Typeface.BOLD, grade(bob, "S1").getTypeface().getStyle());
        assertEquals("the other student's is as it was", "5", text(ann, "S1"));

        app.tap(grade(bob, "S1"));
        ((android.app.AlertDialog) ((DialogFragment) app.fragment(FinalGradeDialog.TAG))
                .getDialog()).getButton(android.content.DialogInterface.BUTTON_NEUTRAL)
                .performClick();
        app.settle();

        assertEquals("2", text(bob, "S1"));
        assertEquals(Typeface.ITALIC, style(grade(bob, "S1")));
    }

    @Test
    public void aGrade_canBeAnyText() {
        openRating();

        typeGrade(bob, "S1", "n/a");

        assertEquals("n/a", text(bob, "S1"));
        app.rotate();
        assertEquals("n/a", text(bob, "S1"));
    }

    @Test
    public void semesterMenu_calculatesFromTheResults_keepsTheGrades_deletesThoseSetByHand() {
        openRating();

        app.tap(header("Final"));
        app.menuItem(SOURCE);
        app.menuItem(1);
        assertEquals("the sum of points", "9", text(ann, "S1"));
        assertEquals("4", text(bob, "S1"));

        app.tap(header("Final"));
        app.menuItem(KEEP);
        assertEquals(app.string(R.string.final_kept, 2), app.toast());
        assertEquals(Typeface.BOLD, grade(ann, "S1").getTypeface().getStyle());
        // Kept: a new mark changes the rating, not the grade
        app.tap(header("Final"));
        app.menuItem(SOURCE);
        app.menuItem(0);
        assertEquals("9", text(ann, "S1"));

        app.tap(header("Final"));
        app.menuItem(DELETE_ALL);
        app.confirm();
        assertEquals("the average again", "5", text(ann, "S1"));
        assertEquals("2", text(bob, "S1"));
    }

    //============================= The Final grades table =========================================

    @Test
    public void finalGrades_showEverySemester_withTheGradeSetInTheRating() {
        openRating();
        setGrade(bob, "S1", 3);
        startSemester(2);

        openFinal();

        assertEquals("IT-11  |  Math - Math  |  Final grades", app.topic());
        assertEquals(List.of("Semester 1", "Semester 2"), headers());
        assertEquals("5", text(ann, "S1"));
        assertEquals("3", text(bob, "S1"));
        assertEquals("no rating in the new semester yet", "", text(ann, "S2"));
        assertEquals("Final grades", app.text(R.id.btn_class_type_choice));
    }

    @Test
    public void finalGradesTile_opensTheTable_andTheToggleGoesBackToTheMarks() {
        app.launch();
        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE,
                       ClassTypeChoiceFragment.TILE_FINAL);
        assertEquals(List.of("Semester 1"), headers());

        app.rotate();
        assertEquals("still the table", List.of("Semester 1"), headers());

        app.menu(R.id.menu_blank_type_select);
        assertTrue(app.cells(CeilType.FINAL).isEmpty());
        assertEquals("5", app.mark(ann, app.db().classes.getClasses(
                journal.groupId, journal.subjectId, journal.classTypeId, 1).get(0).getId()));
    }

    @Test
    public void school_yearGradeExamAndFinal() {
        startSemester(2);
        openFinal();
        setGrade(ann, "S2", 8);
        setGrade(bob, "S2", 5);

        addSet(SET_YEAR_EXAM);
        assertEquals(app.string(R.string.final_year_semesters), app.alertTitle());
        app.confirm();

        assertEquals(List.of("Semester 1", "Semester 2", "Year", "Exam", "Final"), headers());
        assertEquals("(5 + 8) / 2 rounds up", "7", text(ann, key("Year")));
        assertEquals("(2 + 5) / 2", "4", text(bob, key("Year")));
        assertEquals("no exam yet", "", text(ann, key("Final")));

        setGrade(ann, key("Exam"), 10);

        assertEquals("10", text(ann, key("Exam")));
        assertEquals("(7 + 10) / 2 rounds up", "9", text(ann, key("Final")));
        assertEquals("", text(bob, key("Final")));

        // The council decides otherwise: any calculated grade can be set by hand
        setGrade(ann, key("Final"), 8);
        assertEquals("8", text(ann, key("Final")));
        assertEquals(Typeface.BOLD, grade(ann, key("Final")).getTypeface().getStyle());
    }

    @Test
    public void school_yearGradeOnly() {
        openFinal();

        addSet(SET_YEAR);
        app.confirm();

        assertEquals(List.of("Semester 1", "Year"), headers());
        assertEquals("semesters 1 and 2 are offered", "S1,S2", columns().get(0).getSources());
        assertEquals("waits for semester 2", "", text(ann, key("Year")));

        // The column's settings keep the semester yet to come
        app.tap(header("Year"));
        JournalApp.Form form = app.form(FinalColumnDialog.TAG);
        assertEquals("every semester, 1 and 2", 3,
                     ((android.view.ViewGroup) form.view(R.id.sources)).getChildCount());
        form.ok();
        assertEquals("S1,S2", columns().get(0).getSources());
    }

    @Test
    public void school_yearGrade_staysWhenTheGroupMovesOnToTheNextYear() {
        startSemester(2);
        openFinal();
        setGrade(ann, "S2", 8);
        addSet(SET_YEAR);
        app.confirm();
        assertEquals("7", text(ann, key("Year")));
        app.close();

        app = new JournalApp();
        startSemester(3);
        openFinal();

        assertEquals(List.of("Semester 1", "Semester 2", "Semester 3", "Year"), headers());
        assertEquals("not of the empty semester 3", "7", text(ann, key("Year")));
    }

    @Test
    public void aSetAlreadyInTheTable_isNotAddedAgain() {
        openFinal();
        addSet(SET_YEAR);
        app.confirm();
        addSet(SET_YEAR);
        app.confirm();
        assertEquals(app.string(R.string.final_set_exists), app.toast());
        assertEquals(1, columns().size());

        // The exam and the final are added to the year grade there is
        addSet(SET_YEAR_EXAM);
        app.confirm();
        assertEquals(List.of("Semester 1", "Year", "Exam", "Final"), headers());
        addSet(SET_YEAR_EXAM);
        app.confirm();
        assertEquals(3, columns().size());

        addSet(SET_EXAM_100);
        app.confirm();
        addSet(SET_EXAM_100);
        assertEquals("in points already: not asked again",
                     app.string(R.string.final_set_exists), app.toast());
        addSet(SET_CREDIT);
        addSet(SET_CREDIT);
        assertEquals(3 + 3 + 1, columns().size());
    }

    @Test
    public void university_setSaysTheSemesterWillBeInPoints_andCancelLeavesItAsItWas() {
        openFinal();

        addSet(SET_EXAM_100);
        assertEquals(app.string(R.string.final_points_message, 1),
                     org.robolectric.Shadows.shadowOf(app.alert()).getMessage().toString());
        app.alert().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();

        assertEquals(List.of("Semester 1"), headers());
        assertEquals("still the average", "5", text(ann, "S1"));
    }

    @Test
    public void university_pointsExamTotalAndTheGradeByScale() {
        openFinal();

        addSet(SET_EXAM_100);
        app.confirm();

        assertEquals("one semester: not asked which",
                     List.of("Semester 1", "Exam", "Total", "Grade"), headers());
        assertEquals("the semester's grade is its points now", "9", text(ann, "S1"));
        assertEquals("", text(ann, key("Total")));

        typeGrade(ann, key("Exam"), "85");
        typeGrade(bob, key("Exam"), "30");

        assertEquals("94", text(ann, key("Total")));
        assertEquals("A", text(ann, key("Grade")));
        assertEquals("34", text(bob, key("Total")));
        assertEquals("below 35", "F", text(bob, key("Grade")));
        typeGrade(bob, key("Exam"), "40");
        assertEquals("44: from 35", "FX", text(bob, key("Grade")));
    }

    @Test
    public void university_credit_inTheSemesterAsked() {
        startSemester(2);
        openFinal();
        typeGrade(ann, "S2", "75");
        typeGrade(bob, "S2", "40");

        addSet(SET_CREDIT);
        assertEquals(app.string(R.string.final_choose_semester), app.alertTitle());
        app.menuItem(1);
        app.confirm();

        assertEquals(List.of("Semester 1", "Semester 2", "Credit · 2"), headers());
        assertEquals("pass", text(ann, key("Credit")));
        assertEquals("fail", text(bob, key("Credit")));
    }

    //============================= A column of one's own ==========================================

    @Test
    public void ownColumn_isAdded_changed_andDeleted() {
        openFinal();
        addSet(SET_OWN);
        JournalApp.Form form = app.form(FinalColumnDialog.TAG);
        form.ok();
        assertTrue("a name is asked for", app.isShown(FinalColumnDialog.TAG));

        form.type(R.id.edit_title, "Project");
        form.ok();

        assertEquals("after all semesters", List.of("Semester 1", "Project"), headers());
        setGrade(ann, key("Project"), 7);

        // Now the sum of the semester and the project
        app.tap(header("Project"));
        form = app.form(FinalColumnDialog.TAG);
        assertEquals("Project", form.text(R.id.edit_title));
        form.type(R.id.edit_title, "Sum");
        app.tap(form.view(R.id.radio_sum));
        form.ok();
        assertEquals("nothing to add up is chosen", app.string(R.string.final_column_need_sources),
                     app.toast());
        android.view.ViewGroup sources = (android.view.ViewGroup) form.view(R.id.sources);
        assertEquals("every semester, semester 1; not the column itself", 2,
                     sources.getChildCount());
        ((android.widget.CheckBox) sources.getChildAt(1)).setChecked(true);
        form.ok();

        assertEquals(List.of("Semester 1", "Sum"), headers());
        assertEquals("the grade set by hand stays", "7", text(ann, key("Sum")));
        assertEquals("calculated: the semester alone", "2", text(bob, key("Sum")));

        app.tap(header("Sum"));
        app.tap(app.form(FinalColumnDialog.TAG).view(R.id.button_delete));
        app.confirm();

        assertEquals(List.of("Semester 1"), headers());
        assertTrue(columns().isEmpty());
        assertTrue("its grades go with it", app.db().finalGrades
                .getGrades(journal.groupId, journal.subjectId).isEmpty());
    }

    @Test
    public void deletingAColumn_saysWhatIsCalculatedFromIt_andThoseGoOnWithoutIt() {
        openFinal();
        addSet(SET_EXAM_100);
        app.confirm();
        typeGrade(ann, key("Exam"), "85");
        assertEquals("94", text(ann, key("Total")));

        app.tap(header("Exam"));
        app.tap(app.form(FinalColumnDialog.TAG).view(R.id.button_delete));
        String message = org.robolectric.Shadows.shadowOf(app.alert()).getMessage().toString();
        assertTrue(message, message.contains(
                app.string(R.string.final_column_delete_used, "Total")));
        app.confirm();

        assertEquals(List.of("Semester 1", "Total", "Grade"), headers());
        assertEquals("not left empty for a column that is no more", "9",
                     text(ann, key("Total")));
        assertEquals("F", text(ann, key("Grade")));
        assertEquals("S1", columns().get(0).getSources());
    }

    @Test
    public void ownColumn_byAScale_keepsWhatIsTypedOnRotation() {
        openFinal();
        addSet(SET_OWN);
        JournalApp.Form form = app.form(FinalColumnDialog.TAG);
        form.type(R.id.edit_title, "Letter");
        app.tap(form.view(R.id.radio_scale));
        form.ok();
        assertEquals(app.string(R.string.final_column_need_scale), app.toast());
        app.tap(form.view(R.id.button_add_rule));
        android.view.ViewGroup row =
                (android.view.ViewGroup) ((android.view.ViewGroup) form.view(R.id.scale_rows))
                        .getChildAt(0);
        ((TextView) row.getChildAt(1)).setText("5");
        ((TextView) row.getChildAt(3)).setText("good");
        form.type(R.id.edit_otherwise, "poor");

        app.rotate();
        form = app.form(FinalColumnDialog.TAG);
        assertEquals("Letter", form.text(R.id.edit_title));
        assertEquals("poor", form.text(R.id.edit_otherwise));
        assertEquals(1, ((android.view.ViewGroup) form.view(R.id.scale_rows)).getChildCount());
        form.ok();

        assertEquals(List.of("Semester 1", "Letter"), headers());
        assertEquals("good", text(ann, key("Letter")));
        assertEquals("poor", text(bob, key("Letter")));
    }
}
