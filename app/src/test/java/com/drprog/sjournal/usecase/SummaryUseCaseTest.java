package com.drprog.sjournal.usecase;

import android.view.View;
import android.widget.Button;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        assertEquals("an absence is no mark", "", app.mark(bob, l2));
        assertEquals(List.of("8", "4.0"), app.summaryResults(ann));
        assertEquals(List.of("4", "2.0"), app.summaryResults(bob));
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
        form.tapItem(R.id.listView, 0); // the + of the rules
        app.menuItem(0); // a new rule: there are none yet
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
    public void absencesOfOneClassType_withoutRules_areCounted() {
        long lectureType = app.db().classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        long lecture = journal.addClass("Lec1", "2026-09-02", lectureType);
        journal.absent(ann, lecture);
        openSummary();

        addEntry(labType(), null);

        long entry = entries().get(0).getId();
        assertEquals("the lecture absence is not counted", "", app.mark(ann, entry));
        assertEquals("1", app.mark(bob, entry));
        String header = app.classCell(entry).getText().toString();
        assertTrue(header, header.startsWith("Lab\n"));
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
        form.tapItem(R.id.listView, 0);
        android.widget.ListAdapter offered = app.alert().getListView().getAdapter();
        assertEquals("the rule and a new one", 2, offered.getCount());
        app.menuItem(0);
        form.tapItem(R.id.listView, 1);
        assertEquals("only a new one", 1, app.alert().getListView().getAdapter().getCount());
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
        assertEquals(1, rules.getAdapter().getCount());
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
    public void allColumnsLeftOut_averageIsZero() {
        openSummary();
        app.tap(app.cell(CeilType.ADD_COL_CEIL_SUM));
        app.form(SumEntryAUDDialog.TAG).select(R.id.spinner2, labType())
                .select(R.id.spinner3, classNamed("L1")).check(R.id.checkBox).ok();

        assertEquals(List.of("0", "0.0"), app.summaryResults(ann));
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
        // 0 points show as an empty cell
        assertEquals("", app.mark(ann, entries().get(0).getId()));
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

    //============================= Helpers ========================================================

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

    /** Opens the dialog of a new rule from the + of the rules, and picks the sign. */
    private void openNewRule(JournalApp.Form form, String sign) {
        android.widget.ListView rules = (android.widget.ListView) form.view(R.id.listView);
        form.tapItem(R.id.listView, rules.getAdapter().getCount() - 1);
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

    /** The rules in the column dialog's list, without its +. */
    private int rulesInList(JournalApp.Form form) {
        return ((android.widget.ListView) form.view(R.id.listView)).getAdapter().getCount() - 1;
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
