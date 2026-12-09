package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.dialogs.SumEntryAUDDialog;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** A teacher works out the rating: the marks of chosen classes add up to points per student. */
@RunWith(AndroidJUnit4.class)
public class RatingTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams", "Brown");
        long lab1 = journal.addClass("L1", "2026-09-01");
        long lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(journal.student(0), lab1, 5).mark(journal.student(1), lab1, 4)
                .mark(journal.student(0), lab2, 3).absent(journal.student(1), lab2);
    }

    @Test
    public void marksOfClasses_addUpToTheRating_andBackToTheMarks() {
        teacher.launch();
        teacher.menu(R.id.menu_blank_type_select);
        assertEquals("IT-11  |  Math - Math", teacher.topic());
        assertTrue("no columns yet", teacher.classHeaders().isEmpty());

        addColumn("L1");
        addColumn("L2");

        assertEquals(2, teacher.classHeaders().size());
        assertEquals("5", teacher.mark("Adams", "L1"));
        assertEquals("3", teacher.mark("Adams", "L2"));
        assertEquals("4", teacher.mark("Brown", "L1"));
        assertEquals("an absence: otherwise 0", "0", teacher.mark("Brown", "L2"));

        // The rating survives turning the device
        teacher.rotate();
        assertEquals("IT-11  |  Math - Math", teacher.topic());
        assertEquals("5", teacher.mark("Adams", "L1"));

        // Back to the marks of the class type
        teacher.menu(R.id.menu_blank_type_select);
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
        assertEquals("5", teacher.mark("Adams", "L1"));

        // The app opens on the marks; the rating's columns are kept
        teacher.relaunch();
        assertEquals("IT-11  |  Math - Math  |  Lab", teacher.topic());
        teacher.menu(R.id.menu_blank_type_select);
        assertEquals(2, teacher.classHeaders().size());
        assertEquals("0", teacher.mark("Brown", "L2"));
    }

    @Test
    public void ratingTile_inTheClassTypePanel_opensTheRating() {
        teacher.launch();
        teacher.tap(R.id.btn_class_type_choice);
        teacher.tile(teacher.string(R.string.menu_blank_type_summary));

        assertEquals("IT-11  |  Math - Math", teacher.topic());
        onView(withId(R.id.btn_class_type_choice))
                .check(matches(withText(teacher.string(R.string.menu_blank_type_summary))));
    }

    /** A column of the rating, of the points of a Lab class. */
    private void addColumn(String classAbbr) {
        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL_SUM));
        assertTrue(teacher.isShown(SumEntryAUDDialog.TAG));
        pick(R.id.spinner2, "Lab - Lab");
        pick(R.id.spinner3, classAbbr);
        teacher.ok();
        assertFalse(teacher.isShown(SumEntryAUDDialog.TAG));
    }

    private void pick(int spinnerId, String item) {
        onView(allOf(withId(spinnerId), isDisplayed())).perform(Teacher.scrollIntoView(), click());
        onView(withText(startsWith(item))).inRoot(isPlatformPopup()).perform(click());
    }
}
