package com.drprog.sjournal.usecase;

import android.app.DatePickerDialog;
import android.view.View;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.dialogs.AddClassWithAbsentDialog;
import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A teacher adds the classes of a journal, a plain one or one with a roll call, fixes a class's
 * date or name, and deletes a class held by mistake.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ClassesUseCaseTest {

    /** The class menu: add, update, delete. */
    private static final int UPDATE = 1;
    private static final int DELETE = 2;

    private JournalApp app;
    private JournalApp.Journal journal;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown", "Clark");
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void classOnAChosenDate_isAddedInTheGroupsSemester() {
        app.db().groups.update(journal.groupId, withSemester(3));
        app.launch();

        app.tap(app.cell(CeilType.ADD_COL_CEIL));
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        app.tap(form.view(R.id.layoutDate));
        DatePickerDialog picker = (DatePickerDialog) app.latestDialog();
        picker.updateDate(2026, 8, 15);
        picker.getButton(DatePickerDialog.BUTTON_POSITIVE).performClick();
        app.settle();
        assertEquals("15", form.text(R.id.textViewDay));
        form.type(R.id.editAbbr, "L1").type(R.id.editTheme, "Sets").type(R.id.editNote, "bring laptops")
                .ok();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        StudyClass added = onlyClass();
        assertEquals("2026-09-15", added.getDate());
        assertEquals(3, added.getSemester());
        assertEquals("L1", added.getAbbr());
        assertEquals("Sets", added.getTheme());
        assertEquals("bring laptops", added.getNote());
        assertEquals(journal.subjectId, (long) added.getSubjectId());
        assertEquals(journal.classTypeId, (long) added.getClassTypeId());
        String header = app.classCell(added.getId()).getText().toString();
        assertTrue(header, header.contains("L1"));
        for (long student : journal.students) {
            assertEquals(CeilType.NO_MARK, app.markType(student, added.getId()));
        }
    }

    @Test
    public void classesAreShownByDate() {
        long late = journal.addClass("L2", "2026-09-20");
        long early = journal.addClass("L1", "2026-09-01");
        app.launch();

        List<android.widget.TextView> headers = app.cells(CeilType.CLASS);
        assertEquals(2, headers.size());
        assertEquals(app.classCell(early), headers.get(0));
        assertEquals(app.classCell(late), headers.get(1));
    }

    @Test
    public void addingAClass_canBeCancelled() {
        app.launch();
        app.tap(app.cell(CeilType.ADD_COL_CEIL));
        app.form(BlankFragment.KEY_DIALOG_CLASS_AUD).type(R.id.editAbbr, "L1").cancel();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        assertTrue(app.db().classes.getAll(null).isEmpty());
    }

    @Test
    public void classRenamedAndMoved_fromItsHeader() {
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(journal.student(0), lab, 7);
        app.launch();

        app.tap(app.classCell(lab));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        assertEquals("L1", form.text(R.id.editAbbr));
        assertEquals("01", form.text(R.id.textViewDay));
        form.type(R.id.editAbbr, "Lab 1").type(R.id.editTheme, "Graphs").ok();

        StudyClass updated = app.db().classes.get(lab);
        assertEquals("Lab 1", updated.getAbbr());
        assertEquals("Graphs", updated.getTheme());
        assertEquals("2026-09-01", updated.getDate());
        assertTrue(app.classCell(lab).getText().toString().contains("Lab 1"));
        assertEquals("the marks stay", "7", app.mark(journal.student(0), lab));
    }

    @Test
    public void classWithoutName_takesItFromTheTheme() {
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();

        app.tap(app.classCell(lab));
        app.menuItem(UPDATE);
        app.form(BlankFragment.KEY_DIALOG_CLASS_AUD)
                .type(R.id.editAbbr, "")
                .type(R.id.editTheme, "Graphs and trees")
                .ok();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        assertEquals("Graphs and…", app.db().classes.get(lab).getAbbr());
        assertTrue(app.classCell(lab).getText().toString().contains("Graphs and…"));
    }

    @Test
    public void classOpensOnATap_ifSetInSettings() {
        long lab = journal.addClass("L1", "2026-09-01");
        app.givenPref(PrefsManager.PREFS_BLANK_EDIT_CLASS_ON_CLICK, true);
        app.launch();

        app.tap(app.classCell(lab));

        assertEquals("L1", app.form(BlankFragment.KEY_DIALOG_CLASS_AUD).text(R.id.editAbbr));
    }

    @Test
    public void classDeleted_withItsMarks_afterAsking() {
        long lab1 = journal.addClass("L1", "2026-09-01");
        long lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(journal.student(0), lab1, 7);
        journal.mark(journal.student(0), lab2, 9);
        app.launch();

        app.tap(app.classCell(lab1));
        app.menuItem(DELETE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        assertFalse("nothing to edit", form.view(R.id.editAbbr).isEnabled());
        form.ok();
        assertEquals(app.string(R.string.dialog_class_delete_are_you_sure), app.alertTitle());
        app.confirm();

        assertNull(app.db().classes.get(lab1));
        assertNull("its marks go with it", app.db().marks.get(journal.student(0), lab1));
        assertEquals(1, app.cells(CeilType.CLASS).size());
        assertEquals("9", app.mark(journal.student(0), lab2));
    }

    @Test
    public void classDeletion_canBeCancelled() {
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();

        app.tap(app.classCell(lab));
        app.menuItem(DELETE);
        app.form(BlankFragment.KEY_DIALOG_CLASS_AUD).ok();
        app.alert().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();

        assertNotNull(app.db().classes.get(lab));
    }

    @Test
    public void rollCall_addsTodaysClassWithTheAbsentees() {
        app.launch();
        // The card of a journal without classes offers it
        assertEquals(app.string(R.string.blank_no_classes_title),
                     app.text(R.id.blankPlaceholderTitle));
        app.tap(R.id.blankPlaceholderButton);

        JournalApp.Form form = app.form(AddClassWithAbsentDialog.TAG);
        assertEquals(app.string(R.string.roll_call_hint), form.text(R.id.roll_call_hint));
        form.type(R.id.edit, "L1").tapItem(R.id.list, 0).tapItem(R.id.list, 2);
        assertEquals(app.string(R.string.roll_call_absent_count, 2),
                     form.text(R.id.roll_call_absent_count));
        assertEquals(app.string(R.string.roll_call_present_count, 1),
                     form.text(R.id.roll_call_present_count));
        form.ok();

        StudyClass added = onlyClass();
        assertEquals("L1", added.getAbbr());
        assertEquals(com.drprog.sjournal.db.TableClasses.dateFormat.format(new java.util.Date()),
                     added.getDate());
        assertEquals(CeilType.ABSENT, app.markType(journal.student(0), added.getId()));
        assertEquals(CeilType.NO_MARK, app.markType(journal.student(1), added.getId()));
        assertEquals(CeilType.ABSENT, app.markType(journal.student(2), added.getId()));
        assertEquals("2", app.absentCount(added.getId()));
        assertEquals(View.GONE, app.view(R.id.blankPlaceholder).getVisibility());
    }

    @Test
    public void rollCall_aSecondTapPutsTheNextKindOfAbsence_aTapAfterTheLastNone() {
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н, нп");
        app.launch();
        app.tap(R.id.blankPlaceholderButton);

        JournalApp.Form form = app.form(AddClassWithAbsentDialog.TAG);
        assertEquals(app.string(R.string.roll_call_hint_kinds, "н → нп"),
                     form.text(R.id.roll_call_hint));
        form.tapItem(R.id.list, 0);
        form.tapItem(R.id.list, 1).tapItem(R.id.list, 1);
        form.tapItem(R.id.list, 2).tapItem(R.id.list, 2).tapItem(R.id.list, 2);
        assertEquals("н", rollCallMark(form, 0));
        assertEquals("нп", rollCallMark(form, 1));
        assertNull("present again", rollCallMark(form, 2));
        assertEquals(app.string(R.string.roll_call_absent_count, 2),
                     form.text(R.id.roll_call_absent_count));

        // What is marked survives a rotation
        app.rotate();
        form = app.form(AddClassWithAbsentDialog.TAG);
        assertEquals("н", rollCallMark(form, 0));
        assertEquals("нп", rollCallMark(form, 1));
        assertNull(rollCallMark(form, 2));
        form.ok();

        StudyClass added = onlyClass();
        assertEquals("н", app.mark(journal.student(0), added.getId()));
        assertNull("a plain absence has no symbol of its own",
                   app.db().marks.get(journal.student(0), added.getId()).getSymbol());
        assertEquals("нп", app.mark(journal.student(1), added.getId()));
        assertEquals("нп", app.db().marks.get(journal.student(1), added.getId()).getSymbol());
        assertEquals(CeilType.ABSENT, app.markType(journal.student(1), added.getId()));
        assertEquals(CeilType.NO_MARK, app.markType(journal.student(2), added.getId()));
        assertEquals("2", app.absentCount(added.getId()));
    }

    @Test
    public void rollCall_forAnotherDate() {
        app.launch();
        app.tap(R.id.blankPlaceholderButton);

        JournalApp.Form form = app.form(AddClassWithAbsentDialog.TAG);
        assertTrue(form.text(R.id.button_date),
                   form.text(R.id.button_date).startsWith(app.string(R.string.roll_call_today)));
        app.tap(form.view(R.id.button_date));
        DatePickerDialog picker = (DatePickerDialog) app.latestDialog();
        picker.updateDate(2026, 8, 15);
        picker.getButton(DatePickerDialog.BUTTON_POSITIVE).performClick();
        app.settle();
        assertFalse(form.text(R.id.button_date),
                    form.text(R.id.button_date).startsWith(app.string(R.string.roll_call_today)));
        form.tapItem(R.id.list, 1).ok();

        StudyClass added = onlyClass();
        assertEquals("2026-09-15", added.getDate());
        assertEquals(CeilType.ABSENT, app.markType(journal.student(1), added.getId()));
    }

    /** The absence symbol shown in a row of the roll call, or null for a student present. */
    private static String rollCallMark(JournalApp.Form form, int position) {
        android.widget.ListView list = (android.widget.ListView) form.view(R.id.list);
        View row = list.getAdapter().getView(position, null, list);
        android.widget.TextView mark = row.findViewById(R.id.roll_call_mark);
        return mark.getVisibility() == View.VISIBLE ? mark.getText().toString() : null;
    }

    @Test
    public void rollCall_fromTheMenu_withEveryoneHere() {
        journal.addClass("L1", "2026-09-01");
        app.launch();

        app.menu(R.id.menu_blank_add_class_absents_select);
        app.form(AddClassWithAbsentDialog.TAG).type(R.id.edit, "L2").ok();

        assertEquals(2, app.cells(CeilType.CLASS).size());
        assertTrue(app.cells(CeilType.ABSENT).isEmpty());
    }

    @Test
    public void classColoured_itsCellsShowIt() {
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();

        app.tap(app.classCell(lab));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        app.tap(form.view(R.id.button_color));
        assertEquals(app.string(R.string.dialog_color_choice), app.alertTitle());
        app.menuItem(3); // red
        int red = app.context.getResources().getIntArray(R.array.colors_value)[3];
        android.graphics.drawable.RippleDrawable swatch = (android.graphics.drawable.RippleDrawable)
                form.view(R.id.button_color).getBackground();
        assertEquals("the colour button shows it", red,
                     ((android.graphics.drawable.GradientDrawable) swatch.getDrawable(0))
                             .getColor().getDefaultColor());
        form.ok();

        assertEquals(Integer.valueOf(red), app.db().classes.get(lab).getRowColor());
        // A pressed / normal state list: the normal state is the class's colour
        assertEquals(red, ((android.graphics.drawable.GradientDrawable)
                app.markCell(journal.student(0), lab).getBackground().getCurrent()).getColor()
                .getDefaultColor());
    }

    @Test
    public void classBeingAdded_keepsItsDateAndColourOnRotation() {
        app.launch();
        app.tap(app.cell(CeilType.ADD_COL_CEIL));
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        app.tap(form.view(R.id.layoutDate));
        DatePickerDialog picker = (DatePickerDialog) app.latestDialog();
        picker.updateDate(2026, 8, 15);
        picker.getButton(DatePickerDialog.BUTTON_POSITIVE).performClick();
        app.settle();
        app.tap(form.view(R.id.button_color));
        app.menuItem(3);

        app.rotate();
        form = app.form(BlankFragment.KEY_DIALOG_CLASS_AUD);
        assertEquals("15", form.text(R.id.textViewDay));
        form.type(R.id.editAbbr, "L1").ok();

        StudyClass added = onlyClass();
        assertEquals("2026-09-15", added.getDate());
        assertEquals(Integer.valueOf(app.context.getResources()
                                             .getIntArray(R.array.colors_value)[3]),
                     added.getRowColor());
    }

    private StudyClass onlyClass() {
        List<StudyClass> classes = app.db().classes.getAll(null);
        assertEquals(1, classes.size());
        return classes.get(0);
    }

    private com.drprog.sjournal.db.entity.StudyGroup withSemester(int semester) {
        com.drprog.sjournal.db.entity.StudyGroup group = app.db().groups.get(journal.groupId);
        group.setSemester(semester);
        return group;
    }
}
