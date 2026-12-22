package com.drprog.sjournal.usecase;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankStyleFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.prefs.DimensionsContainer;
import com.drprog.sjournal.db.prefs.TableDimensions;
import com.drprog.sjournal.dialogs.DimensionSetDialog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * A teacher makes the journal easier to read: bigger names, wider columns, other colours. The
 * blank shows each change at once; it is kept by saving it as a style profile, and profiles can
 * be switched and deleted. The built-in Default profile can't be overwritten. Leaving the editor
 * with changes not saved, in any way, asks whether to save them.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankStyleUseCaseTest {

    /** The text style spinner: normal, bold, italic, bold italic. */
    private static final int BOLD = 1;
    /** The buttons of "Save the style changes?". */
    private static final int SAVE = DialogInterface.BUTTON_POSITIVE;
    private static final int DISCARD = DialogInterface.BUTTON_NEGATIVE;
    private static final int CANCEL = DialogInterface.BUTTON_NEUTRAL;

    private JournalApp app;
    private JournalApp.Journal journal;
    private float defaultNameSize;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        journal.addClass("L1", "2026-09-01");
        app.launch();
        defaultNameSize = nameCell().getTextSize();
        app.menu(R.id.menu_blank_style);
        assertTrue(app.isShown(BlankStyleFragment.TAG));
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void cellTapped_whileEditing_opensItsStyle_notItsMenu() {
        app.tap(nameCell());

        assertTrue(app.fragment("dialog") instanceof DimensionSetDialog);
        assertNull("no student menu", ShadowAlertDialog.getLatestAlertDialog());
        assertEquals("the editor stays", true, app.isShown(BlankStyleFragment.TAG));
    }

    @Test
    public void editorClosedUnderTheSizeDialog_okDoesNotCrash_andChangesNothing() {
        app.tap(nameCell());
        JournalApp.Form sizeDialog = app.form("dialog").select(R.id.spinner4, 20);
        app.fm().popBackStackImmediate(); // the editor goes, the dialog stays (Play vitals crash)
        app.settle();
        assertFalse(app.isShown(BlankStyleFragment.TAG));

        sizeDialog.ok();

        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void namesMadeBiggerAndBold_shownAtOnce_withTheHeaderAsWide() {
        setNameStyle(20, 200, BOLD);

        assertEquals(20f, nameCell().getTextSize(), 0.01);
        assertEquals(200, nameCell().getMinWidth());
        assertEquals(Typeface.BOLD, nameCell().getTypeface().getStyle());
        assertEquals("the column header is as wide", 200, nameHeader().getMinWidth());
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void marksMadeBig_theNumbersStayWhole() { // text is only measured in native mode
        app.tap(styleView(R.id.blank_class_body));
        app.form("dialog").select(R.id.spinner4, 40).ok();

        TextView number = findByViewId(app.blankLayout(), R.id.blank_num_body);
        assertEquals("the marks' size goes to the numbers", 40f, number.getTextSize(), 0.01);
        float needed = number.getPaint().measureText("2") + number.getTotalPaddingLeft()
                + number.getTotalPaddingRight();
        assertTrue("wide enough not to be cut to \"…\"", number.getMinWidth() >= needed);
        assertEquals("the header is as wide", number.getMinWidth(),
                     findByViewId(app.blankLayout(), R.id.blank_num_top).getMinWidth());
    }

    //============================= Leaving with changes not saved ================================

    @Test
    public void closedWithoutChanges_noQuestion() {
        app.tap(styleView(R.id.blank_name_body));
        app.form("dialog").ok(); // nothing changed

        app.tap(styleView(R.id.button_close));

        assertNull(ShadowAlertDialog.getLatestAlertDialog());
        assertFalse(app.isShown(BlankStyleFragment.TAG));
    }

    @Test
    public void closedWithChanges_onDefault_savedAsANewProfile() {
        setNameStyle(20, 200, BOLD);

        app.tap(styleView(R.id.button_close));
        assertEquals(app.string(R.string.style_unsaved_title), app.alertTitle());
        assertEquals(app.string(R.string.style_unsaved_new_profile),
                     shadowOf(app.alert()).getMessage().toString());
        answer(SAVE);
        // Default stays as it is: a name for the new profile, one is offered
        assertEquals(app.string(R.string.dialog_save_dimensions_title), app.alertTitle());
        assertEquals("My style", findEdit(shadowOf(app.alert()).getView()).getText().toString());
        app.confirm();

        assertFalse(app.isShown(BlankStyleFragment.TAG));
        assertEquals("My style", DimensionsContainer.getCurrentProfile(app.context));
        app.relaunch();
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void closedWithChanges_onOwnProfile_savedToIt() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);

        app.tap(styleView(R.id.button_close));
        assertEquals(app.string(R.string.style_unsaved_to_profile, "Large"),
                     shadowOf(app.alert()).getMessage().toString());
        answer(SAVE);

        assertFalse("no name asked", app.isShown(BlankStyleFragment.TAG));
        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        app.relaunch();
        assertEquals(24f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void closedWithChanges_discarded_blankBackToTheSavedStyle() {
        setNameStyle(20, 200, BOLD);

        app.tap(styleView(R.id.button_close));
        answer(DISCARD);

        assertFalse(app.isShown(BlankStyleFragment.TAG));
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        app.relaunch();
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        assertEquals(TableDimensions.STR_DEFAULT, DimensionsContainer.getCurrentProfile(app.context));
    }

    @Test
    public void closingCancelled_keepsEditing() {
        setNameStyle(20, 200, BOLD);

        app.tap(styleView(R.id.button_close));
        answer(CANCEL);

        assertTrue(app.isShown(BlankStyleFragment.TAG));
        assertEquals("the changes stay", 20f, nameCell().getTextSize(), 0.01);
        app.tap(styleView(R.id.button_close));
        assertEquals("still not saved", app.string(R.string.style_unsaved_title), app.alertTitle());
    }

    @Test
    public void newProfileNotNamed_keepsEditing() {
        setNameStyle(20, 200, BOLD);

        app.tap(styleView(R.id.button_close));
        answer(SAVE);
        app.alert().getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        app.settle();

        assertTrue(app.isShown(BlankStyleFragment.TAG));
        assertEquals(List.of(TableDimensions.STR_DEFAULT),
                     DimensionsContainer.getProfileNames(app.context));
    }

    @Test
    public void backWithChanges_asksToo() {
        setNameStyle(20, 200, BOLD);

        app.activity.onBackPressed();
        app.settle();
        assertEquals(app.string(R.string.style_unsaved_title), app.alertTitle());
        answer(DISCARD);

        assertFalse(app.isShown(BlankStyleFragment.TAG));
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void menuItemWithChanges_asksFirst_thenDoesIt() {
        setNameStyle(20, 200, BOLD);

        app.menu(R.id.menu_blank_type_select);
        assertTrue("not yet", app.topic().endsWith("  |  Lab"));
        answer(DISCARD);

        assertFalse(app.isShown(BlankStyleFragment.TAG));
        assertEquals("the summary", "IT-11  |  Math - Math", app.topic());
    }

    @Test
    public void choicePanelWithChanges_cancelled_keepsEditing() {
        setNameStyle(20, 200, BOLD);

        app.tap(R.id.btn_group_choice);
        answer(CANCEL);

        assertTrue(app.isShown(BlankStyleFragment.TAG));
        assertFalse(app.isShown(com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CHOICE_GROUP));
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void otherProfileChosenWithChanges_asksFirst() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);

        selectProfile(TableDimensions.STR_DEFAULT);
        answer(CANCEL);
        assertEquals("stays on Large", "Large", profileSpinner().getSelectedItem());
        assertEquals(24f, nameCell().getTextSize(), 0.01);

        selectProfile(TableDimensions.STR_DEFAULT);
        answer(SAVE);
        assertEquals(TableDimensions.STR_DEFAULT,
                     DimensionsContainer.getCurrentProfile(app.context));
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        selectProfile("Large");
        assertEquals("saved before switching", 24f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void rotatedWhileEditing_changesStay() {
        setNameStyle(20, 200, BOLD);

        app.rotate();

        assertTrue(app.isShown(BlankStyleFragment.TAG));
        assertEquals(20f, nameCell().getTextSize(), 0.01);
        app.tap(styleView(R.id.button_close));
        assertEquals(app.string(R.string.style_unsaved_title), app.alertTitle());
    }

    @Test
    public void newProfileName_offeredIsFree() {
        setNameStyle(20, 200, BOLD);
        saveProfile(null); // "My style"
        selectProfile(TableDimensions.STR_DEFAULT);
        setNameStyle(24, 200, BOLD);

        app.tap(styleView(R.id.button_save));

        assertEquals("My style 2", findEdit(shadowOf(app.alert()).getView()).getText().toString());
    }

    //============================= Profiles =======================================================

    @Test
    public void styleSavedAsAProfile_isKeptAndUsed() {
        setNameStyle(20, 200, BOLD);

        saveProfile("Large");

        assertEquals(app.string(R.string.dialog_profile_save_success), app.toast());
        assertEquals("Large", DimensionsContainer.getCurrentProfile(app.context));
        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        assertEquals("Large", profileSpinner().getSelectedItem());

        app.relaunch();
        assertEquals(20f, nameCell().getTextSize(), 0.01);
        assertEquals(200, nameCell().getMinWidth());
    }

    @Test
    public void profileSaved_offTheMainThread() { // writing it on the main thread was an ANR
        setNameStyle(20, 200, BOLD);

        pressSaveOk("Large");
        assertFalse("not written by the click", DimensionsContainer.getProfileNames(app.context)
                .contains("Large"));
        app.settle(); // the background work runs

        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        assertEquals("Large", DimensionsContainer.getCurrentProfile(app.context));
        assertEquals(app.string(R.string.dialog_profile_save_success), app.toast());
    }

    @Test
    public void editorClosedWhileSaving_theProfileIsSavedAllTheSame() {
        setNameStyle(20, 200, BOLD);

        pressSaveOk("Large");
        app.fm().popBackStackImmediate(); // the editor goes before the save ends
        app.settle();

        assertFalse(app.isShown(BlankStyleFragment.TAG));
        assertEquals("Large", DimensionsContainer.getCurrentProfile(app.context));
        app.relaunch();
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void editorClosedUnderTheNameDialog_okStillSaves() { // Play vitals crash
        setNameStyle(20, 200, BOLD);
        app.tap(styleView(R.id.button_save));
        findEdit(shadowOf(app.alert()).getView()).setText("Large");
        closeEditorUnderTheDialog();

        app.confirm();

        assertEquals(app.string(R.string.dialog_profile_save_success), app.toast());
        assertEquals("Large", DimensionsContainer.getCurrentProfile(app.context));
        app.relaunch();
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void editorClosedUnderTheNameDialog_emptyName_isNotSaved() {
        setNameStyle(20, 200, BOLD);
        app.tap(styleView(R.id.button_save));
        findEdit(shadowOf(app.alert()).getView()).setText("");
        closeEditorUnderTheDialog();

        app.confirm();

        assertEquals(app.string(R.string.dialog_profile_not_saved), app.toast());
        assertEquals(List.of(TableDimensions.STR_DEFAULT),
                     DimensionsContainer.getProfileNames(app.context));
    }

    @Test
    public void editorClosedUnderTheUnsavedDialog_onDefault_saveStillAsksTheName() {
        setNameStyle(20, 200, BOLD);
        app.tap(styleView(R.id.button_close));
        closeEditorUnderTheDialog();

        answer(SAVE);
        assertEquals(app.string(R.string.dialog_save_dimensions_title), app.alertTitle());
        app.confirm();

        assertEquals("My style", DimensionsContainer.getCurrentProfile(app.context));
        app.relaunch();
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void editorClosedUnderTheUnsavedDialog_onOwnProfile_savedToIt() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);
        app.tap(styleView(R.id.button_close));
        closeEditorUnderTheDialog();

        answer(SAVE);

        assertEquals("Large", DimensionsContainer.getCurrentProfile(app.context));
        app.relaunch();
        assertEquals(24f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void editorClosedUnderTheUnsavedDialog_discarded_blankBackToTheSavedStyle() {
        setNameStyle(20, 200, BOLD);
        app.tap(styleView(R.id.button_close));
        closeEditorUnderTheDialog();

        answer(DISCARD);

        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        assertEquals(TableDimensions.STR_DEFAULT,
                     DimensionsContainer.getCurrentProfile(app.context));
    }

    @Test
    public void editorClosedUnderTheUnsavedDialog_switchDiscarded_doesNotCrash() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);
        selectProfile(TableDimensions.STR_DEFAULT);
        closeEditorUnderTheDialog();

        answer(DISCARD);

        assertEquals("not switched", "Large", DimensionsContainer.getCurrentProfile(app.context));
    }

    @Test
    public void editorClosedUnderTheDeleteDialog_deletesNothing() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        app.tap(styleView(R.id.button_delete));
        closeEditorUnderTheDialog();

        app.confirm();

        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
    }

    @Test
    public void styleChangedWhileSaving_theChangeStays_stillToBeSaved() { // it was dropped
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);
        int red = app.context.getResources().getIntArray(R.array.colors_value)[3];

        styleView(R.id.button_save).performClick(); // saved in the background, not yet
        shadowOf(Looper.getMainLooper()).idle();
        Spinner colours = (Spinner) styleView(R.id.spinner1);
        colours.setSelection(3);
        colours.getOnItemSelectedListener()
                .onItemSelected(colours, null, 3, colours.getItemIdAtPosition(3));
        app.settle();

        assertEquals(app.string(R.string.dialog_profile_save_success), app.toast());
        assertEquals("the colour chosen meanwhile is still shown", red,
                     ((ColorDrawable) app.blankLayout().getChildAt(0).getBackground())
                             .getColor());
        assertTrue("and still to be saved", isEditedPrompted());
        assertEquals(24f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void profileChanged_savedToIt_withoutAskingTheName() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");

        setNameStyle(24, 200, BOLD);
        ShadowAlertDialog.reset();
        app.tap(styleView(R.id.button_save));
        app.settle();

        assertNull("no name asked", ShadowAlertDialog.getLatestAlertDialog());
        assertEquals(app.string(R.string.dialog_profile_save_success), app.toast());
        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        assertFalse(isEditedPrompted());
        app.relaunch();
        assertEquals(24f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void savedAs_aNewProfile_theOldOneKept() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");
        setNameStyle(24, 200, BOLD);

        app.tap(styleView(R.id.button_save_as));
        assertEquals("My style", findEdit(shadowOf(app.alert()).getView()).getText().toString());
        findEdit(shadowOf(app.alert()).getView()).setText("Huge");
        app.confirm();

        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Huge", "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        assertEquals("Huge", DimensionsContainer.getCurrentProfile(app.context));
        assertEquals(24f, nameCell().getTextSize(), 0.01);
        selectProfile("Large");
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void profilesSwitched_fromTheEditor() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");

        selectProfile(TableDimensions.STR_DEFAULT);
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        assertEquals(TableDimensions.STR_DEFAULT,
                     DimensionsContainer.getCurrentProfile(app.context));

        selectProfile("Large");
        assertEquals(20f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void profileDeleted_backToDefault() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");

        app.tap(styleView(R.id.button_delete));
        assertEquals(app.string(R.string.dialog_delete_profile_title), app.alertTitle());
        app.confirm();

        assertEquals(app.string(R.string.dialog_profile_delete_success), app.toast());
        assertEquals(List.of(TableDimensions.STR_DEFAULT),
                     DimensionsContainer.getProfileNames(app.context));
        assertEquals(TableDimensions.STR_DEFAULT,
                     DimensionsContainer.getCurrentProfile(app.context));
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void defaultProfile_isNotDeleted() {
        app.tap(styleView(R.id.button_delete));
        app.confirm();

        assertEquals(List.of(TableDimensions.STR_DEFAULT),
                     DimensionsContainer.getProfileNames(app.context));
    }

    @Test
    public void defaultProfile_isNotOverwritten() {
        setNameStyle(20, 200, BOLD);

        saveProfile(TableDimensions.STR_DEFAULT);

        assertEquals(app.string(R.string.dialog_not_try_update_default_profile), app.toast());
        app.relaunch();
        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void profileWithoutAName_isNotSaved() {
        saveProfile("  ");
        assertEquals(app.string(R.string.dialog_profile_not_saved), app.toast());

        saveProfile("");
        assertEquals(app.string(R.string.dialog_profile_not_saved), app.toast());
        assertEquals(List.of(TableDimensions.STR_DEFAULT),
                     DimensionsContainer.getProfileNames(app.context));
    }

    @Test
    public void styleDialog_cancelled_changesNothing() {
        app.tap(styleView(R.id.blank_name_body));
        JournalApp.Form form = app.form("dialog");
        form.select(R.id.spinner4, 40).cancel();

        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void biggerMarks_makeNumbersAndNamesAtLeastAsBig() {
        app.tap(styleView(R.id.blank_class_body));
        app.form("dialog").select(R.id.spinner4, 40).ok();

        TextView mark = app.markCell(journal.student(0),
                                     app.db().classes.getAll(null).get(0).getId());
        assertEquals(40f, mark.getTextSize(), 0.01);
        assertEquals(40f, nameCell().getTextSize(), 0.01);
        assertNotEquals("the title keeps its size", 40f,
                        topicView().getTextSize(), 0.01);
    }

    @Test
    public void blankBackground_colourChosen() {
        int red = app.context.getResources().getIntArray(R.array.colors_value)[3];
        Spinner spinner = (Spinner) styleView(R.id.spinner1);
        app.new Form(styleRoot()).select(R.id.spinner1, spinner.getItemAtPosition(3));

        View blank = app.blankLayout().getChildAt(0);
        assertEquals(red, ((ColorDrawable) blank.getBackground()).getColor());
    }

    @Test
    public void elementColoursAndTextStyle_shownAtOnce_andOfferedAgain() {
        int[] colors = app.context.getResources().getIntArray(R.array.colors_value);
        String[] colorNames = app.context.getResources().getStringArray(R.array.colors_name);
        String italic = app.context.getResources().getStringArray(R.array.text_style)[2];

        app.tap(styleView(R.id.blank_name_body));
        app.form("dialog").select(R.id.spinner1, colorNames[3]).select(R.id.spinner2, colorNames[1])
                .select(R.id.spinner3, italic).ok();

        TextView name = nameCell();
        // A pressed / normal state list: the normal state is the colour
        assertEquals(colors[3], ((android.graphics.drawable.GradientDrawable)
                name.getBackground().getCurrent()).getColor().getDefaultColor());
        assertEquals(colors[1], name.getCurrentTextColor());
        assertEquals(android.graphics.Typeface.ITALIC, name.getTypeface().getStyle());

        // Opened again, the dialog shows them
        app.tap(styleView(R.id.blank_name_body));
        JournalApp.Form form = app.form("dialog");
        assertEquals(3, ((Spinner) form.view(R.id.spinner1)).getSelectedItemPosition());
        assertEquals(1, ((Spinner) form.view(R.id.spinner2)).getSelectedItemPosition());
        assertEquals(2, ((Spinner) form.view(R.id.spinner3)).getSelectedItemPosition());
        form.cancel();
    }

    //============================= What goes with what ===========================================

    @Test
    public void columnWidths_keepHeadersAndCellsInLine() {
        long lab = app.db().classes.getAll(null).get(0).getId();
        TextView mark = app.markCell(journal.student(0), lab);

        setStyleOf(R.id.blank_num_top, null, 60);
        assertEquals(60, findByViewId(app.blankLayout(), R.id.blank_num_body).getMinWidth());

        setStyleOf(R.id.blank_name_top, null, 250);
        assertEquals(250, nameCell().getMinWidth());

        setStyleOf(R.id.blank_class_top, null, 120);
        mark = app.markCell(journal.student(0), lab);
        assertEquals(120, mark.getMinWidth());
        assertEquals(120, app.cell(CeilType.ABSENT_ROW_CEIL).getMinWidth());

        setStyleOf(R.id.blank_absent_row, null, 130);
        assertEquals(130, app.classCell(lab).getMinWidth());
        assertEquals(130, app.markCell(journal.student(0), lab).getMinWidth());

        setStyleOf(R.id.blank_class_body, null, 140);
        assertEquals(140, app.classCell(lab).getMinWidth());
        assertEquals(140, app.cell(CeilType.ABSENT_ROW_CEIL).getMinWidth());

        setStyleOf(R.id.blank_num_body, null, 70);
        assertEquals(70, findByViewId(app.blankLayout(), R.id.blank_num_top).getMinWidth());
    }

    @Test
    public void textSizes_ofTheRowsGoTogether() {
        long lab = app.db().classes.getAll(null).get(0).getId();

        // Bigger marks: numbers and names grow to them
        setStyleOf(R.id.blank_class_body, 30, null);
        assertEquals(30f, numCell().getTextSize(), 0.01);
        assertEquals(30f, nameCell().getTextSize(), 0.01);

        // Smaller names: numbers and marks bigger than them shrink to them
        setStyleOf(R.id.blank_name_body, 10, null);
        assertEquals(10f, numCell().getTextSize(), 0.01);
        assertEquals(10f, app.markCell(journal.student(0), lab).getTextSize(), 0.01);

        // Bigger numbers: names and marks grow to them
        setStyleOf(R.id.blank_num_body, 16, null);
        assertEquals(16f, nameCell().getTextSize(), 0.01);
        assertEquals(16f, app.markCell(journal.student(0), lab).getTextSize(), 0.01);

        // The + column: every row cell takes its size
        setStyleOf(R.id.blank_add_column, 26, null);
        assertEquals(26f, numCell().getTextSize(), 0.01);
        assertEquals(26f, nameCell().getTextSize(), 0.01);
        assertEquals(26f, app.markCell(journal.student(0), lab).getTextSize(), 0.01);
        assertEquals(26f, app.cell(CeilType.ABSENT_ROW_CEIL).getTextSize(), 0.01);

        // The title and the headers go alone
        float headerSize = nameHeader().getTextSize();
        setStyleOf(R.id.blank_topic, 40, null);
        assertEquals(40f, topicView().getTextSize(), 0.01);
        assertEquals(headerSize, nameHeader().getTextSize(), 0.01);
        setStyleOf(R.id.blank_name_top, 34, null);
        assertEquals(34f, nameHeader().getTextSize(), 0.01);
        assertEquals(26f, nameCell().getTextSize(), 0.01);
    }

    @Test
    public void tableColour_andColourNames() {
        Spinner table = (Spinner) styleView(R.id.spinner2);
        View item = table.getAdapter().getDropDownView(3, null, table);
        String red = app.context.getResources().getStringArray(R.array.colors_name)[3];
        assertEquals(red, ((TextView) item.findViewById(android.R.id.text1)).getText().toString());

        app.new Form(styleRoot()).select(R.id.spinner2, table.getItemAtPosition(3));

        assertTrue("a change", isEditedPrompted());
    }

    //============================= Helpers ========================================================

    private void closeEditorUnderTheDialog() {
        app.fm().popBackStackImmediate();
        app.settle();
        assertFalse(app.isShown(BlankStyleFragment.TAG));
    }

    /** Answers "Save the style changes?". */
    private void answer(int button) {
        assertEquals(app.string(R.string.style_unsaved_title), app.alertTitle());
        AlertDialog dialog = app.alert();
        ShadowAlertDialog.reset();
        dialog.getButton(button).performClick();
        app.settle();
    }

    /** Sets the text size and / or width of an element from its editor button. */
    private void setStyleOf(int buttonId, Integer textSize, Integer width) {
        app.tap(styleView(buttonId));
        JournalApp.Form form = app.form("dialog");
        if (textSize != null) form.select(R.id.spinner4, textSize);
        if (width != null) form.select(R.id.spinner5, width);
        form.ok();
    }

    private TextView numCell() {
        return findByViewId(app.blankLayout(), R.id.blank_num_body);
    }

    /** Closing asks to save: there is a change. Answers Cancel. */
    private boolean isEditedPrompted() {
        app.tap(styleView(R.id.button_close));
        boolean asked = ShadowAlertDialog.getLatestAlertDialog() != null
                && app.string(R.string.style_unsaved_title).equals(app.alertTitle());
        if (asked) answer(CANCEL);
        return asked;
    }

    /** Styles the students' names from the editor's Name button. */
    private void setNameStyle(int textSize, int width, int textStyle) {
        app.tap(styleView(R.id.blank_name_body));
        app.form("dialog").select(R.id.spinner4, textSize).select(R.id.spinner5, width)
                .select(R.id.spinner3, app.context.getResources()
                        .getStringArray(R.array.text_style)[textStyle])
                .ok();
    }

    /** Saves the style under this name, or under the name offered if null. */
    private void saveProfile(String name) {
        app.tap(styleView(R.id.button_save));
        AlertDialog dialog = app.alert();
        assertEquals(app.string(R.string.dialog_save_dimensions_title), app.alertTitle());
        if (name != null) findEdit(shadowOf(dialog).getView()).setText(name);
        app.confirm();
    }

    /** Names the style in the Save dialog and presses OK, without running background work. */
    private void pressSaveOk(String name) {
        app.tap(styleView(R.id.button_save));
        AlertDialog dialog = app.alert();
        findEdit(shadowOf(dialog).getView()).setText(name);
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void selectProfile(String name) {
        app.new Form(styleRoot()).select(R.id.spinner3, name);
    }

    private Spinner profileSpinner() {
        return (Spinner) styleView(R.id.spinner3);
    }

    private View styleRoot() {
        return app.fragment(BlankStyleFragment.TAG).getView();
    }

    private View styleView(int id) {
        View view = styleRoot().findViewById(id);
        assertNotNull(view);
        return view;
    }

    private TextView nameCell() {
        return app.studentCell(journal.student(0));
    }

    private TextView nameHeader() {
        return findByViewId(app.blankLayout(), R.id.blank_name_top);
    }

    private TextView topicView() {
        return findByViewId(app.blankLayout(), R.id.blank_topic);
    }

    private static TextView findByViewId(View view, int viewId) {
        if (view instanceof TextView && view.getTag()
                instanceof com.drprog.sjournal.blank.BlankTagHandler
                && ((com.drprog.sjournal.blank.BlankTagHandler) view.getTag()).getViewId()
                == viewId
                && ((com.drprog.sjournal.blank.BlankTagHandler) view.getTag()).getCeilType()
                == CeilType.NONE) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                TextView found = findByViewId(((ViewGroup) view).getChildAt(i), viewId);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static EditText findEdit(View view) {
        if (view instanceof EditText) return (EditText) view;
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                EditText found = findEdit(((ViewGroup) view).getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
