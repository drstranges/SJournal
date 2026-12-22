package com.drprog.sjournal.usecase;

import android.view.View;

import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.utils.BaseChoiceAdapter;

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
import static org.junit.Assert.assertTrue;

/**
 * A teacher installs the app and, with nothing in it, gets to the first mark of a new journal
 * by following the setup checklist and the cards of the empty blank.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class FirstJournalUseCaseTest {

    private JournalApp app;

    @Before
    public void setUp() {
        app = new JournalApp();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void fromNothingToTheFirstMark() {
        app.launch();
        assertEquals(View.VISIBLE, app.view(R.id.blankSetup).getVisibility());
        assertEquals(app.string(R.string.blank_setup_progress, 0),
                     app.text(R.id.blankSetupProgressText));

        // 1. A group: the only tile is Add
        app.tap(app.view(R.id.blankSetupGroup).findViewById(R.id.stepButton));
        assertEquals(List.of(BaseChoiceAdapter.TYPE_ADD + 0L),
                     app.tiles(BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_GROUP, BaseChoiceAdapter.TYPE_ADD);
        app.form("dialog").type(R.id.edit, "IT-11").ok();

        // It is on the panel, to be chosen
        assertEquals(app.string(R.string.blank_setup_progress, 0),
                     app.text(R.id.blankSetupProgressText));
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_GROUP,
                       onlyItem(BlankFragment.KEY_DIALOG_CHOICE_GROUP));

        // It is chosen, and the subject panel is next
        assertEquals(app.string(R.string.blank_setup_progress, 1),
                     app.text(R.id.blankSetupProgressText));
        assertEquals("IT-11", app.text(R.id.btn_group_choice));
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT));

        // 2. A subject: short and full name
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, BaseChoiceAdapter.TYPE_ADD);
        app.form("dialog").type(R.id.edit1, "Math").type(R.id.edit2, "Mathematics").ok();
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT,
                       onlyItem(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT));
        assertEquals(app.string(R.string.blank_setup_progress, 2),
                     app.text(R.id.blankSetupProgressText));
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));

        // 3. A class type: the journal is made. No Rating until there is a class type
        assertEquals(List.of((long) BaseChoiceAdapter.TYPE_ADD),
                     app.tiles(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, BaseChoiceAdapter.TYPE_ADD);
        app.form("dialog").type(R.id.edit1, "Lab").type(R.id.edit2, "Laboratory").ok();
        List<Long> tiles = app.tiles(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE);
        assertEquals("Rating and Final grades after the class type, before Add",
                     List.of(ClassTypeChoiceFragment.TILE_RATING,
                             ClassTypeChoiceFragment.TILE_FINAL),
                     tiles.subList(tiles.size() - 3, tiles.size() - 1));
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE,
                       onlyItem(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));

        assertEquals(View.GONE, app.view(R.id.blankSetup).getVisibility());
        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));
        assertTrue(app.topic(), app.topic().startsWith("IT-11  |  "));
        assertTrue(app.topic(), app.topic().endsWith("  |  Lab"));

        // No students yet: the card offers to add them
        assertEquals(View.VISIBLE, app.view(R.id.blankPlaceholder).getVisibility());
        assertEquals(app.string(R.string.blank_no_students_title, "IT-11"),
                     app.text(R.id.blankPlaceholderTitle));
        app.tap(R.id.blankPlaceholderSecondButton);
        app.form(BlankFragment.KEY_DIALOG_AUD)
                .type(R.id.editLastName, "Shevchenko").type(R.id.editFirstName, "Taras").ok();

        Student student = app.db().students.getAll(null).get(0);
        assertEquals(1, app.cells(CeilType.STUDENT).size());
        assertTrue(app.studentNames().get(0), app.studentNames().get(0).contains("Shevchenko"));

        // No classes yet: the card says so, the + column adds one
        assertEquals(app.string(R.string.blank_no_classes_title),
                     app.text(R.id.blankPlaceholderTitle));
        app.tap(app.cell(CeilType.ADD_COL_CEIL));
        app.form(BlankFragment.KEY_DIALOG_CLASS_AUD)
                .type(R.id.editAbbr, "L1").type(R.id.editTheme, "Sets").ok();

        assertEquals(View.GONE, app.view(R.id.blankPlaceholder).getVisibility());
        StudyClass studyClass = app.db().classes.getAll(null).get(0);
        assertEquals("L1", studyClass.getAbbr());
        assertEquals("Sets", studyClass.getTheme());
        assertEquals(CeilType.NO_MARK, app.markType(student.getId(), studyClass.getId()));

        // The first mark: tap the cell, tap 5
        app.tap(app.markCell(student.getId(), studyClass.getId()));
        app.form(BlankFragment.KEY_DIALOG_MARK_AUD).tapItem(R.id.gridViewMarks, 4);

        assertEquals("5", app.mark(student.getId(), studyClass.getId()));
        assertEquals(CeilType.MARK, app.markType(student.getId(), studyClass.getId()));
        assertEquals(Integer.valueOf(5),
                     app.db().marks.get(student.getId(), studyClass.getId()).getMark());

        // It is all there the next day
        app.relaunch();
        assertTrue(app.topic(), app.topic().startsWith("IT-11  |  "));
        assertEquals("5", app.mark(student.getId(), studyClass.getId()));
    }

    @Test
    public void journalOfExistingGroupSubjectAndType_isChosenFromThePanels() {
        StudyGroup group = new StudyGroup(null, "IT-11");
        long groupId = app.db().groups.insert(group);
        long subjectId = app.db().subjects.insert(new StudySubject(null, "Mathematics", "Math", -1));
        long typeId = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        app.launch();

        app.tap(R.id.btn_group_choice);
        assertEquals("all groups, no More: no classes yet",
                     List.of(groupId, BaseChoiceAdapter.TYPE_ADD + 0L),
                     app.tiles(BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_GROUP, groupId);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, subjectId);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, typeId);

        assertEquals("IT-11  |  Math - Mathematics  |  Lec", app.topic());
        assertEquals("Math", app.text(R.id.btn_subject_choice));
        assertEquals("Lec", app.text(R.id.btn_class_type_choice));
    }

    /** The one item of a panel, besides Add and More. */
    private long onlyItem(String panelTag) {
        List<Long> items = new ArrayList<Long>();
        for (long id : app.tiles(panelTag)) {
            if (id >= 0) items.add(id);
        }
        assertEquals(items.toString(), 1, items.size());
        return items.get(0);
    }
}
