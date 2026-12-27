package com.drprog.sjournal.usecase;

import android.view.View;
import android.widget.Button;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.entity.Rule;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.dialogs.SumEntryAUDDialog;
import com.drprog.sjournal.preferences.PrefsManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * At the end of the semester a teacher sums up the journal of a group and subject: a column for
 * the marks of a class, or for the absences, each turned into points by rules; then each
 * student's total and average.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SummaryUseCaseTest {

    /** The summary column menu: add, update, delete. */
    private static final int UPDATE = 1;
    private static final int DELETE = 2;

    private JournalApp app;
    private JournalApp.Journal journal;
    private long ann;
    private long bob;
    private long lab1;
    private long lab2;

    @Before
    public void setUp() {
        app = new JournalApp();
        journal = app.givenJournal("Adams", "Brown");
        ann = journal.student(0);
        bob = journal.student(1);
        lab1 = journal.addClass("L1", "2026-09-01");
        lab2 = journal.addClass("L2", "2026-09-08");
        journal.mark(ann, lab1, 5);
        journal.mark(bob, lab1, 4);
        journal.mark(ann, lab2, 3);
        journal.absent(bob, lab2);
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void marksOfClasses_addUpToTheResult() {
        openSummary();
        assertTrue("no columns yet", app.cells(CeilType.SUM_ENTRY).isEmpty());

        addEntry(labType(), classNamed("L1"));
        addEntry(labType(), classNamed("L2"));

        List<SummaryEntry> entries = entries();
        assertEquals(2, entries.size());
        long l1 = entries.get(0).getId();
        long l2 = entries.get(1).getId();
        assertEquals("5", app.mark(ann, l1));
        assertEquals("3", app.mark(ann, l2));
        assertEquals("4", app.mark(bob, l1));
        assertEquals("an absence is not a 0", "", app.mark(bob, l2));
        assertEquals(List.of("8", "4.0"), app.summaryResults(ann));
        assertEquals(List.of("4", "4.0"), app.summaryResults(bob));
    }

    @Test
    public void classWithoutAShortTitle_isChosenByItsDate() throws Exception { // an empty line
        long untitled = journal.addClass(null, "2026-09-15");
        openSummary();

        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType());

        android.widget.Spinner classes = (android.widget.Spinner) form.view(R.id.spinner3);
        String date = android.text.format.DateFormat.getDateFormat(app.context).format(
                com.drprog.sjournal.db.TableClasses.dateFormat.parse("2026-09-15"));
        int checked = 0;
        for (int i = 0; i < classes.getCount(); i++) {
            StudyClass item = (StudyClass) classes.getItemAtPosition(i);
            String expected = item.getId() == untitled ? date : item.getAbbr();
            assertFalse(expected.isEmpty());
            assertEquals(expected, ((android.widget.TextView) classes.getAdapter()
                    .getView(i, null, classes)).getText().toString());
            assertEquals(expected, ((android.widget.TextView) classes.getAdapter()
                    .getDropDownView(i, null, classes)).getText().toString());
            checked++;
        }
        assertEquals("Absences, L1, L2 and the class without a short title", 4, checked);
    }

    @Test
    public void absences_turnedIntoPointsByARule() {
        journal.absent(bob, lab1);
        app.db().marks.delete(app.db().marks.get(bob, lab1).getId());
        journal.absent(bob, lab1);
        openSummary();

        // All class types, absences; a rule: 2 or more absences cost 5 points
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        tapPlus(form);
        app.menuItem(1); // a new rule, after "otherwise": there are none yet
        Button sign = (Button) app.alert().findViewById(R.id.buttonRuleOp1);
        assertEquals(">", sign.getText().toString());
        sign.performClick();
        assertEquals("≥", sign.getText().toString());
        ((android.widget.EditText) app.alert().findViewById(R.id.edit1)).setText("2");
        ((android.widget.EditText) app.alert().findViewById(R.id.edit2)).setText("-5");
        app.confirm();
        form.ok();

        long entry = entries().get(0).getId();
        String header = app.classCell(entry).getText().toString();
        assertTrue(header, header.contains(app.string(R.string.absent_num)));
        assertEquals("-5", app.mark(bob, entry));
        assertEquals("no rule matched", "", app.mark(ann, entry));
        assertEquals(List.of("-5", "-5.0"), app.summaryResults(bob));
        assertEquals("the rule is kept for the next entries", 1,
                     app.db().rules.getAll(null).size());
    }

    @Test
    public void absencesOfOneClassType_withoutRules_areShownButNotCounted() {
        long lectureType = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        long lecture = journal.addClass("Lec1", "2026-09-02", lectureType);
        journal.absent(ann, lecture);
        openSummary();

        addEntry(labType(), null);

        long entry = entries().get(0).getId();
        assertEquals("the lecture absence is not counted", "0", app.mark(ann, entry));
        assertEquals("1", app.mark(bob, entry));
        String header = app.classCell(entry).getText().toString();
        assertTrue(header, header.startsWith("Lab\n"));
        assertTrue("saved as the user left it", entries().get(0).isCounted());
        assertFalse("but a number of absences is no points",
                    entries().get(0).isCountedInResult());
        assertEquals(List.of("0", ""), app.summaryResults(bob));
    }

    @Test
    public void notesTurnedIntoPoints_byTheFirstRuleThatMatches() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        journal.symbol(bob, quiz, "-");
        openSummary();

        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 2);
        addRule(form, "-", 1);
        form.ok();

        long entry = entries().get(0).getId();
        assertEquals(2, app.db().rules.getRules(entry).size());
        assertEquals("2", app.mark(ann, entry));
        assertEquals("1", app.mark(bob, entry));
    }

    @Test
    public void columnLeftOutOfTheResult() {
        openSummary();
        addEntry(labType(), classNamed("L1"));

        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L2"))
                .check(R.id.checkBox).ok();

        assertFalse(entries().get(1).isCounted());
        assertEquals("3", app.mark(ann, entries().get(1).getId()));
        assertEquals("only L1", List.of("5", "5.0"), app.summaryResults(ann));
    }

    @Test
    public void column_changedThenDeleted() {
        openSummary();
        addEntry(labType(), classNamed("L1"));
        long entry = entries().get(0).getId();

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner3, classNamed("L2")).ok();
        assertEquals("3", app.mark(ann, entry));
        assertEquals(lab2, (long) app.db().summaryEntries.get(entry).getClassId());

        app.longTap(app.classCell(entry));
        app.menuItem(DELETE);
        app.form(SumEntryAUDDialog.TAG).ok();
        assertTrue(entries().isEmpty());
        assertTrue(app.cells(CeilType.SUM_ENTRY).isEmpty());
    }

    @Test
    public void averageColumn_canBeHidden() {
        app.givenPref(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, false);
        openSummary();
        addEntry(labType(), classNamed("L1"));

        assertEquals(List.of("5"), app.summaryResults(ann));
    }

    @Test
    public void summaryCells_areWorkedOut_notEdited() {
        openSummary();
        addEntry(labType(), classNamed("L1"));

        app.tap(app.markCell(ann, entries().get(0).getId()));

        assertFalse(app.isShown(com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_MARK_AUD));
    }

    @Test
    public void ruleMadeBefore_isOffered_andNotTwice() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 2);
        form.ok();

        // The next column: the rule is in the list, then not offered again
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        tapPlus(form);
        android.widget.ListAdapter offered = app.alert().getListView().getAdapter();
        assertEquals("otherwise, the rule and a new one", 3, offered.getCount());
        app.menuItem(1);
        tapPlus(form);
        assertEquals("only otherwise and a new one", 2, app.alert().getListView().getAdapter().getCount());
        app.alert().dismiss();
        form.ok();

        assertEquals("2", app.mark(ann, entries().get(1).getId()));
    }

    @Test
    public void ruleTakenOff_withItsMinus() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"));
        addRule(form, "5", 10);
        android.widget.ListView rules = (android.widget.ListView) form.view(R.id.listView);
        assertEquals("the rule and the +", 2, rules.getAdapter().getCount());

        View rule = rules.getAdapter().getView(0, null, rules);
        rule.findViewById(android.R.id.button1).performClick();
        app.settle();
        assertEquals("only the +", 1, rules.getAdapter().getCount());
        form.ok();

        assertTrue(app.db().rules.getRules(entries().get(0).getId()).isEmpty());
        assertEquals("the mark as it is", "5", app.mark(ann, entries().get(0).getId()));
    }

    @Test
    public void columnBeingMade_keepsItsRulesAndColourOnRotation() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"));
        addRule(form, "5", 10);
        app.tap(form.view(R.id.button_color));
        app.menuItem(4); // green

        app.rotate();
        form = app.form(SumEntryAUDDialog.TAG);
        assertEquals("the rule and the +", 2,
                     ((android.widget.ListView) form.view(R.id.listView)).getAdapter().getCount());
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1")).ok();

        SummaryEntry entry = entries().get(0);
        assertEquals(1, app.db().rules.getRules(entry.getId()).size());
        assertEquals(Integer.valueOf(app.context.getResources()
                                             .getIntArray(R.array.colors_value)[4]),
                     entry.getRowColor());
        assertEquals("10", app.mark(ann, entry.getId()));
    }

    @Test
    public void columnLeftOut_isCountedAgain_whenChanged() {
        openSummary();
        addEntry(labType(), classNamed("L1"));
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L2"))
                .check(R.id.checkBox);
        app.tap(form.view(R.id.button_color));
        app.menuItem(4);
        form.ok();
        long l2 = entries().get(1).getId();
        assertEquals("only L1", List.of("5", "5.0"), app.summaryResults(ann));

        app.tap(app.classCell(l2));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        assertTrue("shown as left out",
                   ((android.widget.CheckBox) form.view(R.id.checkBox)).isChecked());
        form.uncheck(R.id.checkBox).ok();

        assertTrue(app.db().summaryEntries.get(l2).isCounted());
        assertEquals("the colour stays", Integer.valueOf(app.context.getResources()
                .getIntArray(R.array.colors_value)[4]), app.db().summaryEntries.get(l2).getRowColor());
        assertEquals(List.of("8", "4.0"), app.summaryResults(ann));
    }

    @Test
    public void columnChanged_keepsItsRules() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 2);
        form.ok();
        long entry = entries().get(0).getId();

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        assertEquals("its rule is shown", 1, rulesInList(form));
        form.check(R.id.checkBox).ok();

        assertEquals(1, app.db().rules.getRules(entry).size());
        assertEquals("2", app.mark(ann, entry));
    }

    @Test
    public void allColumnsLeftOut_noAverage() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        app.form(SumEntryAUDDialog.TAG).select(R.id.spinner2, labType())
                .select(R.id.spinner3, classNamed("L1")).check(R.id.checkBox).ok();

        assertEquals(List.of("0", ""), app.summaryResults(ann));
    }

    @Test
    public void ruleWithoutArgument_isNotMade() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, ">");
        rulePoints().setText("3");
        app.confirm();

        assertEquals(app.string(R.string.error_entry_not_added_values_not_specify), app.toast());
        assertTrue(app.db().rules.getAll(null).isEmpty());
        assertEquals(0, rulesInList(form));
    }

    @Test
    public void ruleWithoutPoints_givesZero() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"));
        openNewRule(form, "≥");
        ruleArgument().setText("5");
        app.confirm();
        assertEquals(app.string(R.string.rule_created_successfully), app.toast());
        form.ok();

        assertEquals(0, app.db().rules.getAll(null).get(0).getResult());
        // 0 points are points: they count in the average
        assertEquals("0", app.mark(ann, entries().get(0).getId()));
        assertEquals(List.of("0", "0.0"), app.summaryResults(ann));
    }

    @Test
    public void ruleSign_forNumbers_dropsATextArgument() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, "=");
        ruleArgument().setText("+");

        signButton().performClick();
        assertEquals("≠", signButton().getText().toString());
        assertEquals("texts compare with ≠ too", "+", ruleArgument().getText().toString());
        signButton().performClick();
        assertEquals(">", signButton().getText().toString());
        assertEquals("", ruleArgument().getText().toString());

        ruleArgument().setText("7");
        signButton().performClick();
        assertEquals("a number stays", "7", ruleArgument().getText().toString());
    }

    @Test
    public void sameRuleMadeAgain_isTheOneThere() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        addRule(form, "+", 2);

        addRule(form, "+", 2);

        assertEquals(app.string(R.string.rule_exists), app.toast());
        assertEquals(1, app.db().rules.getAll(null).size());
        assertEquals("not listed twice", 1, rulesInList(form));
    }

    //============================= Otherwise, empty cells, absences ===============================

    @Test
    public void noteNoRuleMatched_getsOtherwise_andWithoutItIsLeftOut() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        journal.symbol(bob, quiz, "-");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 2);
        addOtherwise(form);
        form.ok();
        long entry = entries().get(0).getId();
        assertEquals("otherwise 0", "0", app.mark(bob, entry));
        assertEquals(List.of("0", "0.0"), app.summaryResults(bob));

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        assertEquals(List.of("[ = + ] ⇒ 2", otherwise(0)), shownRules(form));
        removeRule(form, otherwise(0));
        form.ok();

        assertNull(app.db().summaryEntries.get(entry).getOtherwise());
        assertEquals("2", app.mark(ann, entry));
        assertEquals("left out", "", app.mark(bob, entry));
        assertEquals(List.of("0", ""), app.summaryResults(bob));
    }

    @Test
    public void otherwise_isAlwaysLast_andItsPointsCanBeChanged() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "*");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addOtherwise(form);
        assertEquals(List.of(otherwise(0)), shownRules(form));
        addRule(form, "+", 2);
        addRule(form, "-", 1);
        assertEquals(List.of("[ = + ] ⇒ 2", "[ = - ] ⇒ 1", otherwise(0)), shownRules(form));

        tapRule(form, otherwise(0));
        assertEquals(app.string(R.string.rule_otherwise_title), app.alertTitle());
        app.enterAndConfirm("-3");
        assertEquals(List.of("[ = + ] ⇒ 2", "[ = - ] ⇒ 1", otherwise(-3)), shownRules(form));
        form.ok();

        long entry = entries().get(0).getId();
        assertEquals(Integer.valueOf(-3), app.db().summaryEntries.get(entry).getOtherwise());
        assertEquals("-3", app.mark(ann, entry));
    }

    @Test
    public void columnMadeBefore_keepsItsOtherwise_whenChanged() {
        openSummary();
        addEntry(labType(), classNamed("L2"));
        long entry = entries().get(0).getId();
        giveOtherwise(entry, 0); // as every new column had it up to v0.14.1

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        assertEquals(List.of(otherwise(0)), shownRules(form));
        form.ok();

        assertEquals("the absence is still 0", "0", app.mark(bob, entry));
        assertEquals(List.of("0", "0.0"), app.summaryResults(bob));
    }

    @Test
    public void otherwise_takenOff_canBePutBack() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        assertTrue("a new column has none", shownRules(form).isEmpty());
        addOtherwise(form);
        removeRule(form, otherwise(0));
        assertTrue(shownRules(form).isEmpty());

        tapPlus(form);
        assertEquals("offered first", otherwise(0),
                     app.alert().getListView().getAdapter().getItem(0).toString());
        app.menuItem(0);

        assertEquals(List.of(otherwise(0)), shownRules(form));
    }

    @Test
    public void emptyCell_getsOtherwise_andWithoutItIsLeftOut() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 10);
        addOtherwise(form);
        form.ok();
        long entry = entries().get(0).getId();
        assertEquals("no essay: otherwise 0", "0", app.mark(bob, entry));
        assertEquals(List.of("0", "0.0"), app.summaryResults(bob));

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        removeRule(form, otherwise(0));
        form.ok();

        assertEquals("10", app.mark(ann, entry));
        assertEquals("left out", "", app.mark(bob, entry));
        assertEquals("no average", List.of("0", ""), app.summaryResults(bob));
    }

    @Test
    public void emptyCell_isMatchedByATextRule_beforeOtherwise() {
        long quiz = journal.addClass("Q1", "2026-09-15");
        journal.symbol(ann, quiz, "+");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("Q1"));
        addRule(form, "+", 10);
        openNewRule(form, "≠");
        ruleArgument().setText("+");
        rulePoints().setText("-1");
        app.confirm();
        form.ok();

        long entry = entries().get(0).getId();
        assertEquals("10", app.mark(ann, entry));
        assertEquals("-1", app.mark(bob, entry));
    }

    @Test
    public void kindOfAbsence_matchedByItsOwnSymbol() {
        app.givenPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "н, нп");
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L2"));
        addRule(form, "н", -2);
        addRule(form, "нп", 1);
        form.ok();
        long entry = entries().get(0).getId();
        assertEquals("a plain absence", "-2", app.mark(bob, entry));

        StudyMark absence = app.db().marks.get(bob, lab2);
        absence.setSymbol("нп");
        app.db().marks.update(absence.getId(), absence);
        app.relaunch();
        app.menu(R.id.menu_blank_type_select); // the rating again
        assertEquals("an excused one", "1", app.mark(bob, entry));
    }

    @Test
    public void absence_isNotMatchedByANumberRule() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L2"));
        openNewRule(form, ">");
        ruleArgument().setText("0");
        rulePoints().setText("1");
        app.confirm();
        addOtherwise(form);
        form.ok();
        long entry = entries().get(0).getId();
        assertEquals("1", app.mark(ann, entry));
        assertEquals("not > 0: otherwise", "0", app.mark(bob, entry));

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        addRule(form, app.string(R.string.symbol_absent), -2);
        form.ok();
        assertEquals("-2", app.mark(bob, entry));

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        form = app.form(SumEntryAUDDialog.TAG);
        removeRule(form, "[ = " + app.string(R.string.symbol_absent) + " ] ⇒ -2");
        removeRule(form, otherwise(0));
        form.ok();
        assertEquals("left out", "", app.mark(bob, entry));
    }

    @Test
    public void absencesWithoutRules_canNotBeCounted_untilARuleIsAdded() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        android.widget.CheckBox leftOut = (android.widget.CheckBox) form.view(R.id.checkBox);
        View hint = form.view(R.id.text_counted_hint);
        assertTrue("absences of all classes", leftOut.isChecked());
        assertFalse(leftOut.isEnabled());
        assertEquals(View.VISIBLE, hint.getVisibility());

        openNewRule(form, ">");
        ruleArgument().setText("3");
        rulePoints().setText("0");
        app.confirm();
        assertTrue(leftOut.isEnabled());
        assertFalse("counted, as it was before", leftOut.isChecked());
        assertEquals(View.GONE, hint.getVisibility());

        removeRule(form, "[ > 3 ] ⇒ 0");
        assertTrue(leftOut.isChecked());
        assertFalse(leftOut.isEnabled());

        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"));
        assertTrue("a class can be counted", leftOut.isEnabled());
        assertFalse(leftOut.isChecked());
        assertEquals(View.GONE, hint.getVisibility());
    }

    @Test
    public void absencesSavedWithoutRules_areCounted_whenARuleIsAddedLater() {
        openSummary();
        addEntry(labType(), null); // absences, no rules: saved while locked
        long entry = entries().get(0).getId();

        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, ">");
        ruleArgument().setText("0");
        rulePoints().setText("-1");
        app.confirm();
        assertFalse("not the locked tick",
                    ((android.widget.CheckBox) form.view(R.id.checkBox)).isChecked());
        form.ok();

        assertTrue(app.db().summaryEntries.get(entry).isCounted());
        assertEquals("bob's absence", List.of("-1", "-1.0"), app.summaryResults(bob));
    }

    @Test
    public void columnBeingChanged_keepsOtherwiseOnRotation() {
        openSummary();
        addEntry(labType(), classNamed("L1"));
        long entry = entries().get(0).getId();
        giveOtherwise(entry, 0);
        app.tap(app.classCell(entry));
        app.menuItem(UPDATE);
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        removeRule(form, otherwise(0));

        app.rotate();
        form = app.form(SumEntryAUDDialog.TAG);
        assertTrue("still taken off", shownRules(form).isEmpty());
        form.ok();

        assertNull(app.db().summaryEntries.get(entry).getOtherwise());
    }

    @Test
    public void leftOut_isKept_whileLockedForAbsences_overARotation() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"))
                .check(R.id.checkBox);
        form.select(R.id.spinner2, labType()).selectPosition(R.id.spinner3, 0); // Absences

        app.rotate();
        form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, ">");
        ruleArgument().setText("0");
        rulePoints().setText("1");
        app.confirm();

        assertTrue("left out, as chosen",
                   ((android.widget.CheckBox) form.view(R.id.checkBox)).isChecked());
    }

    @Test
    public void columnOfADeletedClass_hasNoPoints() {
        openSummary();
        addEntry(labType(), classNamed("L1"));
        long entry = entries().get(0).getId();
        giveOtherwise(entry, 0);

        app.db().classes.delete(lab1);
        app.menu(R.id.menu_blank_type_select);
        app.menu(R.id.menu_blank_type_select);

        assertEquals("not otherwise 0 for everyone", "", app.mark(bob, entry));
        assertEquals(List.of("0", ""), app.summaryResults(bob));
    }

    @Test
    public void ruleRow_canBeTapped_despiteItsDeleteButton() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        addOtherwise(form);
        android.widget.ListView rules = (android.widget.ListView) form.view(R.id.listView);
        android.view.ViewGroup row = (android.view.ViewGroup) rules.getAdapter().getView(0, null, rules);

        // A focusable button in a list row takes the row's taps: the list never hears of them
        // (an ImageButton makes itself focusable whatever its XML says: the row has to block it)
        assertEquals(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS, row.getDescendantFocusability());
    }

    @Test
    public void otherwise_notANumber_isNotTaken() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        addOtherwise(form);

        tapRule(form, otherwise(0));
        app.enterAndConfirm("-");

        assertEquals(app.string(R.string.error_points_invalid), app.toast());
        assertEquals(List.of(otherwise(0)), shownRules(form));
    }

    @Test
    public void ruleInThePicker_usedByNoColumn_isDeleted() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, ">");
        ruleArgument().setText("4");
        rulePoints().setText("1");
        app.confirm();
        Rule rule = app.db().rules.getAll(null).get(0);
        removeRule(form, rule.toString()); // made here, not saved with the column

        tapPlus(form);
        android.widget.ListView picker = app.alert().getListView();
        deleteInPicker(picker, rule.toString());

        assertNull("deleted", app.db().rules.get(rule.getId()));
        assertFalse(pickerItems(picker).contains(rule.toString()));
    }

    @Test
    public void ruleInThePicker_usedByAColumn_isHidden_andTheColumnKeepsIt() {
        openSummary();
        long used = columnWithRule(">", "4", "1");
        Rule rule = app.db().rules.getRules(used).get(0);

        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        tapPlus(form);
        deleteInPicker(app.alert().getListView(), rule.toString());
        app.alert().dismiss();

        assertNotNull("kept", app.db().rules.get(rule.getId()));
        assertEquals("the column still has it", List.of(rule), app.db().rules.getRules(used));
        tapPlus(form);
        assertFalse("not offered", pickerItems(app.alert().getListView()).contains(rule.toString()));
    }

    @Test
    public void hiddenRule_madeAgain_isShownAgain() {
        openSummary();
        long used = columnWithRule(">", "4", "1");
        Rule rule = app.db().rules.getRules(used).get(0);
        app.db().rules.deleteOrHide(rule.getId());

        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        openNewRule(form, ">");
        ruleArgument().setText("4");
        rulePoints().setText("1");
        app.confirm();

        assertEquals(app.string(R.string.rule_created_successfully), app.toast());
        assertEquals("the same rule, not a copy", 1, app.db().rules.getAll(null).size());
        assertTrue(shownRules(form).contains(rule.toString()));
        tapPlus(form);
        app.alert().dismiss();
        assertEquals(1, app.db().rules.getShown(null).size());
    }

    @Test
    public void otherwiseInThePicker_cannotBeDeleted() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        tapPlus(form);
        android.widget.ListView picker = app.alert().getListView();

        assertEquals(otherwise(0), pickerItems(picker).get(0));
        assertEquals(View.INVISIBLE, picker.getAdapter().getView(0, null, picker)
                .findViewById(android.R.id.button1).getVisibility());
    }

    @Test
    public void help_explainsTheRating() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);

        app.tap(form.view(R.id.button_help));

        assertEquals(app.string(R.string.sum_entry_help_title), app.alertTitle());
    }

    //============================= Helpers ========================================================

    private String otherwise(int points) {
        return app.string(R.string.rule_otherwise, points);
    }

    private void openSummary() {
        app.launch();
        app.menu(R.id.menu_blank_type_select);
        assertEquals("Math", app.topic().substring("IT-11  |  ".length(), "IT-11  |  ".length() + 4));
        assertEquals(View.GONE, app.view(R.id.blankPlaceholder).getVisibility());
    }

    /** A column for the class's marks, or for the absences in the class type if no class. */
    private void addEntry(StudyClassType classType, StudyClass studyClass) {
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, classType);
        if (studyClass != null) form.select(R.id.spinner3, studyClass);
        form.ok();
        assertEquals(app.string(R.string.sum_entry_created), app.toast());
    }

    /** "= symbol ⇒ points", made in the rule dialog. */
    private void addRule(JournalApp.Form form, String symbol, int points) {
        openNewRule(form, "=");
        ruleArgument().setText(symbol);
        rulePoints().setText(String.valueOf(points));
        app.confirm();
    }

    /** "Otherwise ⇒ 0", picked from the + of the rules: it is offered first. */
    private void addOtherwise(JournalApp.Form form) {
        tapPlus(form);
        app.menuItem(0);
    }

    /** Sets "otherwise" of a saved column. */
    private void giveOtherwise(long entryId, int points) {
        SummaryEntry entry = app.db().summaryEntries.get(entryId);
        entry.setOtherwise(points);
        app.db().summaryEntries.update(entryId, entry);
    }

    /** Opens the dialog of a new rule from the + of the rules, and picks the sign. */
    private void openNewRule(JournalApp.Form form, String sign) {
        tapPlus(form);
        android.widget.ListView choice = app.alert().getListView();
        app.menuItem(choice.getAdapter().getCount() - 1);
        while (!sign.equals(signButton().getText().toString())) signButton().performClick();
    }

    private Button signButton() {
        return (Button) app.alert().findViewById(R.id.buttonRuleOp1);
    }

    private android.widget.EditText ruleArgument() {
        return (android.widget.EditText) app.alert().findViewById(R.id.edit1);
    }

    private android.widget.EditText rulePoints() {
        return (android.widget.EditText) app.alert().findViewById(R.id.edit2);
    }

    /** The rules in the column dialog's list, without "otherwise" and the +. */
    private int rulesInList(JournalApp.Form form) {
        android.widget.ListAdapter adapter =
                ((android.widget.ListView) form.view(R.id.listView)).getAdapter();
        int rules = 0;
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItem(i) instanceof Rule) rules++;
        }
        return rules;
    }

    /** The list of the column dialog's rules, as shown: e.g. "[ = + ] ⇒ 2", "[ otherwise ] ⇒ 0". */
    private List<String> shownRules(JournalApp.Form form) {
        android.widget.ListAdapter adapter =
                ((android.widget.ListView) form.view(R.id.listView)).getAdapter();
        List<String> shown = new java.util.ArrayList<String>();
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItem(i) != null) shown.add(adapter.getItem(i).toString());
        }
        return shown;
    }

    /** A saved column of L1 with one new rule; returns its id. */
    private long columnWithRule(String sign, String argument, String points) {
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        JournalApp.Form form = app.form(SumEntryAUDDialog.TAG);
        form.select(R.id.spinner2, labType()).select(R.id.spinner3, classNamed("L1"));
        openNewRule(form, sign);
        ruleArgument().setText(argument);
        rulePoints().setText(points);
        app.confirm();
        form.ok();
        return entries().get(entries().size() - 1).getId();
    }

    private List<String> pickerItems(android.widget.ListView picker) {
        List<String> items = new java.util.ArrayList<String>();
        android.widget.ListAdapter adapter = picker.getAdapter();
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItem(i) != null) items.add(adapter.getItem(i).toString());
        }
        return items;
    }

    /** Taps the ✕ of a rule in the rule picker. */
    private void deleteInPicker(android.widget.ListView picker, String shown) {
        int position = pickerItems(picker).indexOf(shown);
        assertTrue(shown + " in " + pickerItems(picker), position >= 0);
        android.view.View minus = picker.getAdapter().getView(position, null, picker)
                .findViewById(android.R.id.button1);
        assertEquals(View.VISIBLE, minus.getVisibility());
        minus.performClick();
        app.settle();
    }

    /** Taps the + under the rules. */
    private void tapPlus(JournalApp.Form form) {
        android.widget.ListView rules = (android.widget.ListView) form.view(R.id.listView);
        form.tapItem(R.id.listView, rules.getAdapter().getCount() - 1);
    }

    /** Taps a rule in the list, e.g. "otherwise". */
    private void tapRule(JournalApp.Form form, String shown) {
        int position = shownRules(form).indexOf(shown);
        assertTrue(shown + " in " + shownRules(form), position >= 0);
        form.tapItem(R.id.listView, position);
    }

    /** Takes a rule off with its minus. */
    private void removeRule(JournalApp.Form form, String shown) {
        android.widget.ListView rules = (android.widget.ListView) form.view(R.id.listView);
        int position = shownRules(form).indexOf(shown);
        assertTrue(shown + " in " + shownRules(form), position >= 0);
        rules.getAdapter().getView(position, null, rules).findViewById(android.R.id.button1)
                .performClick();
        app.settle();
    }

    private List<SummaryEntry> entries() {
        return app.db().summaryEntries.getEntries(journal.groupId, journal.subjectId,
                                                  app.db().groups.get(journal.groupId)
                                                          .getSemester());
    }

    private StudyClassType labType() {
        return app.db().classTypes.get(journal.classTypeId);
    }

    private StudyClass classNamed(String abbr) {
        for (StudyClass studyClass : app.db().classes.getAll(null)) {
            if (abbr.equals(studyClass.getAbbr())) return studyClass;
        }
        throw new AssertionError("no class " + abbr);
    }
}
