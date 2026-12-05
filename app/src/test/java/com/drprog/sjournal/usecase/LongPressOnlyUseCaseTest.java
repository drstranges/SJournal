package com.drprog.sjournal.usecase;

import android.os.Looper;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * A teacher who taps cells by accident sets cells to open with a long press only: a tap then
 * only says how to open them; the "+" cells still work with a tap.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class LongPressOnlyUseCaseTest {

    private JournalApp app;
    private JournalApp.Journal journal;
    private long lab;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        lab = journal.addClass("L1", "2026-09-01");
        app.givenPref(PrefsManager.PREFS_BLANK_OPEN_ON_LONG_PRESS, true);
        app.launch();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void aTapOnAMark_onlySaysHow_aLongPressOpensIt() {
        app.tap(app.markCell(journal.student(0), lab));

        assertFalse(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
        assertEquals(app.string(R.string.toast_long_press_to_open), app.toast());

        app.longTap(app.markCell(journal.student(0), lab));
        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void tapsOnAStudentOrAClass_openNothing() {
        app.tap(app.studentCell(journal.student(0)));
        app.tap(app.classCell(lab));

        assertNull("no menu", org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void thePlusCells_stillOpenWithATap() {
        app.tap(app.cell(CeilType.ADD_COL_CEIL));

        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_CLASS_AUD));
    }

    @Test
    public void editClassOnClick_stillOpensTheClassWithATap() {
        app.givenPref(PrefsManager.PREFS_BLANK_EDIT_CLASS_ON_CLICK, true);

        app.tap(app.classCell(lab));

        assertEquals("L1", app.form(BlankFragment.KEY_DIALOG_CLASS_AUD).text(R.id.editAbbr));
    }

    @Test
    public void theHint_isNotRepeatedOnQuickTaps() {
        app.tap(app.markCell(journal.student(0), lab));
        app.tap(app.markCell(journal.student(1), lab));
        assertNull("not again at once", app.toast());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));
        app.tap(app.markCell(journal.student(1), lab));
        assertEquals(app.string(R.string.toast_long_press_to_open), app.toast());
    }

    @Test
    public void settingOff_aTapOpensTheMark() {
        app.givenPref(PrefsManager.PREFS_BLANK_OPEN_ON_LONG_PRESS, false);

        app.tap(app.markCell(journal.student(0), lab));

        assertTrue(app.isShown(BlankFragment.KEY_DIALOG_MARK_AUD));
        assertNull("no hint", app.toast());
    }
}
