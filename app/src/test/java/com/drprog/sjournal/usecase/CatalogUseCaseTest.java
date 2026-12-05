package com.drprog.sjournal.usecase;

import android.view.View;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A teacher keeps the lists the journals are made of, from the menu: groups, subjects and class
 * types are added, renamed (names stay unique) and deleted with what they hold.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CatalogUseCaseTest {

    private JournalApp app;
    private JournalApp.Journal journal;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
    }

    @After
    public void tearDown() {
        app.close();
    }

    //============================= Groups =========================================================

    @Test
    public void groupAdded_fromTheMenu_namesUnique() {
        app.launch();

        app.menu(R.id.menu_group_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.type(R.id.edit, "IT-11").ok();
        assertEquals(app.string(R.string.error_entry_exists), form.error(R.id.edit).toString());
        form.type(R.id.edit, "IT-12").ok();

        assertEquals(2, app.db().groups.getAll(null).size());
        assertTrue("the journal shown stays", app.topic().startsWith("IT-11"));
    }

    @Test
    public void groupRenamed_inTheJournalAtOnce() {
        app.launch();

        app.menu(R.id.menu_group_update);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.edit, "IT-21").ok();

        assertEquals("IT-21", app.db().groups.get(journal.groupId).getCode());
        assertTrue(app.topic(), app.topic().startsWith("IT-21  |  "));
        assertEquals("IT-21", app.text(R.id.btn_group_choice));
    }

    @Test
    public void groupWithStudents_isDeletedOnlyWithThem() {
        long otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        // Brown studies in both groups
        app.db().students.insertStudentInGroup(journal.student(1), otherGroup);
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();

        app.menu(R.id.menu_group_delete);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.ok();
        assertEquals(app.string(R.string.error_group_contains_students), app.toast());
        assertNotNull(app.db().groups.get(journal.groupId));

        form.check(R.id.checkBox).ok();
        assertEquals(app.string(R.string.dialog_group_delete_alert_delete_students),
                     app.alertTitle());
        app.confirm();

        assertNull(app.db().groups.get(journal.groupId));
        assertNull("only in this group", app.db().students.get(journal.student(0)));
        assertNotNull("in another group too", app.db().students.get(journal.student(1)));
        assertNull("its classes go", app.db().classes.get(lab));
        // Its journal is gone: back to choosing one
        assertEquals(View.VISIBLE, app.view(R.id.blankSetup).getVisibility());
    }

    @Test
    public void emptyGroup_isDeletedAtOnce() {
        long otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        app.launch();

        app.menu(R.id.menu_group_delete);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.select(R.id.spinner, "IT-12").ok();

        assertNull(app.db().groups.get(otherGroup));
        assertNotNull(app.db().groups.get(journal.groupId));
    }

    @Test
    public void groupRenamed_notToTheCodeOfAnother() {
        long otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        app.launch();

        app.menu(R.id.menu_group_update);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals("the journal's group to start with", "IT-11", form.text(R.id.edit));
        form.type(R.id.edit, "IT-12").ok();
        assertEquals(app.string(R.string.error_entry_exists), form.error(R.id.edit).toString());
        assertEquals("IT-11", app.db().groups.get(journal.groupId).getCode());

        // Another group, picked in the list
        form.select(R.id.spinner, "IT-12");
        assertEquals("IT-12", form.text(R.id.edit));
        form.ok();
        assertFalse("its own code is fine", app.isShown(BlankFragment.KEY_DIALOG_AUD));

        app.menu(R.id.menu_group_update);
        app.form(BlankFragment.KEY_DIALOG_AUD).select(R.id.spinner, "IT-12")
                .type(R.id.edit, "IT-22").ok();
        assertEquals("IT-22", app.db().groups.get(otherGroup).getCode());
        assertEquals("IT-11", app.db().groups.get(journal.groupId).getCode());
    }

    @Test
    public void groupWithStudents_keptIfTheWarningIsCancelled() {
        app.launch();

        app.menu(R.id.menu_group_delete);
        app.form(BlankFragment.KEY_DIALOG_AUD).check(R.id.checkBox).ok();
        app.alert().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();

        assertNotNull(app.db().groups.get(journal.groupId));
        assertEquals(2, app.db().students.getStudentsByGroupId(journal.groupId).size());
    }

    //============================= Subjects =======================================================

    @Test
    public void subjectAdded_shortAndFullNamesUnique() {
        app.launch();

        app.menu(R.id.menu_subject_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.type(R.id.edit1, "Math").type(R.id.edit2, "Algebra").ok();
        assertEquals(app.string(R.string.error_entry_exists), form.error(R.id.edit1).toString());
        form.type(R.id.edit1, "Alg").ok();

        assertEquals(2, app.db().subjects.getAll(null).size());
    }

    @Test
    public void subjectRenamed_inTheJournalAtOnce() {
        app.launch();

        app.menu(R.id.menu_subject_update);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.edit1, "Alg").type(R.id.edit2, "Algebra")
                .ok();

        assertEquals("IT-11  |  Alg - Algebra  |  Lab", app.topic());
        assertEquals("Alg", app.text(R.id.btn_subject_choice));
    }

    @Test
    public void subjectWithClasses_isDeletedWithThem_afterAsking() {
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(journal.student(0), lab, 5);
        app.launch();

        app.menu(R.id.menu_subject_delete);
        app.form(BlankFragment.KEY_DIALOG_AUD).ok();
        assertEquals(app.string(R.string.dialog_subject_delete_are_you_sure), app.alertTitle());
        app.confirm();

        assertTrue(app.db().subjects.getAll(null).isEmpty());
        assertNull(app.db().classes.get(lab));
        assertNull(app.db().marks.get(journal.student(0), lab));
        assertNotNull("the students stay", app.db().students.get(journal.student(0)));
        assertEquals(View.VISIBLE, app.view(R.id.blankSetup).getVisibility());
    }

    @Test
    public void subjectWithoutClasses_isDeletedAtOnce() {
        long other = app.db().subjects.insert(new StudySubject(null, "Physics", "Phys", -1));
        app.launch();

        app.menu(R.id.menu_subject_delete);
        app.form(BlankFragment.KEY_DIALOG_AUD).select(R.id.spinner, app.db().subjects.get(other))
                .ok();

        assertNull(app.db().subjects.get(other));
        assertTrue(app.topic().contains("Math"));
    }

    //============================= Class types ====================================================

    @Test
    public void classTypeAdded_thenOfferedForTheJournal() {
        app.launch();

        app.menu(R.id.menu_class_type_add);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.edit1, "Sem").type(R.id.edit2, "Seminar")
                .ok();

        app.tap(R.id.btn_class_type_choice);
        long seminar = app.db().classTypes.getAll(null).get(1).getId();
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, seminar);
        assertEquals("IT-11  |  Math - Math  |  Sem", app.topic());
    }

    @Test
    public void classTypeRenamed_inTheJournalAtOnce() {
        app.launch();

        app.menu(R.id.menu_class_type_update);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.edit1, "Pr").type(R.id.edit2, "Practice")
                .ok();

        assertTrue(app.topic(), app.topic().endsWith("  |  Pr"));
        assertEquals("Pr", app.text(R.id.btn_class_type_choice));
    }

    @Test
    public void classTypeWithClasses_isDeletedWithThem_afterAsking() {
        long lectureType = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        long lab = journal.addClass("L1", "2026-09-01");
        long lecture = journal.addClass("Lec1", "2026-09-02", lectureType);
        app.launch();

        app.menu(R.id.menu_class_type_delete);
        app.form(BlankFragment.KEY_DIALOG_AUD).select(R.id.spinner, app.db().classTypes.get(
                journal.classTypeId)).ok();
        app.confirm();

        assertNull(app.db().classTypes.get(journal.classTypeId));
        assertNull(app.db().classes.get(lab));
        assertNotNull(app.db().classes.get(lecture));
        assertEquals(View.VISIBLE, app.view(R.id.blankSetup).getVisibility());
    }
}
