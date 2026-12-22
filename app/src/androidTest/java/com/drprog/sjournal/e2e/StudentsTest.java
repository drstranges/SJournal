package com.drprog.sjournal.e2e;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.net.Uri;

import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** A teacher keeps the list of a group: adds, renames, imports and deletes students. */
@RunWith(AndroidJUnit4.class)
public class StudentsTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private Given.Journal journal;

    @Before
    public void setUp() {
        journal = Given.journal("Brown");
    }

    @Test
    public void studentAdded_fromTheOverflowMenu_inAlphabeticalOrder() {
        teacher.launch();

        teacher.menu(R.id.menu_student, R.id.menu_student_add);
        teacher.type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John")
                .type(R.id.editMiddleName, "Quincy").type(R.id.editEMail, "ja@example.com")
                .type(R.id.editPhoneMob, "+380501112233").ok();

        assertFalse(teacher.isShown(BlankFragment.KEY_DIALOG_AUD));
        List<String> names = teacher.studentNames();
        assertEquals(names.toString(), 2, names.size());
        assertTrue(names.toString(), names.get(0).startsWith("Adams"));
        assertTrue(names.toString(), names.get(1).startsWith("Brown"));
    }

    @Test
    public void studentWithoutAName_isNotAdded() {
        teacher.launch();
        teacher.menu(R.id.menu_student, R.id.menu_student_add);
        teacher.type(R.id.editFirstName, "John").ok();

        assertTrue("the form stays to be fixed", teacher.isShown(BlankFragment.KEY_DIALOG_AUD));
        teacher.cancel();
        assertEquals(1, teacher.studentNames().size());
    }

    @Test
    public void studentsName_fixedFromTheirRow() {
        teacher.launch();

        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_update));
        onView(withId(R.id.editLastName)).check(matches(withText("Brown")));
        teacher.type(R.id.editLastName, "Browne").ok();

        assertTrue(teacher.studentNames().get(0), teacher.studentNames().get(0)
                .startsWith("Browne"));
    }

    @Test
    public void groupLeader_isMarkedWithAStar() {
        teacher.launch();

        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_leader_on));

        assertTrue(teacher.studentNames().get(0), teacher.studentNames().get(0).contains("★"));
    }

    @Test
    public void studentWhoLeft_isHiddenFromTheNewSemester_staysInThePastOne_andIsReturned() {
        journal.addStudent("Adams");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-03-01"), 8);
        teacher.launch();
        teacher.chooseSemester(2);
        assertEquals(2, teacher.studentNames().size());

        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_hide_from_semester, 2));
        onView(withText(teacher.string(R.string.hide_student_message, "Brown Ann", "IT-11", 2)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();

        List<String> names = teacher.studentNames();
        assertEquals(names.toString(), 1, names.size());
        assertTrue(names.toString(), names.get(0).startsWith("Adams"));

        // The past semester: still listed, with the mark
        teacher.chooseSemester(1);
        assertEquals(2, teacher.studentNames().size());
        assertEquals("8", teacher.mark("Brown", "L1"));

        // Hidden after the app is opened again too
        teacher.chooseSemester(2);
        teacher.relaunch();
        assertEquals(1, teacher.studentNames().size());

        // Returned from the list of the hidden: asked first, Cancel goes back to the list
        teacher.menu(R.id.menu_student, R.id.menu_student_hidden);
        String item = teacher.string(R.string.hidden_student_item, "Brown Ann", 2);
        teacher.alertItem(item);
        onView(withText(teacher.string(R.string.return_student_message, "Brown Ann", "IT-11", 2)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertButton(android.R.id.button2);
        assertEquals(1, teacher.studentNames().size());
        teacher.alertItem(item);
        teacher.alertOk();

        names = teacher.studentNames();
        assertEquals(names.toString(), 2, names.size());
        assertTrue(names.toString(), names.get(1).startsWith("Brown"));
    }

    @Test
    public void studentWhoJoinedLate_isHiddenFromThePastSemester_andIsReturned() {
        journal.addStudent("Adams");
        teacher.launch();
        teacher.chooseSemester(2);

        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_hide_before_semester, 2));
        onView(withText(teacher.string(R.string.hide_before_message, "Brown Ann", "IT-11", 2)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();
        assertEquals("still in the semester they joined in", 2, teacher.studentNames().size());

        // The past semester: not listed, also after the app is opened again
        teacher.chooseSemester(1);
        List<String> names = teacher.studentNames();
        assertEquals(names.toString(), 1, names.size());
        assertTrue(names.toString(), names.get(0).startsWith("Adams"));
        teacher.relaunch();
        assertEquals(1, teacher.studentNames().size());

        teacher.menu(R.id.menu_student, R.id.menu_student_hidden);
        teacher.alertItem(teacher.string(R.string.hidden_before_item, "Brown Ann", 2));
        onView(withText(teacher.string(R.string.return_before_message, "Brown Ann", "IT-11", 2)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();

        assertEquals(2, teacher.studentNames().size());
    }

    @Test
    public void hiddenStudentsMenuItem_saysWhenNobodyIsHidden() {
        teacher.launch();

        teacher.menu(R.id.menu_student, R.id.menu_student_hidden);

        // No list is opened: the journal is still there to tap
        assertEquals(1, teacher.studentNames().size());
        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_update));
        assertTrue(teacher.isShown(BlankFragment.KEY_DIALOG_AUD));
    }

    @Test
    public void studentWhoLeft_isDeletedWithTheirMarks_afterAsking() {
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 8);
        teacher.launch();

        teacher.tapCell(teacher.studentCell("Brown"));
        teacher.alertItem(teacher.string(R.string.menu_delete_full));
        teacher.ok();
        onView(withText(teacher.string(R.string.dialog_student_delete_are_you_sure)))
                .inRoot(isDialog()).check(matches(isDisplayed()));
        teacher.alertOk();

        assertTrue(teacher.studentNames().isEmpty());
        // The journal is empty again: the card offers to add students
        onView(withId(R.id.blankPlaceholderTitle)).check(matches(withText(
                teacher.string(R.string.blank_no_students_title, "IT-11"))));
    }

    @Test
    public void listOfStudents_importedFromATextFile() throws IOException {
        File list = new File(teacher.context.getCacheDir(), "students.txt");
        try (FileOutputStream out = new FileOutputStream(list)) {
            out.write(("1. Shevchenko Taras Hryhorovych\n"
                    + "2. Ukrainka Lesia\n"
                    + "3. Franko Ivan Yakovych\n").getBytes(StandardCharsets.UTF_8));
        }
        teacher.launch();
        Intents.init();
        try {
            intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
                    new Instrumentation.ActivityResult(Activity.RESULT_OK,
                                                       new Intent().setData(Uri.fromFile(list))));

            teacher.menu(R.id.menu_student, R.id.menu_student_import);
            teacher.tap(R.id.openFileButton);
            teacher.ok();
        } finally {
            Intents.release();
        }

        List<String> names = teacher.studentNames();
        assertEquals(names.toString(), 4, names.size());
        assertTrue(names.toString(), names.get(1).startsWith("Franko"));
        assertTrue(names.toString(), names.get(2).startsWith("Shevchenko"));
        assertTrue(names.toString(), names.get(3).startsWith("Ukrainka"));
    }
}
