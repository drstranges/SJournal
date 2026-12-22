package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.dialogs.FinalColumnDialog;
import com.drprog.sjournal.dialogs.FinalGradeDialog;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.util.Arrays;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A teacher gives the final grades: the grade of the semester in the rating, then the table of
 * every semester with the columns of a school (year, exam, final) or of a university (exam,
 * total, grade by a scale).
 */
@RunWith(AndroidJUnit4.class)
public class FinalGradesTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams", "Brown");
        long lab1 = journal.addClass("L1", "2026-09-01");
        long lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(journal.student(0), lab1, 5).mark(journal.student(1), lab1, 4)
                .mark(journal.student(0), lab2, 4).absent(journal.student(1), lab2);
        // The rating of semester 1: Adams 9 points, average 4.5; Brown 4 points, average 2.0
        journal.ratingColumn(lab1).ratingColumn(lab2);
    }

    private String semester(int number) {
        return teacher.string(R.string.menu_semester_format, number);
    }

    private String title(int resId) {
        return teacher.string(resId);
    }

    private void openFinalGrades() {
        teacher.tap(R.id.btn_class_type_choice);
        teacher.tile(title(R.string.final_grades));
        assertEquals("IT-11  |  Math - Math  |  " + title(R.string.final_grades), teacher.topic());
    }

    private void addColumns(int setResId) {
        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL_FINAL));
        teacher.alertItem(title(setResId));
    }

    /** Opens the grade and types it in "…". */
    private void typeGrade(String lastName, String column, String grade) {
        teacher.tapCell(teacher.gradeCell(lastName, column));
        teacher.markGrid(Teacher.OTHER_GRADE);
        teacher.alertEnter(grade);
        assertFalse(teacher.isShown(FinalGradeDialog.TAG));
    }

    private void giveGrade(String lastName, String column, int mark) {
        teacher.tapCell(teacher.gradeCell(lastName, column));
        assertTrue(teacher.isShown(FinalGradeDialog.TAG));
        teacher.giveMark(mark);
        assertFalse(teacher.isShown(FinalGradeDialog.TAG));
    }

    @Test
    public void rating_hasTheGradeOfTheSemester_calculatedUntilSetByHand() {
        String finalGrade = title(R.string.final_grade);
        teacher.launch();
        teacher.menu(R.id.menu_blank_type_select);

        assertEquals(Arrays.asList(finalGrade), teacher.finalHeaders());
        assertEquals("4.5 rounds up", "5", teacher.grade("Adams", finalGrade));
        assertEquals("2", teacher.grade("Brown", finalGrade));
        assertFalse(teacher.isSetByHand("Brown", finalGrade));

        giveGrade("Brown", finalGrade, 3);
        assertEquals("3", teacher.grade("Brown", finalGrade));
        assertTrue(teacher.isSetByHand("Brown", finalGrade));

        // It survives turning the device and closing the app
        teacher.rotate();
        assertEquals("3", teacher.grade("Brown", finalGrade));
        teacher.rotate();
        teacher.relaunch();
        teacher.menu(R.id.menu_blank_type_select);
        assertEquals("3", teacher.grade("Brown", finalGrade));

        // The header's menu: the grades are the sums of points now, but not the one set by hand
        teacher.tapCell(teacher.finalHeader(finalGrade));
        teacher.alertItem(title(R.string.final_menu_source));
        teacher.alertItem(title(R.string.final_source_results));
        assertEquals("9", teacher.grade("Adams", finalGrade));
        assertEquals("3", teacher.grade("Brown", finalGrade));

        // Deleted: calculated again
        teacher.tapCell(teacher.finalHeader(finalGrade));
        teacher.alertItem(title(R.string.final_menu_delete_all));
        teacher.alertOk();
        assertEquals("4", teacher.grade("Brown", finalGrade));
        assertFalse(teacher.isSetByHand("Brown", finalGrade));
    }

    @Test
    public void school_yearGradeOfTwoSemesters_examAndFinal() {
        String year = title(R.string.final_col_year);
        String exam = title(R.string.final_col_exam);
        String finalGrade = title(R.string.final_col_final);
        teacher.launch();
        teacher.chooseSemester(2);
        openFinalGrades();
        onView(withId(R.id.btn_class_type_choice))
                .check(matches(withText(title(R.string.final_grades))));
        assertEquals(Arrays.asList(semester(1), semester(2)), teacher.finalHeaders());
        assertEquals("from the rating of semester 1", "5", teacher.grade("Adams", semester(1)));
        assertEquals("no rating in semester 2 yet", "", teacher.grade("Adams", semester(2)));

        giveGrade("Adams", semester(2), 8);
        giveGrade("Brown", semester(2), 5);

        // Semesters 1 and 2 are offered for the year
        addColumns(R.string.final_set_year_exam);
        teacher.alertOk();

        assertEquals(Arrays.asList(semester(1), semester(2), year, exam, finalGrade),
                     teacher.finalHeaders());
        assertEquals("(5 + 8) / 2 rounds up", "7", teacher.grade("Adams", year));
        assertEquals("(2 + 5) / 2", "4", teacher.grade("Brown", year));
        assertEquals("no exam yet", "", teacher.grade("Adams", finalGrade));

        giveGrade("Adams", exam, 10);
        assertEquals("(7 + 10) / 2 rounds up", "9", teacher.grade("Adams", finalGrade));
        assertFalse(teacher.isSetByHand("Adams", finalGrade));

        // The same set again adds nothing
        addColumns(R.string.final_set_year_exam);
        teacher.alertOk();
        assertEquals(5, teacher.finalHeaders().size());

        // The table survives turning the device; the app opens on the marks, the table is kept
        teacher.rotate();
        assertEquals("9", teacher.grade("Adams", finalGrade));
        teacher.rotate();
        teacher.relaunch();
        openFinalGrades();
        assertEquals("9", teacher.grade("Adams", finalGrade));
        assertEquals("10", teacher.grade("Adams", exam));

        // Back to the marks
        teacher.menu(R.id.menu_blank_type_select);
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
    }

    @Test
    public void university_pointsExamTotal_andTheGradeByAScale() {
        String exam = title(R.string.final_col_exam);
        String total = title(R.string.final_col_total);
        String grade = title(R.string.final_col_grade);
        // The first grade of the scale, e.g. "A" or "A · відмінно"
        String top = title(R.string.final_scale_100).split("\n")[0].split("\\|")[1];
        teacher.launch();
        teacher.menu(R.id.menu_blank_final);
        assertEquals("the average", "5", teacher.grade("Adams", semester(1)));

        // The set says the semester will be in points; Cancel leaves it as it was
        addColumns(R.string.final_set_exam100);
        teacher.alertButton(android.R.id.button2);
        assertEquals(Arrays.asList(semester(1)), teacher.finalHeaders());
        assertEquals("5", teacher.grade("Adams", semester(1)));

        addColumns(R.string.final_set_exam100);
        teacher.alertOk();
        assertEquals(Arrays.asList(semester(1), exam, total, grade), teacher.finalHeaders());
        assertEquals("the sum of points", "9", teacher.grade("Adams", semester(1)));

        typeGrade("Adams", exam, "85");
        typeGrade("Brown", exam, "30");
        assertEquals("94", teacher.grade("Adams", total));
        assertEquals(top, teacher.grade("Adams", grade));
        assertEquals("34", teacher.grade("Brown", total));
        assertFalse("below 35", top.equals(teacher.grade("Brown", grade)));

        // The column's settings: renamed, then deleted after asking
        teacher.tapCell(teacher.finalHeader(grade));
        assertTrue(teacher.isShown(FinalColumnDialog.TAG));
        teacher.type(R.id.edit_title, "ECTS").ok();
        assertFalse(teacher.isShown(FinalColumnDialog.TAG));
        assertEquals(Arrays.asList(semester(1), exam, total, "ECTS"), teacher.finalHeaders());
        assertEquals(top, teacher.grade("Adams", "ECTS"));

        teacher.tapCell(teacher.finalHeader("ECTS"));
        teacher.tap(R.id.button_delete);
        teacher.alertOk();
        assertEquals(Arrays.asList(semester(1), exam, total), teacher.finalHeaders());
        assertEquals("94", teacher.grade("Adams", total));
    }
}
