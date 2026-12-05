package com.drprog.sjournal.usecase;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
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

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * A teacher makes the journal easier to read: bigger names, wider columns, other colours. The
 * blank shows each change at once; it is kept by saving it as a style profile, and profiles can
 * be switched and deleted. The built-in Default profile can't be overwritten.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankStyleUseCaseTest {

    /** The text style spinner: normal, bold, italic, bold italic. */
    private static final int BOLD = 1;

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
        assertNull("no student menu", org.robolectric.shadows.ShadowAlertDialog
                .getLatestAlertDialog());
        assertEquals("the editor stays", true, app.isShown(BlankStyleFragment.TAG));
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
    public void styleNotSaved_isNotKept() {
        setNameStyle(20, 200, BOLD);
        app.tap(styleView(R.id.button_close));
        assertTrue("closing keeps the preview", !app.isShown(BlankStyleFragment.TAG));

        app.relaunch();

        assertEquals(defaultNameSize, nameCell().getTextSize(), 0.01);
        assertEquals(TableDimensions.STR_DEFAULT, DimensionsContainer.getCurrentProfile(app.context));
    }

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
    public void profileChanged_andSavedUnderItsName() {
        setNameStyle(20, 200, BOLD);
        saveProfile("Large");

        setNameStyle(24, 200, BOLD);
        saveProfile(null); // the name offered is the current profile's

        assertEquals(List.of(TableDimensions.STR_DEFAULT, "Large"),
                     DimensionsContainer.getProfileNames(app.context));
        app.relaunch();
        assertEquals(24f, nameCell().getTextSize(), 0.01);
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

    //============================= Helpers ========================================================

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
