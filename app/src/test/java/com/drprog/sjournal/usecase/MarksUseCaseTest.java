package com.drprog.sjournal.usecase;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.StudyMark;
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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A teacher marks the students in a class: a mark from the scale or any other number, an
 * absence, a note symbol; changes it; takes it back. The absences under the class add up.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MarksUseCaseTest {

    /** Positions in the mark grid: the scale 1..12, then the absence, then "other". */
    private static final int MARK_5 = 4;
    private static final int ABSENT = 12;
    private static final int OTHER_MARK = 13;
    /** Positions in the symbol grid: + - * ? ! % # @, then "other". */
    private static final int PLUS = 0;
    private static final int OTHER_SYMBOL = 8;

    private JournalApp app;
    private JournalApp.Journal journal;
    private long ann;
    private long bob;
    private long lab1;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        ann = journal.student(0);
        bob = journal.student(1);
        lab1 = journal.addClass("L1", "2026-09-01");
        app.launch();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void markThenAbsenceThenNote_eachReplacesTheLast() {
        assertEquals("0", app.absentCount(lab1));

        tapCell(ann).tapItem(R.id.gridViewMarks, MARK_5);
        assertEquals("5", app.mark(ann, lab1));
        assertStored(StudyMark.TYPE_MARK, 5, null);

        tapCell(ann).tapItem(R.id.gridViewMarks, ABSENT);
        assertEquals(app.string(R.string.symbol_absent), app.mark(ann, lab1));
        assertEquals(CeilType.ABSENT, app.markType(ann, lab1));
        assertEquals("1", app.absentCount(lab1));
        assertStored(StudyMark.TYPE_ABSENT, null, null);

        tapCell(ann).tapItem(R.id.gridViewSymbols, PLUS);
        assertEquals("+", app.mark(ann, lab1));
        assertEquals("0", app.absentCount(lab1));
        assertStored(StudyMark.TYPE_SYMBOL, null, "+");

        assertEquals("one mark per student and class", 1,
                     app.db().marks.getMarks(journal.groupId, lab1).size());
        assertEquals("the other student is untouched", "", app.mark(bob, lab1));
    }

    @Test
    public void markOffTheScale_isTypedIn() {
        tapCell(ann).tapItem(R.id.gridViewMarks, OTHER_MARK);
        app.enterAndConfirm("100");

        assertEquals("100", app.mark(ann, lab1));
        assertStored(StudyMark.TYPE_MARK, 100, null);
        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void noteSymbolOfItsOwn_isTypedIn() {
        tapCell(ann).tapItem(R.id.gridViewSymbols, OTHER_SYMBOL);
        app.enterAndConfirm("ok");

        assertEquals("ok", app.mark(ann, lab1));
        assertStored(StudyMark.TYPE_SYMBOL, null, "ok");
    }

    @Test
    public void markTakenBack_leavesTheCellEmpty() {
        journal.absent(ann, lab1);
        app.relaunch();
        assertEquals("1", app.absentCount(lab1));

        tapCell(ann);
        app.tap(app.form(BlankFragment.KEY_DIALOG_MARK_AUD).view(R.id.button_delete));

        assertEquals("", app.mark(ann, lab1));
        assertEquals(CeilType.NO_MARK, app.markType(ann, lab1));
        assertEquals("0", app.absentCount(lab1));
        assertNull(app.db().marks.get(ann, lab1));
    }

    @Test
    public void newMark_hasNothingToTakeBack() {
        tapCell(ann);
        assertEquals(android.view.View.GONE,
                     app.form(BlankFragment.KEY_DIALOG_MARK_AUD).view(R.id.button_delete)
                             .getVisibility());
    }

    @Test
    public void markDialogOpenWhileRotating_stillSavesTheMark() {
        tapCell(ann);
        app.rotate();

        app.form(BlankFragment.KEY_DIALOG_MARK_AUD).tapItem(R.id.gridViewMarks, MARK_5);

        assertEquals("5", app.mark(ann, lab1));
        assertStored(StudyMark.TYPE_MARK, 5, null);
    }

    @Test
    public void classGoneWhileTheMarkDialogIsOpen_theDialogCloses() { // was a crash (Play vitals)
        tapCell(ann);
        app.db().classes.delete(lab1);

        app.rotate(); // the dialog is made again, as when the app comes back from the background

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
        assertNull(app.db().marks.get(ann, lab1));
    }

    @Test
    public void studentGoneWhileTheMarkDialogIsOpen_theDialogCloses() {
        tapCell(ann);
        app.db().students.delete(ann);

        app.rotate();

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void kindsOfAbsence_fromSettings_chosenInASecondList() {
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н, нп ,");
        app.relaunch();

        // The absence tile says there is more to choose
        tapCell(ann).tapItem(R.id.gridViewMarks, ABSENT);
        assertEquals(app.string(R.string.dialog_absence_kind_title), app.alertTitle());
        assertEquals(2, app.alert().getListView().getAdapter().getCount());
        app.checkItems(1);
        app.settle();
        assertEquals("нп", app.mark(ann, lab1));
        assertEquals(CeilType.ABSENT, app.markType(ann, lab1));
        assertEquals("an excused absence is an absence too", "1", app.absentCount(lab1));
        assertStored(StudyMark.TYPE_ABSENT, null, "нп");
        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));

        // A plain absence is stored without a symbol: it follows the setting
        tapCell(ann).tapItem(R.id.gridViewMarks, ABSENT);
        assertEquals("its kind is checked", 1,
                     app.alert().getListView().getCheckedItemPosition());
        app.checkItems(0);
        app.settle();
        assertEquals("н", app.mark(ann, lab1));
        assertStored(StudyMark.TYPE_ABSENT, null, null);

        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "Н");
        app.relaunch();
        assertEquals("Н", app.mark(ann, lab1));
    }

    @Test
    public void kindOfAbsence_takenOffTheSettings_isKeptInTheJournal() {
        app.db().marks.insert(new StudyMark(null, ann, lab1, StudyMark.TYPE_ABSENT, null, "нп",
                                            null));
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н");
        app.relaunch();

        assertEquals("нп", app.mark(ann, lab1));
        tapCell(ann).tapItem(R.id.gridViewMarks, ABSENT); // one kind: no second list
        assertEquals("н", app.mark(ann, lab1));
    }

    @Test
    public void kindOfAbsence_isNotOfferedAsANoteToTypeIn() { // OK made the absence a note
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н, нп");
        app.db().marks.insert(new StudyMark(null, ann, lab1, StudyMark.TYPE_ABSENT, null, "нп",
                                            null));
        app.relaunch();

        tapCell(ann).tapItem(R.id.gridViewSymbols, OTHER_SYMBOL);

        assertEquals("", typedIn());
        app.enterAndConfirm("");
        assertStored(StudyMark.TYPE_ABSENT, null, "нп");
    }

    @Test
    public void ownScaleAndAbsenceSymbol_fromSettings() {
        app.givenPref(PrefsManager.PREFS_MARK_SCALE_USER_SET, "A,B,C");
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "n/a");
        app.relaunch();

        // A letter is not a mark the summary can count: it is not saved
        tapCell(ann).tapItem(R.id.gridViewMarks, 0);
        assertNull(app.db().marks.get(ann, lab1));

        // The absence is the tile after the scale, shown with its symbol
        app.form(BlankFragment.KEY_DIALOG_MARK_AUD).tapItem(R.id.gridViewMarks, 3);
        assertEquals("n/a", app.mark(ann, lab1));
        assertEquals("1", app.absentCount(lab1));
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void longNote_fittedIntoTheCell_ifSetInSettings() {
        journal.symbol(ann, lab1, "excellent work");
        app.relaunch();
        android.widget.TextView cut = app.markCell(ann, lab1);
        float normalSize = cut.getTextSize();
        assertEquals("cut at the end", android.text.TextUtils.TruncateAt.END, cut.getEllipsize());

        app.givenPref(PrefsManager.PREFS_BLANK_SYMBOL_FORMAT, "1");
        app.relaunch();

        android.widget.TextView fitted = app.markCell(ann, lab1);
        assertEquals("excellent work", fitted.getText().toString());
        assertTrue("smaller to fit", fitted.getTextSize() < normalSize);
    }

    //============================= Opening a cell again ===========================================

    @Test
    public void savedMark_isPickedWhenOpenedAgain() {
        journal.mark(ann, lab1, 5);
        app.relaunch();

        JournalApp.Form form = tapCell(ann);

        assertEquals("TAB_TAG_MARK", tab(form));
        assertEquals(List.of(MARK_5), picked(form, R.id.gridViewMarks));
        assertEquals("it can be taken back", android.view.View.VISIBLE,
                     form.view(R.id.button_delete).getVisibility());
    }

    @Test
    public void savedMarkOffTheScale_isShownOnTheOtherTile() {
        journal.mark(ann, lab1, 100);
        app.relaunch();

        JournalApp.Form form = tapCell(ann);

        assertEquals(List.of(OTHER_MARK), picked(form, R.id.gridViewMarks));
        assertEquals("100", tileText(form, R.id.gridViewMarks, OTHER_MARK));
        form.tapItem(R.id.gridViewMarks, OTHER_MARK);
        assertEquals("typed in before", "100", typedIn());
    }

    @Test
    public void savedAbsence_isPickedWhenOpenedAgain() {
        journal.absent(ann, lab1);
        app.relaunch();

        JournalApp.Form form = tapCell(ann);

        assertEquals("TAB_TAG_MARK", tab(form));
        assertEquals(List.of(ABSENT), picked(form, R.id.gridViewMarks));
    }

    @Test
    public void savedNote_isPickedWhenOpenedAgain() {
        journal.symbol(ann, lab1, "+");
        app.relaunch();

        JournalApp.Form form = tapCell(ann);

        assertEquals("TAB_TAG_SYMBOL", tab(form));
        assertEquals(List.of(PLUS), picked(form, R.id.gridViewSymbols));
        form.tapItem(R.id.gridViewMarks, OTHER_MARK);
        assertEquals("a note is not a mark to start from", "", typedIn());
    }

    @Test
    public void ownNote_isShownOnTheOtherTile_andTypedInAgain() {
        journal.symbol(ann, lab1, "well done");
        app.relaunch();

        JournalApp.Form form = tapCell(ann);

        assertEquals("TAB_TAG_SYMBOL", tab(form));
        assertEquals(List.of(OTHER_SYMBOL), picked(form, R.id.gridViewSymbols));
        assertEquals("well done", tileText(form, R.id.gridViewSymbols, OTHER_SYMBOL));
        form.tapItem(R.id.gridViewSymbols, OTHER_SYMBOL);
        assertEquals("well done", typedIn());
        app.enterAndConfirm("better");
        assertStored(StudyMark.TYPE_SYMBOL, null, "better");
    }

    //============================= The dialog's title =============================================

    @Test
    public void title_isTheStudentAndTheClass() {
        tapCell(ann);

        assertEquals("Adams A. - L1 (2026-09-01)", title());
    }

    @Test
    public void title_ofAClassWithoutAShortTitle_isItsDate() {
        for (String abbr : new String[]{null, "", " "}) {
            long untitled = journal.addClass(abbr, "2026-09-08");
            app.relaunch();

            app.tap(app.markCell(ann, untitled));

            assertEquals("Adams A. - 2026-09-08", title());
            app.db().classes.delete(untitled);
        }
    }

    @Test
    public void title_ofAStudentWithAnEmptyMiddleName_asImportedFromAFile() { // was a crash
        for (String middleName : new String[]{"", " ", "Marie"}) {
            com.drprog.sjournal.db.entity.Student student = app.db().students.get(ann);
            student.setMiddleName(middleName);
            app.db().students.update(ann, student);
            app.relaunch();

            tapCell(ann);

            assertEquals("Marie".equals(middleName) ? "Adams A. M. - L1 (2026-09-01)"
                                 : "Adams A. - L1 (2026-09-01)", title());
        }
    }

    private String title() {
        android.app.Dialog dialog = ((android.app.DialogFragment) app.fragment(
                BlankFragment.KEY_DIALOG_MARK_AUD)).getDialog();
        return String.valueOf(org.robolectric.Shadows.shadowOf(dialog).getTitle());
    }

    //============================= What is not saved ==============================================

    @Test
    public void emptyOrBlankNote_isNotSaved() {
        JournalApp.Form form = tapCell(ann);
        form.tapItem(R.id.gridViewSymbols, OTHER_SYMBOL);
        app.enterAndConfirm(" ");
        form.tapItem(R.id.gridViewSymbols, OTHER_SYMBOL);
        app.enterAndConfirm("");

        assertNull(app.db().marks.get(ann, lab1));
        assertTrue("the dialog stays", app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void emptyMark_isNotSaved() {
        JournalApp.Form form = tapCell(ann);
        form.tapItem(R.id.gridViewMarks, OTHER_MARK);
        app.enterAndConfirm("");

        assertNull(app.db().marks.get(ann, lab1));
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void noNotesInSettings_onlyTheOtherTileIsLeft() {
        app.givenPref(PrefsManager.PREFS_SYMBOL_USER_SET, "");
        app.relaunch();

        JournalApp.Form form = tapCell(ann);
        android.widget.Adapter notes =
                ((android.widget.GridView) form.view(R.id.gridViewSymbols)).getAdapter();
        assertEquals(1, notes.getCount());

        form.tapItem(R.id.gridViewSymbols, 0);
        app.enterAndConfirm("ok");
        assertStored(StudyMark.TYPE_SYMBOL, null, "ok");
    }

    private static String tab(JournalApp.Form form) {
        return ((android.widget.TabHost) form.view(R.id.tabHost)).getCurrentTabTag();
    }

    /** The tiles shown as picked: the saved mark or note. */
    private static List<Integer> picked(JournalApp.Form form, int gridId) {
        android.widget.GridView grid = (android.widget.GridView) form.view(gridId);
        List<Integer> picked = new java.util.ArrayList<Integer>();
        for (int i = 0; i < grid.getAdapter().getCount(); i++) {
            android.graphics.drawable.Drawable bg =
                    grid.getAdapter().getView(i, null, grid).getBackground();
            if (bg instanceof android.graphics.drawable.ColorDrawable
                    && ((android.graphics.drawable.ColorDrawable) bg).getColor()
                    == android.graphics.Color.RED) {
                picked.add(i);
            }
        }
        return picked;
    }

    private static String tileText(JournalApp.Form form, int gridId, int position) {
        android.widget.GridView grid = (android.widget.GridView) form.view(gridId);
        return ((android.widget.TextView) grid.getAdapter().getView(position, null, grid)
                .findViewById(android.R.id.text1)).getText().toString();
    }

    /** What the typing box shows when it opens. */
    private String typedIn() {
        return ((android.widget.EditText) app.alert().findViewById(android.R.id.edit)).getText()
                .toString();
    }

    private JournalApp.Form tapCell(long studentId) {
        app.tap(app.markCell(studentId, lab1));
        return app.form(BlankFragment.KEY_DIALOG_MARK_AUD);
    }

    private void assertStored(int type, Integer mark, String symbol) {
        StudyMark stored = app.db().marks.get(ann, lab1);
        assertEquals(type, stored.getType());
        if (type == StudyMark.TYPE_MARK) assertEquals(mark, stored.getMark());
        assertEquals(symbol, stored.getSymbol());
    }
}
