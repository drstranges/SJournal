package com.drprog.sjournal.usecase;

import android.view.View;

import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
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

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A teacher with several journals moves between them: another class type of the same group and
 * subject, another group, the summary and back. The app opens where they left off.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class NavigationUseCaseTest {

    private JournalApp app;
    private JournalApp.Journal labs;
    private long lectureType;
    private long otherGroup;
    private long physics;

    @Before
    public void setUp() {
        app = new JournalApp();
        labs = app.givenJournal("Adams", "Brown");
        labs.addClass("L1", "2026-09-01");
        lectureType = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        labs.addClass("Lec1", "2026-09-02", lectureType);
        otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        physics = app.db().subjects.insert(new StudySubject(null, "Physics", "Phys", -1));
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void otherClassTypeOfTheJournal_fromTheChoiceBar() {
        app.launch();
        assertEquals("IT-11  |  Math - Math  |  Lab", app.topic());

        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, lectureType);

        assertEquals("IT-11  |  Math - Math  |  Lec", app.topic());
        assertEquals(1, app.cells(CeilType.CLASS).size());
        assertTrue(app.classCell(app.db().classes.getAll(null).get(1).getId()).getText()
                           .toString().contains("Lec1"));
    }

    @Test
    public void otherGroup_asksForItsSubjectAndType() {
        app.launch();

        app.tap(R.id.btn_group_choice);
        // Every group, from the choice bar
        List<Long> tiles = app.tiles(BlankFragment.KEY_DIALOG_CHOICE_GROUP);
        assertEquals(List.of(labs.groupId, otherGroup, (long) BaseChoiceAdapter.TYPE_ADD), tiles);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_GROUP, otherGroup);
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT));
        assertEquals("the journal shown stays until the choice is complete",
                     "IT-11  |  Math - Math  |  Lab", app.topic());

        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, physics);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, lectureType);

        assertEquals("IT-12  |  Phys - Physics  |  Lec", app.topic());
        assertEquals(app.string(R.string.blank_no_students_title, "IT-12"),
                     app.text(R.id.blankPlaceholderTitle));
    }

    @Test
    public void choicePanel_closedByItsButton_changesNothing() {
        app.launch();

        app.tap(R.id.btn_group_choice);
        app.tap(R.id.btn_group_choice);

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        assertEquals("IT-11  |  Math - Math  |  Lab", app.topic());
    }

    @Test
    public void summaryAndBack_keepsTheClassType() {
        app.launch();

        app.menu(R.id.menu_blank_type_select);
        assertEquals("IT-11  |  Math - Math", app.topic());
        assertTrue(app.cells(CeilType.CLASS).isEmpty());
        assertEquals("the rating is in the class type panel too", "Rating",
                     app.text(R.id.btn_class_type_choice));

        app.rotate();
        assertEquals("the summary survives rotation", "IT-11  |  Math - Math", app.topic());

        app.menu(R.id.menu_blank_type_select);
        assertEquals("IT-11  |  Math - Math  |  Lab", app.topic());
    }

    @Test
    public void ratingTile_opensTheRating_andAClassTypeTheMarks() {
        app.launch();
        app.tap(R.id.btn_class_type_choice);
        List<Long> tiles = app.tiles(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE);
        assertEquals("after the class types (Lab, Lec)",
                     List.of(labs.classTypeId, lectureType, ClassTypeChoiceFragment.TILE_RATING,
                             ClassTypeChoiceFragment.TILE_FINAL,
                             (long) BaseChoiceAdapter.TYPE_ADD), tiles);

        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE,
                       ClassTypeChoiceFragment.TILE_RATING);

        assertEquals("IT-11  |  Math - Math", app.topic());
        assertEquals("Rating", app.text(R.id.btn_class_type_choice));
        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));

        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, lectureType);

        assertEquals("IT-11  |  Math - Math  |  Lec", app.topic());
        assertEquals("Lec", app.text(R.id.btn_class_type_choice));
    }

    @Test
    public void ratingTile_keepsTheClassType_toGoBackToItsMarks() {
        app.launch();
        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE,
                       ClassTypeChoiceFragment.TILE_RATING);

        app.menu(R.id.menu_blank_type_select);

        assertEquals("IT-11  |  Math - Math  |  Lab", app.topic());
    }

    @Test
    public void ratingTile_ofAnotherGroup_opensItsRating() {
        app.launch();
        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, lectureType);
        app.tap(R.id.btn_group_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_GROUP, otherGroup);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, physics);

        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE,
                       ClassTypeChoiceFragment.TILE_RATING);

        assertEquals("IT-12  |  Phys - Physics", app.topic());
        assertEquals("Rating", app.text(R.id.btn_class_type_choice));

        app.menu(R.id.menu_blank_type_select);
        assertEquals("the first in its panel, not Lec of the journal left",
                     "IT-12  |  Phys - Physics  |  Lab", app.topic());
    }

    @Test
    public void appOpens_onTheLastJournal() {
        app.launch();
        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, lectureType);

        app.relaunch();

        assertEquals("IT-11  |  Math - Math  |  Lec", app.topic());
    }

    @Test
    public void choiceBar_hiddenForMoreRoom_staysHidden() {
        app.launch();

        app.menu(R.id.menu_blank_panel_show);
        assertEquals(View.GONE, app.view(R.id.topChoiceBar).getVisibility());

        app.relaunch();
        assertEquals(View.GONE, app.view(R.id.topChoiceBar).getVisibility());
        app.menu(R.id.menu_blank_group_select);
        assertTrue("the menu has the choices then",
                   app.isShown(BlankFragment.KEY_DIALOG_CHOICE_GROUP));

        app.menu(R.id.menu_blank_panel_show);
        assertEquals(View.VISIBLE, app.view(R.id.topChoiceBar).getVisibility());
    }
}
