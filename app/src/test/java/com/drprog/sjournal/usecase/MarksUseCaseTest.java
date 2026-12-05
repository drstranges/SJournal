package com.drprog.sjournal.usecase;

import static org.junit.Assert.assertTrue;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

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
