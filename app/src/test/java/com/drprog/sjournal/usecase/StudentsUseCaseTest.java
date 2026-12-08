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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A teacher keeps the group's list of students: adds a student, fixes a name, adds a student to
 * a second group (a stream shared by groups), takes one out of a group, deletes one who left.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StudentsUseCaseTest {

    /** The student menu: add, update, delete from this group, delete. */
    private static final int ADD = 0;
    private static final int UPDATE = 1;
    private static final int LEADER = 2;
    private static final int DELETE_FROM_GROUP = 3;
    private static final int DELETE = 4;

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
    public void studentId_switchedOff_isTakenOff() {
        long brown = journal.student(0);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1024");
        app.db().students.update(brown, withId);
        app.launch();

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        android.widget.Switch idSwitch = (android.widget.Switch) form.view(R.id.switchId);
        idSwitch.setChecked(false);
        idSwitch.setChecked(true);
        assertEquals("switched off, the field was emptied", "", form.text(R.id.editId));
        idSwitch.setChecked(false);
        form.ok();
        assertNull(app.db().students.get(brown).getNumber());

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
    public void studentIdField_inTheEditDialog_shownIfTheStudentHasOne() {
        long brown = journal.student(0);
        long adams = journal.addStudent("Adams", journal.groupId);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1024");
        app.db().students.update(brown, withId);
        app.launch(); // "Enter Student ID manually" is off

        app.tap(app.studentCell(brown));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertTrue(((android.widget.Switch) form.view(R.id.switchId)).isChecked());
        assertEquals(android.view.View.VISIBLE, form.view(R.id.editId).getVisibility());
        assertEquals("A-1024", form.text(R.id.editId));
        form.view(R.id.button_cancel).performClick();

        // On, but Adams has none: hidden
        app.givenPref(PrefsManager.PREFS_MANUAL_STUDENT_ID, true);
        app.tap(app.studentCell(adams));
        app.menuItem(UPDATE);
        form = app.form(BlankFragment.KEY_DIALOG_AUD);
        assertFalse(((android.widget.Switch) form.view(R.id.switchId)).isChecked());
        assertEquals(android.view.View.GONE, form.view(R.id.editId).getVisibility());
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
    public void studentId_typedInIfSetInSettings_anyText_notUnique() {
        long brown = journal.student(0);
        Student withId = app.db().students.get(brown);
        withId.setNumber("A-1");
        app.db().students.update(brown, withId);
        app.givenPref(PrefsManager.PREFS_MANUAL_STUDENT_ID, true);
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
        app.givenPref(PrefsManager.PREFS_MANUAL_STUDENT_ID, true);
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
        app.givenPref(PrefsManager.PREFS_MANUAL_STUDENT_ID, true);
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
