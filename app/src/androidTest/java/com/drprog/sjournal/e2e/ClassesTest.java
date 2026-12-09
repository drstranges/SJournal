package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.dialogs.AddClassWithAbsentDialog;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.util.List;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** A teacher adds classes, renames and deletes them, and takes the roll. */
@RunWith(AndroidJUnit4.class)
public class ClassesTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private Given.Journal journal;

    @Before
    public void setUp() {
        journal = Given.journal("Adams", "Brown", "Clark");
    }

    @Test
    public void classAdded_byThePlusColumn_isShownByDate() {
        journal.addClass("L1", "2026-09-01");
        teacher.launch();

        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL));
        teacher.type(R.id.editAbbr, "L2").type(R.id.editTheme, "Graphs")
                .type(R.id.editNote, "bring laptops").ok();

        assertFalse(teacher.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        assertEquals("today's class after the one in September", List.of("L1", "L2"),
                     abbrs(teacher.classHeaders()));
        assertEquals(CeilType.NO_MARK, teacher.markType("Clark", "L2"));
    }

    @Test
    public void addingAClass_canBeCancelled() {
        teacher.launch();
        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL));
        teacher.type(R.id.editAbbr, "L1").cancel();

        assertFalse(teacher.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        assertTrue(teacher.classHeaders().isEmpty());
    }

    @Test
    public void classRenamed_fromItsHeader_keepsItsMarks() {
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 7);
        teacher.launch();

        teacher.tapCell(teacher.classCell("L1"));
        teacher.alertItem(teacher.string(R.string.menu_update));
        onView(withId(R.id.editAbbr)).check(matches(withText("L1")));
        teacher.type(R.id.editAbbr, "Lab 1").ok();

        assertEquals(List.of("Lab 1"), abbrs(teacher.classHeaders()));
        assertEquals("7", teacher.mark("Adams", "Lab 1"));
    }

    @Test
    public void classDeleted_withItsMarks_afterAsking() {
        long lab1 = journal.addClass("L1", "2026-09-01");
        long lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(journal.student(0), lab1, 7).mark(journal.student(0), lab2, 9);
        teacher.launch();

        teacher.tapCell(teacher.classCell("L1"));
        teacher.alertItem(teacher.string(R.string.menu_delete));
        teacher.ok();
        onView(withText(teacher.string(R.string.dialog_class_delete_are_you_sure)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();

        assertEquals(List.of("L2"), abbrs(teacher.classHeaders()));
        assertEquals("9", teacher.mark("Adams", "L2"));
    }

    @Test
    public void rollCall_addsTodaysClassWithTheAbsentees() {
        teacher.launch();
        // The card of a journal without classes offers it
        onView(withId(R.id.blankPlaceholderTitle))
                .check(matches(withText(teacher.string(R.string.blank_no_classes_title))));
        teacher.tap(R.id.blankPlaceholderButton);

        assertTrue(teacher.isShown(AddClassWithAbsentDialog.TAG));
        teacher.type(R.id.edit, "L1");
        rollCallTap(0);
        rollCallTap(2);
        onView(withId(R.id.roll_call_absent_count))
                .check(matches(withText(teacher.string(R.string.roll_call_absent_count, 2))));
        onView(withId(R.id.roll_call_present_count))
                .check(matches(withText(teacher.string(R.string.roll_call_present_count, 1))));

        // What is marked survives turning the device
        teacher.rotate();
        onView(withId(R.id.roll_call_absent_count))
                .check(matches(withText(teacher.string(R.string.roll_call_absent_count, 2))));
        teacher.ok();

        assertEquals(CeilType.ABSENT, teacher.markType("Adams", "L1"));
        assertEquals(CeilType.NO_MARK, teacher.markType("Brown", "L1"));
        assertEquals(CeilType.ABSENT, teacher.markType("Clark", "L1"));
        assertEquals("2", teacher.absentCount("L1"));
        onView(withId(R.id.blankPlaceholder)).check(matches(not(isDisplayed())));
    }

    @Test
    public void rollCall_fromTheActionBar_withEveryoneHere() {
        journal.addClass("L1", "2026-09-01");
        teacher.launch();

        teacher.menu(R.id.menu_blank_add_class_absents_select);
        teacher.type(R.id.edit, "L2").ok();

        assertEquals(List.of("L1", "L2"), abbrs(teacher.classHeaders()));
        assertEquals(0, teacher.count(CeilType.ABSENT));
    }

    private void rollCallTap(int position) {
        onData(anything()).inAdapterView(withId(R.id.list)).atPosition(position)
                .perform(click());
    }

    /** "L1\n01.09" -> "L1" */
    private static List<String> abbrs(List<String> headers) {
        return headers.stream().map(h -> h.split("\n")[0]).collect(
                java.util.stream.Collectors.toList());
    }
}
