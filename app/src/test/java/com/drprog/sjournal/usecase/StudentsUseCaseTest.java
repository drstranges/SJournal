package com.drprog.sjournal.usecase;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * A teacher keeps the group's list of students: adds a student, fixes a name, adds a student to
 * a second group (a stream shared by groups), takes one out of a group, deletes one who left.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StudentsUseCaseTest {

    /** The student menu: add, update, leader, hide, delete from this group, delete. */
    private static final int ADD = 0;
    private static final int UPDATE = 1;
    private static final int LEADER = 2;
    private static final int HIDE = 3;
    /** After Hide, in a semester that has semesters before it. */
    private static final int HIDE_BEFORE = 4;
    private static final int DELETE_FROM_GROUP = 4;
    private static final int DELETE = 5;

    private JournalApp app;
    private JournalApp.Journal journal;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Brown");
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void studentAdded_fromTheMenu() {
        app.launch();

        app.menu(R.id.menu_student_add);
        app.form(BlankFragment.KEY_DIALOG_AUD)
                .type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John")
                .type(R.id.editMiddleName, "Quincy").type(R.id.editEMail, "ja@example.com")
                .type(R.id.editPhoneMob, "+380501112233").ok();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_AUD));
        Student added = student("Adams");
        assertEquals("John", added.getFirstName());
        assertEquals("Quincy", added.getMiddleName());
        assertEquals("ja@example.com", added.getEmail());
        assertEquals("+380501112233", added.getMobilePhone());
        assertEquals("in the journal's group", journal.groupId,
                     (long) app.db().groups.getGroupsByStudentId(added.getId()).get(0).getId());
        assertEquals(2, app.cells(CeilType.STUDENT).size());
        assertTrue(app.studentCell(added.getId()).getText().toString().startsWith("Adams"));
    }

    @Test
    public void studentId_notTyped_isNone() {
        app.launch();

        app.menu(R.id.menu_student_add);
        app.form(BlankFragment.KEY_DIALOG_AUD)
                .type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John").ok();
        assertNull("none typed", student("Adams").getNumber());
    }

    @Test
    public void studentIds_shownAfterTheNames_whenSetInSettings() {
        Student brown = app.db().students.get(journal.student(0));
        brown.setNumber("A-1024");
        app.db().students.update(brown.getId(), brown);
        app.launch();
        String name = app.studentCell(brown.getId()).getText().toString();
        assertFalse(name, name.contains("A-1024"));

        // Turned on in Settings: shown on coming back, without restarting the app
        app.menu(R.id.menu_settings);
        app.givenPref(PrefsManager.PREFS_BLANK_STUDENT_ID, true);
        app.backgroundAndBack();
        assertEquals(name + " · A-1024", app.studentCell(brown.getId()).getText().toString());
    }

    @Test
    public void studentIdField_isAlwaysShown() {
        long brown = journal.student(0);
        long adams = journal.addStudent("Adams", journal.groupId);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1024");
        app.db().students.update(brown, withId);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals(android.view.View.VISIBLE, form.view(R.id.editId).getVisibility());
        assertEquals("A-1024", form.text(R.id.editId));
        form.view(R.id.button_cancel).performClick();

        // Adams has none: shown, empty
        app.tap(app.studentCell(adams));
        app.menuItem(UPDATE);
        form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals(android.view.View.VISIBLE, form.view(R.id.editId).getVisibility());
        assertTrue(form.view(R.id.editId).isEnabled());
        assertEquals("", form.text(R.id.editId));
        form.view(R.id.button_cancel).performClick();

        // A new student
        app.menu(R.id.menu_student_add);
        form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals(android.view.View.VISIBLE, form.view(R.id.editId).getVisibility());
        assertTrue(form.view(R.id.editId).isEnabled());
    }

    @Test
    public void plusRowUnderTheStudents_addsOne_untilTheFirstClass() {
        app.launch();

        app.tap(app.cell(CeilType.ADD_ROW_CEIL));
        app.form(BlankFragment.KEY_DIALOG_AUD)
                .type(R.id.editLastName, "Adams").type(R.id.editFirstName, "Ann").ok();
        assertEquals(2, app.cells(CeilType.STUDENT).size());
        assertEquals("still offered under them", 1, app.cells(CeilType.ADD_ROW_CEIL).size());

        journal.addClass("L1", "2026-09-01");
        app.relaunch();
        assertTrue("the absences row takes its place",
                   app.cells(CeilType.ADD_ROW_CEIL).isEmpty());
        assertEquals("0", app.absentCount(app.db().classes.getAll(null).get(0).getId()));
    }

    @Test
    public void plusRow_isNotInTheSummary() {
        app.launch();
        app.menu(R.id.menu_blank_type_select);

        assertTrue(app.cells(CeilType.ADD_ROW_CEIL).isEmpty());
    }

    @Test
    public void studentFormButtons_workOnTheFirstTap() {
        app.launch();
        app.menu(R.id.menu_student_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);

        // A button that takes the focus in touch mode only takes it on the first tap
        for (int id : new int[]{R.id.button_ok, R.id.button_cancel, R.id.buttonGroupsChoice}) {
            assertFalse(form.view(id).isFocusableInTouchMode());
        }
    }

    @Test
    public void studentAdded_fromTheMenuOfAStudent() {
        app.launch();

        app.tap(app.studentCell(journal.student(0)));
        app.menuItem(ADD);
        app.form(BlankFragment.KEY_DIALOG_AUD)
                .type(R.id.editLastName, "Clark").type(R.id.editFirstName, "Eve").ok();

        assertEquals(2, app.cells(CeilType.STUDENT).size());
    }

    @Test
    public void studentWithoutAName_isNotAdded() {
        app.launch();
        app.menu(R.id.menu_student_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);

        form.type(R.id.editFirstName, "John").ok();
        assertNotNull(form.error(R.id.editLastName));

        form.type(R.id.editLastName, " Adams").ok();
        assertEquals(app.string(R.string.error_entry_start_with_space),
                     form.error(R.id.editLastName).toString());

        form.type(R.id.editLastName, "Adams").type(R.id.editFirstName, "").ok();
        assertNotNull(form.error(R.id.editFirstName));

        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_AUD));
        assertEquals(1, app.db().students.getAll(null).size());
    }

    @Test
    public void studentId_typedIn_anyText_notUnique() {
        long brown = journal.student(0);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1");
        app.db().students.update(brown, withId);
        app.launch();

        app.menu(R.id.menu_student_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.type(R.id.editId, " A-1 ")
                .type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John").ok();

        assertFalse("another student's Student ID is fine", app.isShown(BlankFragment.KEY_DIALOG_AUD));
        Student adams = student("Adams");
        assertEquals("A-1", adams.getNumber());
        assertNotEquals("the key is the app's own", brown, (long) adams.getId());
    }

    @Test
    public void studentsName_fixedFromTheirRow() {
        app.launch();

        app.tap(app.studentCell(journal.student(0)));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals("Brown", form.text(R.id.editLastName));
        form.type(R.id.editLastName, "Browne").ok();

        assertEquals("Browne", app.db().students.get(journal.student(0)).getLastName());
        assertTrue(app.studentNames().get(0), app.studentNames().get(0).startsWith("Browne"));
    }

    @Test
    public void studentChosenFromTheList_whenEditedFromTheMenu() {
        app.launch();

        app.menu(R.id.menu_student_update);
        app.form(BlankFragment.KEY_DIALOG_AUD).tapItem(R.id.list, 0);

        assertEquals("Brown", app.form("dialog").text(R.id.editLastName));
    }

    @Test
    public void studentAddedToASecondGroup_isInBothJournals_untilTakenOutOfOne() {
        long otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        long brown = journal.student(0);
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(brown, lab, 8);
        app.launch();

        // Groups are in alphabetical order: IT-11, IT-12
        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        app.tap(form.view(R.id.buttonGroupsChoice));
        app.checkItems(1);
        app.confirm();
        assertEquals("[IT-11, IT-12]", form.text(R.id.editGroups));
        form.ok();
        assertEquals(2, app.db().groups.getGroupsByStudentId(brown).size());

        // Out of this group: off this journal, still in the other group
        app.tap(app.studentCell(brown));
        app.menuItem(DELETE_FROM_GROUP);

        assertTrue(app.cells(CeilType.STUDENT).isEmpty());
        List<StudyGroup> groups = app.db().groups.getGroupsByStudentId(brown);
        assertEquals(1, groups.size());
        assertEquals(otherGroup, (long) groups.get(0).getId());
        assertNotNull(app.db().students.get(brown));
    }

    @Test
    public void groupLeader_isMarkedWithAStar_andReplacedByTheNextOne() {
        long brown = journal.student(0);
        long clark = journal.addStudent("Clark", journal.groupId);
        app.launch();

        app.tap(app.studentCell(brown));
        assertEquals(app.string(R.string.menu_leader_on), app.alert().getListView()
                .getAdapter().getItem(LEADER));
        app.menuItem(LEADER);
        assertEquals(app.string(R.string.leader_set, "Brown Ann"), app.toast());
        assertTrue(app.studentCell(brown).getText().toString().endsWith(" ★"));
        assertTrue("bold", isBold(app.studentCell(brown)));
        assertFalse(app.studentCell(clark).getText().toString().contains("★"));
        assertFalse(isBold(app.studentCell(clark)));
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            assertFalse("the ★ leaves the row as high as the others",
                        app.studentCell(brown).isFallbackLineSpacing());
        }
        android.text.Spanned name = (android.text.Spanned) app.studentCell(brown).getText();
        android.text.style.RelativeSizeSpan[] smaller = name.getSpans(
                name.length() - 1, name.length(), android.text.style.RelativeSizeSpan.class);
        assertEquals("the ★ drawn smaller", 1, smaller.length);

        app.tap(app.studentCell(clark));
        app.menuItem(LEADER);
        assertEquals(app.string(R.string.leader_replaced, "Clark Ann", "Brown Ann"), app.toast());
        assertFalse(app.studentCell(brown).getText().toString().contains("★"));
        assertTrue(app.studentCell(clark).getText().toString().endsWith(" ★"));

        app.tap(app.studentCell(clark));
        assertEquals(app.string(R.string.menu_leader_off), app.alert().getListView()
                .getAdapter().getItem(LEADER));
        app.menuItem(LEADER);
        assertFalse(app.studentCell(clark).getText().toString().contains("★"));
        assertFalse(isBold(app.studentCell(clark)));
        assertEquals(null, app.db().groups.get(journal.groupId).getLeaderId());
    }

    @Test
    public void studentWhoLeft_isHiddenFromThisSemester_keptInTheOneBefore_andReturned() {
        long brown = journal.student(0);
        long clark = journal.addStudent("Clark", journal.groupId);
        long first = journal.addClass("L1", "2026-03-01");
        journal.mark(brown, first, 5);
        StudyGroup group = app.db().groups.get(journal.groupId);
        group.setSemester(2);
        app.db().groups.update(journal.groupId, group);
        long second = journal.addClass("L2", "2026-10-01");
        journal.mark(brown, second, 4);
        app.db().groups.setLeader(journal.groupId, brown);
        app.launch();
        assertTrue(app.optionsMenu.findItem(R.id.menu_student_hidden).isEnabled());

        // Nobody is hidden yet: the menu item is there and says so
        app.menu(R.id.menu_student_hidden);
        assertEquals(app.string(R.string.hidden_students_none), app.toast());
        assertNull("no list", org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());

        app.tap(app.studentCell(brown));
        assertEquals(app.string(R.string.menu_hide_from_semester, 2), app.alert().getListView()
                .getAdapter().getItem(HIDE));
        app.menuItem(HIDE);
        String message = ((android.widget.TextView) app.alert()
                .findViewById(android.R.id.message)).getText().toString();
        assertTrue(message, message.contains(
                app.string(R.string.hide_student_message, "Brown Ann", "IT-11", 2)));
        assertTrue("says the marks of this semester go too", message.contains(
                app.string(R.string.hide_student_marks, 2)));
        app.confirm();

        assertEquals(app.string(R.string.hide_student_done, "Brown Ann"), app.toast());
        assertEquals("[Clark A.]", app.studentNames().toString());
        assertEquals("not the leader of a group they left", null,
                     app.db().groups.get(journal.groupId).getLeaderId());
        assertNotNull("the mark is kept", app.db().marks.get(brown, second));

        // The semester before: listed, with the mark
        group = app.db().groups.get(journal.groupId);
        group.setSemester(1);
        app.db().groups.update(journal.groupId, group);
        app.relaunch();
        assertEquals("[Brown A., Clark A.]", app.studentNames().toString());
        assertEquals("5", app.mark(brown, first));

        group.setSemester(2);
        app.db().groups.update(journal.groupId, group);
        app.relaunch();
        assertEquals("[Clark A.]", app.studentNames().toString());

        // Returned from the list of the hidden
        app.menu(R.id.menu_student_hidden);
        assertEquals(app.string(R.string.hidden_student_item, "Brown Ann", 2),
                     app.alert().getListView().getAdapter().getItem(0));
        app.menuItem(0);
        assertEquals(app.string(R.string.return_student_title), app.alertTitle());
        assertEquals(app.string(R.string.return_student_message, "Brown Ann", "IT-11", 2),
                     ((android.widget.TextView) app.alert().findViewById(android.R.id.message))
                             .getText().toString());

        // Not confirmed: still hidden, and the list of the hidden is shown again
        app.alert().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();
        assertEquals(app.string(R.string.hidden_students_title), app.alertTitle());
        assertEquals("[Clark A.]", app.studentNames().toString());
        assertEquals(1, app.db().students.getHiddenStudents(journal.groupId).size());

        app.menuItem(0);
        app.confirm();
        assertEquals(app.string(R.string.hidden_student_returned, "Brown Ann"), app.toast());
        assertEquals("[Brown A., Clark A.]", app.studentNames().toString());
        assertEquals("the mark is back", "4", app.mark(brown, second));
    }

    @Test
    public void studentWhoJoinedLate_isHiddenBeforeTheSemester_andReturnedFromTheList() {
        long brown = journal.student(0);
        long clark = journal.addStudent("Clark", journal.groupId);
        long first = journal.addClass("L1", "2026-03-01");
        journal.mark(brown, first, 5);
        app.launch();

        // Semester 1 has no semesters before it
        app.tap(app.studentCell(brown));
        assertEquals(6, app.alert().getListView().getAdapter().getCount());
        app.alert().dismiss();

        StudyGroup group = app.db().groups.get(journal.groupId);
        group.setSemester(2);
        app.db().groups.update(journal.groupId, group);
        long second = journal.addClass("L2", "2026-10-01");
        journal.mark(brown, second, 4);
        app.relaunch();

        app.tap(app.studentCell(brown));
        assertEquals(7, app.alert().getListView().getAdapter().getCount());
        assertEquals(app.string(R.string.menu_hide_before_semester, 2), app.alert().getListView()
                .getAdapter().getItem(HIDE_BEFORE));
        app.menuItem(HIDE_BEFORE);
        String message = ((android.widget.TextView) app.alert()
                .findViewById(android.R.id.message)).getText().toString();
        assertTrue(message, message.contains(
                app.string(R.string.hide_before_message, "Brown Ann", "IT-11", 2)));
        assertTrue("says the marks before go too", message.contains(
                app.string(R.string.hide_before_marks, 2)));
        app.confirm();

        assertEquals(app.string(R.string.hide_before_done, "Brown Ann", 2), app.toast());
        assertEquals("still listed in this semester", "[Brown A., Clark A.]",
                     app.studentNames().toString());
        assertEquals("4", app.mark(brown, second));
        assertNotNull("the mark is kept", app.db().marks.get(brown, first));

        // Joined in this semester already: nothing to offer
        app.tap(app.studentCell(brown));
        assertEquals(6, app.alert().getListView().getAdapter().getCount());
        app.alert().dismiss();

        // The semester before: not listed
        group = app.db().groups.get(journal.groupId);
        group.setSemester(1);
        app.db().groups.update(journal.groupId, group);
        app.relaunch();
        assertEquals("[Clark A.]", app.studentNames().toString());

        // Returned from the list of the hidden
        app.menu(R.id.menu_student_hidden);
        assertEquals(app.string(R.string.hidden_before_item, "Brown Ann", 2),
                     app.alert().getListView().getAdapter().getItem(0));
        app.menuItem(0);
        assertEquals(app.string(R.string.return_before_message, "Brown Ann", "IT-11", 2),
                     ((android.widget.TextView) app.alert().findViewById(android.R.id.message))
                             .getText().toString());
        app.confirm();
        assertEquals("[Brown A., Clark A.]", app.studentNames().toString());
        assertEquals("the mark is back", "5", app.mark(brown, first));
    }

    @Test
    public void studentWhoJoinedAndLeft_isListedWithBothSemesters_andReturnedToAll() {
        long brown = journal.student(0);
        app.db().students.setJoinedSemester(brown, journal.groupId, 2);
        app.db().students.hideStudentInGroup(brown, journal.groupId, 4);
        app.launch();
        assertEquals("[]", app.studentNames().toString());

        app.menu(R.id.menu_student_hidden);
        assertEquals(app.string(R.string.hidden_both_item, "Brown Ann", 2, 4),
                     app.alert().getListView().getAdapter().getItem(0));
        app.menuItem(0);
        assertEquals(app.string(R.string.return_both_message, "Brown Ann", "IT-11"),
                     ((android.widget.TextView) app.alert().findViewById(android.R.id.message))
                             .getText().toString());
        app.confirm();

        assertEquals("[Brown A.]", app.studentNames().toString());
        assertTrue(app.db().students.getHiddenStudents(journal.groupId).isEmpty());
    }

    @Test
    public void withNoJournalChosen_theHiddenStudentsMenuItemIsShownDisabled() {
        PrefsManager.getInstance(org.robolectric.RuntimeEnvironment.getApplication()).getPrefs()
                .edit()
                .remove(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID)
                .remove(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID)
                .remove(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID)
                .commit();
        app.launch();
        assertFalse(app.hasBlank());

        android.view.MenuItem hidden = app.optionsMenu.findItem(R.id.menu_student_hidden);
        assertTrue(hidden.isVisible());
        assertFalse(hidden.isEnabled());
    }

    @Test
    public void hidingAStudentWithoutMarksThisSemester_saysNothingAboutMarks_andCancelKeepsThem() {
        long brown = journal.student(0);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(HIDE);
        String message = ((android.widget.TextView) app.alert()
                .findViewById(android.R.id.message)).getText().toString();
        assertEquals(app.string(R.string.hide_student_message, "Brown Ann", "IT-11", 1), message);
        app.alert().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();

        assertEquals("[Brown A.]", app.studentNames().toString());
        assertTrue(app.db().students.getHiddenStudents(journal.groupId).isEmpty());
    }

    @Test
    public void editingAHiddenStudent_keepsThemHidden() {
        // In two groups, hidden in the other one
        long otherGroup = app.db().groups.insert(new StudyGroup(null, "IT-12"));
        long brown = journal.student(0);
        app.db().students.insertStudentInGroup(brown, otherGroup);
        app.db().students.hideStudentInGroup(brown, otherGroup, 3);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.editLastName, "Browne").ok();

        assertEquals("Browne", app.db().students.get(brown).getLastName());
        assertEquals("[Browne A.]", app.studentNames().toString());
        assertEquals(Integer.valueOf(3), app.db().students.getLeftSemester(brown, otherGroup));
    }

    private static boolean isBold(android.widget.TextView view) {
        android.graphics.Typeface typeface = view.getTypeface();
        // A font without a bold face is drawn bold by the paint
        return typeface != null && (typeface.getStyle() & android.graphics.Typeface.BOLD) != 0
                || view.getPaint().isFakeBoldText();
    }

    @Test
    public void studentOfOneGroupOnly_isNotTakenOutOfIt() {
        app.launch();

        app.tap(app.studentCell(journal.student(0)));
        app.menuItem(DELETE_FROM_GROUP);

        assertEquals(app.string(R.string.delete_student_only_one_group), app.toast());
        assertEquals(1, app.cells(CeilType.STUDENT).size());
    }

    @Test
    public void studentWhoLeft_isDeletedWithTheirMarks_afterAsking() {
        long brown = journal.student(0);
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(brown, lab, 8);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(DELETE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertFalse("nothing to edit", form.view(R.id.editLastName).isEnabled());
        form.ok();
        assertEquals(app.string(R.string.dialog_student_delete_are_you_sure), app.alertTitle());
        app.confirm();

        assertNull(app.db().students.get(brown));
        assertNull(app.db().marks.get(brown, lab));
        assertTrue(app.cells(CeilType.STUDENT).isEmpty());
        // The journal is empty again: the card offers to add students
        assertEquals(app.string(R.string.blank_no_students_title, "IT-11"),
                     app.text(R.id.blankPlaceholderTitle));
    }

    @Test
    public void doubleTapOnAStudentOrAClass_opensOneMenu() {
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();

        for (android.view.View cell : new android.view.View[]{
                app.studentCell(journal.student(0)), app.classCell(lab)}) {
            cell.performClick();
            android.app.AlertDialog menu = app.alert();
            cell.performClick();
            assertSame(menu, app.alert());
            menu.dismiss();
            app.settle();
            cell.performClick();
            assertNotSame("opens again once closed", menu, app.alert());
            app.alert().dismiss();
            app.settle();
        }
    }

    @Test
    public void studentOrClassGone_whileTheirMenuIsOpen_theDialogsDoNotOpen() {
        long brown = journal.student(0);
        long lab = journal.addClass("L1", "2026-09-01");
        app.launch();
        android.widget.TextView student = app.studentCell(brown);
        android.widget.TextView column = app.classCell(lab);
        app.db().students.delete(brown);
        app.db().classes.delete(lab);

        for (int item : new int[]{UPDATE, DELETE}) {
            app.tap(student);
            app.menuItem(item);
            assertFalse(app.isShown(BlankFragment.KEY_DIALOG_AUD));
        }
        for (int item : new int[]{1, 2}) { // update, delete
            app.tap(column);
            app.menuItem(item);
            assertFalse(app.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
        }
    }

    @Test
    public void studentsAreInAlphabeticalOrder() {
        journal.addStudent("Adams", journal.groupId);
        journal.addStudent("Clark", journal.groupId);
        app.launch();

        List<String> names = app.studentNames();
        assertEquals(3, names.size());
        assertTrue(names.toString(), names.get(0).startsWith("Adams"));
        assertTrue(names.toString(), names.get(1).startsWith("Brown"));
        assertTrue(names.toString(), names.get(2).startsWith("Clark"));
    }

    @Test
    public void contactDetails_copiedToTheClipboard() {
        long brown = journal.student(0);
        Student student = app.db().students.get(brown);
        student.setEmail("brown@example.com");
        student.setMobilePhone("+380501112233");
        student.setPhone("0441234567");
        app.db().students.update(brown, student);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                app.context.getSystemService(android.content.Context.CLIPBOARD_SERVICE);

        app.tap(form.view(R.id.button_email));
        assertEquals("brown@example.com", clip(clipboard));
        app.tap(form.view(R.id.button_phone1));
        assertEquals("+380501112233", clip(clipboard));
        app.tap(form.view(R.id.button_phone2));
        assertEquals("0441234567", clip(clipboard));
    }

    @Test
    public void importOfAList_startsWithPickingTheFile() {
        app.launch();
        app.menu(R.id.menu_student_import);

        app.tap(app.form(BlankFragment.KEY_DIALOG_IMPORT).view(R.id.openFileButton));

        android.content.Intent intent = app.startedActivity();
        assertEquals(android.content.Intent.ACTION_OPEN_DOCUMENT, intent.getAction());
        assertEquals("text/*", intent.getType());
    }

    @Test
    public void studentId_changed_orTakenOff_keepsTheirMarksAndGroup() {
        long brown = journal.student(0);
        long lab = journal.addClass("L1", "2026-09-01");
        journal.mark(brown, lab, 8);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1024");
        app.db().students.update(brown, withId);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertEquals("A-1024", form.text(R.id.editId));
        form.type(R.id.editId, "КН-7/24").ok();

        assertEquals("КН-7/24", app.db().students.get(brown).getNumber());
        assertEquals(1, app.db().groups.getGroupsByStudentId(brown).size());
        assertEquals("8", app.mark(brown, lab));

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.editId, "").ok();
        assertNull(app.db().students.get(brown).getNumber());
    }

    @Test
    public void studentIdNumber_keptAsItIs_isNotTaken() {
        long brown = journal.student(0);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        app.form(BlankFragment.KEY_DIALOG_AUD).type(R.id.editFirstName, "Bob").ok();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_AUD));
        assertEquals("Bob", app.db().students.get(brown).getFirstName());
    }

    @Test
    public void studentWithoutAGroup_isNotSaved() {
        long brown = journal.student(0);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        app.tap(form.view(R.id.buttonGroupsChoice));
        app.checkItems(0); // unchecks the only group
        app.confirm();
        form.type(R.id.editFirstName, "Bob").ok();

        assertEquals(app.string(R.string.dialog_student_add_group_not_selected), app.toast());
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_AUD));
        assertEquals("Ann", app.db().students.get(brown).getFirstName());
        assertEquals(1, app.db().groups.getGroupsByStudentId(brown).size());
    }

    /** By the alphabet "b-1" is before "C-1", by the characters' codes after it. */
    @Test
    public void groupTicked_isTheOneNamed_whateverTheCaseOfItsLetters() {
        long brown = journal.student(0);
        for (String code : new String[]{"b-1", "C-1", "A-1"}) {
            app.db().groups.insert(new StudyGroup(null, code));
        }
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        app.tap(form.view(R.id.buttonGroupsChoice));
        android.widget.ListView list = app.alert().getListView();
        List<String> shown = new java.util.ArrayList<String>();
        for (int i = 0; i < list.getCount(); i++) {
            shown.add(String.valueOf(list.getItemAtPosition(i)));
        }
        assertEquals(List.of("A-1", "b-1", "C-1", "IT-11"), shown);
        assertTrue("their group is ticked", list.isItemChecked(shown.indexOf("IT-11")));
        app.checkItems(shown.indexOf("C-1"), shown.indexOf("IT-11")); // into C-1, out of IT-11
        app.confirm();
        assertEquals("[C-1]", form.text(R.id.editGroups));
        form.ok();

        List<StudyGroup> groups = app.db().groups.getGroupsByStudentId(brown);
        assertEquals(1, groups.size());
        assertEquals("C-1", groups.get(0).getCode());
    }

    @Test
    public void newStudentWithoutAGroup_isNotAdded() {
        app.launch();
        app.menu(R.id.menu_student_add);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        app.tap(form.view(R.id.buttonGroupsChoice));
        app.checkItems(0);
        app.confirm();
        form.type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John").ok();

        assertEquals(app.string(R.string.dialog_student_add_group_not_selected), app.toast());
        assertEquals(1, app.db().students.getAll(null).size());
    }

    @Test
    public void middleName_mayBeLeftOut_butNotStartWithASpace() {
        long brown = journal.student(0);
        Student withMiddle = app.db().students.get(brown);
        withMiddle.setMiddleName("Maria");
        app.db().students.update(brown, withMiddle);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.type(R.id.editMiddleName, " Maria").ok();
        assertEquals(app.string(R.string.error_entry_start_with_space),
                     form.error(R.id.editMiddleName).toString());

        form.type(R.id.editMiddleName, "").ok();
        assertNull(app.db().students.get(brown).getMiddleName());

        app.menu(R.id.menu_student_add);
        form = app.form(BlankFragment.KEY_DIALOG_AUD);
        form.type(R.id.editLastName, "Adams").type(R.id.editFirstName, "John")
                .type(R.id.editMiddleName, " Q").ok();
        assertNotNull(form.error(R.id.editMiddleName));
        form.type(R.id.editMiddleName, "").ok();
        assertNull(student("Adams").getMiddleName());
    }

    private static String clip(android.content.ClipboardManager clipboard) {
        return clipboard.getPrimaryClip().getItemAt(0).getText().toString();
    }

    private Student student(String lastName) {
        for (Student student : app.db().students.getAll(null)) {
            if (lastName.equals(student.getLastName())) return student;
        }
        throw new AssertionError("no student " + lastName);
    }
}
