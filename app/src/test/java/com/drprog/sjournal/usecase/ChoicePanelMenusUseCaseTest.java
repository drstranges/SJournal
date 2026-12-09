package com.drprog.sjournal.usecase;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.dialogs.utils.BaseChoiceAdapter;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A long press on a tile of a choice panel offers to rename or delete that group, subject or
 * class type, right where it is chosen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ChoicePanelMenusUseCaseTest {

    /** The tile menu: edit, delete. */
    private static final int EDIT = 0;
    private static final int DELETE = 1;

    private JournalApp app;
    private JournalApp.Journal journal;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal();
        journal.addClass("L1", "2026-09-01");
        app.launch();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void groupRenamed_fromItsTile() {
        app.tap(R.id.btn_group_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_GROUP, journal.groupId, EDIT);

        assertFalse("the panel closes", app.isShown(BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        app.form("dialog").type(R.id.edit, "IT-21").ok();
        assertEquals("IT-21", app.db().groups.get(journal.groupId).getCode());
        assertTrue(app.topic(), app.topic().startsWith("IT-21  |  "));
    }

    @Test
    public void groupDeleted_fromItsTile() {
        app.tap(R.id.btn_group_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_GROUP, journal.groupId, DELETE);

        app.form("dialog").ok(); // no students: deleted at once

        assertNull(app.db().groups.get(journal.groupId));
        assertEquals(android.view.View.VISIBLE, app.view(R.id.blankSetup).getVisibility());
    }

    @Test
    public void subjectRenamed_fromItsTile() {
        app.tap(R.id.btn_subject_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, journal.subjectId, EDIT);

        app.form("dialog").type(R.id.edit1, "Alg").type(R.id.edit2, "Algebra").ok();
        assertEquals("IT-11  |  Alg - Algebra  |  Lab", app.topic());
    }

    @Test
    public void subjectDeleted_fromItsTile() {
        app.tap(R.id.btn_subject_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT, journal.subjectId, DELETE);

        app.form("dialog").ok();
        app.confirm(); // it has classes

        assertNull(app.db().subjects.get(journal.subjectId));
    }

    @Test
    public void classTypeRenamed_fromItsTile() {
        app.tap(R.id.btn_class_type_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, journal.classTypeId, EDIT);

        app.form("dialog").type(R.id.edit1, "Pr").type(R.id.edit2, "Practice").ok();
        assertTrue(app.topic(), app.topic().endsWith("  |  Pr"));
    }

    @Test
    public void classTypeAdded_fromTheBar_isShownOnThePanel_toBeChosen() {
        app.tap(R.id.btn_class_type_choice);
        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, BaseChoiceAdapter.TYPE_ADD);
        app.form("dialog").type(R.id.edit1, "Sem").type(R.id.edit2, "Seminar").ok();

        assertTrue("the panel stays", app.isShown(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));
        assertFalse("not started over at the group",
                    app.isShown(BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        long sem = app.db().classTypes.getAll(null).stream()
                .filter(type -> "Sem".equals(type.getAbbr())).findFirst().get().getId();
        assertTrue(app.tiles(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE).contains(sem));

        app.chooseTile(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, sem);
        assertEquals("IT-11  |  Math - Math  |  Sem", app.topic());
    }

    @Test
    public void classTypeDeleted_fromItsTile() {
        app.tap(R.id.btn_class_type_choice);
        app.tileMenuItem(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE, journal.classTypeId, DELETE);

        app.form("dialog").ok();
        app.confirm();

        assertNull(app.db().classTypes.get(journal.classTypeId));
    }
}
