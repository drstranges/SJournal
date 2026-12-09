package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.io.IOException;
import java.util.List;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A teacher with a year of journals in the app (the sample DB: 4 groups, 137 students, ~18,000
 * marks) goes from journal to journal; the big journals load, scroll, rotate and open cells.
 */
@RunWith(AndroidJUnit4.class)
public class SampleJournalsTest {

    private static final String PROG_LABS = "КН-21  |  Прог - Програмування  |  Лб";

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() throws IOException {
        Given.sampleDb();
        teacher.launch();
    }

    @Test
    public void journalOfTheSample_chosenThroughTheSetup() {
        openProgLabs();

        assertEquals(PROG_LABS, teacher.topic());
        assertEquals(34, teacher.studentNames().size());
        assertEquals(6, teacher.classHeaders().size());

        teacher.relaunch();
        assertEquals("the app opens on the last journal", PROG_LABS, teacher.topic());
    }

    @Test
    public void otherClassType_andOtherGroup_fromTheChoiceBar() {
        openProgLabs();

        teacher.tap(R.id.btn_class_type_choice);
        teacher.tile("Пз");
        assertEquals("КН-21  |  Прог - Програмування  |  Пз", teacher.topic());
        assertEquals(12, teacher.classHeaders().size());

        // Another group asks for its subject and class type
        teacher.tap(R.id.btn_group_choice);
        teacher.tile("КН-22");
        assertTrue(teacher.isShown(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT));
        teacher.tile("Прог");
        teacher.tile("Лб");
        assertEquals("КН-22  |  Прог - Програмування  |  Лб", teacher.topic());
        assertEquals(38, teacher.studentNames().size());
    }

    @Test
    public void lastStudentOfABigJournal_isScrolledTo_andMarked() {
        openProgLabs();
        List<String> names = teacher.studentNames();
        String last = names.get(names.size() - 1).split(" ")[0];
        List<String> headers = teacher.classHeaders();
        String lastClass = headers.get(headers.size() - 1).split("\n")[0];

        teacher.tapCell(teacher.markCell(last, lastClass));
        teacher.giveMark(12);

        assertEquals("12", teacher.mark(last, lastClass));
    }

    @Test
    public void bigJournal_andItsRating_turnWithTheDevice() {
        openProgLabs();

        teacher.rotate();
        assertEquals(PROG_LABS, teacher.topic());
        assertEquals(34, teacher.studentNames().size());

        teacher.menu(R.id.menu_blank_type_select);
        assertEquals("КН-21  |  Прог - Програмування", teacher.topic());
        assertTrue(teacher.count(CeilType.SUM_ENTRY) > 0);

        teacher.rotate();
        assertEquals("КН-21  |  Прог - Програмування", teacher.topic());
        assertEquals(34, teacher.studentNames().size());
    }

    @Test
    public void everyGroupsJournals_open() {
        String[] groups = {"КН-21", "КН-22", "ІПЗ-31", "ПМ-23"};
        onView(allOf(withId(R.id.stepButton), isDescendantOfA(withId(R.id.blankSetupGroup))))
                .perform(click());
        for (int i = 0; i < groups.length; i++) {
            if (i > 0) teacher.tap(R.id.btn_group_choice);
            teacher.tile(groups[i]);
            // The group's first subject, then its lectures
            teacher.tapFirstItemTile();
            teacher.tile("Лк");
            assertTrue(teacher.topic(), teacher.topic().startsWith(groups[i] + "  |  "));
            assertTrue(groups[i], teacher.studentNames().size() > 30);
            teacher.menu(R.id.menu_blank_type_select);
            assertTrue(groups[i], teacher.studentNames().size() > 30);
            teacher.menu(R.id.menu_blank_type_select);
        }
    }

    private void openProgLabs() {
        onView(withId(R.id.blankSetup)).check(matches(
                androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
        onView(allOf(withId(R.id.stepButton), isDescendantOfA(withId(R.id.blankSetupGroup))))
                .perform(click());
        teacher.tile("КН-21");
        teacher.tile("Прог");
        teacher.tile("Лб");
        onView(withId(R.id.btn_group_choice)).check(matches(withText("КН-21")));
    }
}
