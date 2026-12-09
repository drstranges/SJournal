package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A teacher installs the app and, with nothing in it, gets to the first mark of a new journal
 * by following the setup checklist; the next day it is all there.
 */
@RunWith(AndroidJUnit4.class)
public class FirstJournalTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Test
    public void fromAFreshInstallToTheFirstMark() {
        teacher.launch();
        onView(withId(R.id.blankSetup)).check(matches(isDisplayed()));
        onView(withId(R.id.blankSetupProgressText))
                .check(matches(withText(teacher.string(R.string.blank_setup_progress, 0))));

        // 1. A group
        onView(allOf(withId(R.id.stepButton), isDescendantOfA(withId(R.id.blankSetupGroup))))
                .perform(click());
        teacher.addTile();
        teacher.type(R.id.edit, "IT-11").ok();
        teacher.tile("IT-11");
        onView(withId(R.id.blankSetupProgressText))
                .check(matches(withText(teacher.string(R.string.blank_setup_progress, 1))));
        onView(withId(R.id.btn_group_choice)).check(matches(withText("IT-11")));

        // 2. A subject: the subject panel is next
        teacher.addTile();
        teacher.type(R.id.edit1, "Math").type(R.id.edit2, "Mathematics").ok();
        teacher.tile("Math");

        // 3. A class type: the journal is made
        teacher.addTile();
        teacher.type(R.id.edit1, "Lab").type(R.id.edit2, "Laboratory").ok();
        teacher.tile("Lab");

        onView(withId(R.id.blankSetup)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        assertEquals("IT-11  |  Math - Mathematics  |  Lab", teacher.topic());

        // No students yet: the card offers to add them
        onView(withId(R.id.blankPlaceholderTitle)).check(matches(withText(
                teacher.string(R.string.blank_no_students_title, "IT-11"))));
        teacher.tap(R.id.blankPlaceholderSecondButton);
        teacher.type(R.id.editLastName, "Shevchenko").type(R.id.editFirstName, "Taras").ok();
        assertEquals(1, teacher.studentNames().size());
        assertTrue(teacher.studentNames().get(0), teacher.studentNames().get(0)
                .startsWith("Shevchenko"));

        // No classes yet: the + column adds one
        onView(withId(R.id.blankPlaceholderTitle)).check(matches(withText(
                teacher.string(R.string.blank_no_classes_title))));
        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL));
        teacher.type(R.id.editAbbr, "L1").type(R.id.editTheme, "Sets").ok();
        onView(withId(R.id.blankPlaceholder)).check(matches(not(isDisplayed())));
        assertEquals(CeilType.NO_MARK, teacher.markType("Shevchenko", "L1"));

        // The first mark: tap the cell, tap 5
        teacher.tapCell(teacher.markCell("Shevchenko", "L1"));
        teacher.giveMark(5);
        assertEquals("5", teacher.mark("Shevchenko", "L1"));
        assertEquals(CeilType.MARK, teacher.markType("Shevchenko", "L1"));

        // It is all there the next day
        teacher.relaunch();
        assertEquals("IT-11  |  Math - Mathematics  |  Lab", teacher.topic());
        assertEquals("5", teacher.mark("Shevchenko", "L1"));
    }
}
