package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * A teacher marks the students in a class: a mark, an absence, a note, a mark off the scale;
 * changes it and takes it back. The absences under the class add up.
 */
@RunWith(AndroidJUnit4.class)
public class MarksTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private Given.Journal journal;

    @Before
    public void setUp() {
        journal = Given.journal("Adams", "Brown");
        journal.addClass("L1", "2026-09-01");
    }

    @Test
    public void markThenAbsenceThenNote_eachReplacesTheLast() {
        teacher.launch();
        assertEquals("0", teacher.absentCount("L1"));

        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.giveMark(5);
        assertEquals("5", teacher.mark("Adams", "L1"));
        assertEquals(CeilType.MARK, teacher.markType("Adams", "L1"));

        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.markGrid(Teacher.ABSENT);
        assertEquals(teacher.string(R.string.symbol_absent), teacher.mark("Adams", "L1"));
        assertEquals(CeilType.ABSENT, teacher.markType("Adams", "L1"));
        assertEquals("1", teacher.absentCount("L1"));

        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.noteGrid(Teacher.PLUS);
        assertEquals("+", teacher.mark("Adams", "L1"));
        assertEquals(CeilType.SYMBOL, teacher.markType("Adams", "L1"));
        assertEquals("0", teacher.absentCount("L1"));

        assertEquals("the other student is untouched", "", teacher.mark("Brown", "L1"));
    }

    @Test
    public void markOffTheScale_andANoteOfItsOwn_areTypedIn() {
        teacher.launch();

        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.markGrid(Teacher.OTHER_MARK);
        teacher.alertEnter("100");
        assertEquals("100", teacher.mark("Adams", "L1"));
        assertFalse(teacher.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));

        teacher.tapCell(teacher.markCell("Brown", "L1"));
        teacher.noteGrid(Teacher.OTHER_NOTE);
        teacher.alertEnter("ok");
        assertEquals("ok", teacher.mark("Brown", "L1"));
    }

    @Test
    public void markTakenBack_leavesTheCellEmpty() {
        journal.absent(journal.student(0), journal.addClass("L2", "2026-09-08"));
        teacher.launch();
        assertEquals("1", teacher.absentCount("L2"));

        teacher.tapCell(teacher.markCell("Adams", "L2"));
        teacher.tap(R.id.button_delete);

        assertEquals("", teacher.mark("Adams", "L2"));
        assertEquals(CeilType.NO_MARK, teacher.markType("Adams", "L2"));
        assertEquals("0", teacher.absentCount("L2"));
    }

    @Test
    public void newMark_hasNothingToTakeBack() {
        teacher.launch();
        teacher.tapCell(teacher.markCell("Adams", "L1"));

        onView(withId(R.id.button_delete)).check(matches(not(isDisplayed())));
    }

    @Test
    public void markDialogOpenWhileTheDeviceIsTurned_stillSavesTheMark() {
        teacher.launch();
        teacher.tapCell(teacher.markCell("Adams", "L1"));

        teacher.rotate();
        teacher.giveMark(7);

        assertEquals("7", teacher.mark("Adams", "L1"));
        teacher.rotate();
        assertEquals("7", teacher.mark("Adams", "L1"));
    }

    @Test
    public void kindsOfAbsence_fromSettings_chosenInASecondList() {
        Given.pref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н, нп");
        teacher.launch();

        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.markGrid(Teacher.ABSENT);
        teacher.alertItem("нп");

        assertEquals("нп", teacher.mark("Adams", "L1"));
        assertEquals(CeilType.ABSENT, teacher.markType("Adams", "L1"));
        assertEquals("an excused absence is an absence too", "1", teacher.absentCount("L1"));
    }

    @Test
    public void marksAreKept_whenTheAppIsClosed() {
        teacher.launch();
        teacher.tapCell(teacher.markCell("Adams", "L1"));
        teacher.giveMark(9);
        teacher.tapCell(teacher.markCell("Brown", "L1"));
        teacher.markGrid(Teacher.ABSENT);

        teacher.backgroundAndBack();
        assertEquals("9", teacher.mark("Adams", "L1"));

        teacher.relaunch();
        assertEquals("9", teacher.mark("Adams", "L1"));
        assertEquals(CeilType.ABSENT, teacher.markType("Brown", "L1"));
        assertEquals("1", teacher.absentCount("L1"));
    }
}
