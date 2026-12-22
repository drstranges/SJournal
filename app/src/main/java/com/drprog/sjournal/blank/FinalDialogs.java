package com.drprog.sjournal.blank;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.FragmentManager;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.dialogs.FinalColumnDialog;
import com.drprog.sjournal.dialogs.FinalGradeDialog;
import com.drprog.sjournal.utils.RunUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The dialogs of the final grades: a grade set by hand, the menu of a semester's grades, and
 * the columns of the final grades table, added one by one or as a ready set.
 */
class FinalDialogs {
    private final BlankFragment fragment;

    FinalDialogs(BlankFragment fragment) {
        this.fragment = fragment;
    }

    private Activity activity() {
        return fragment.getActivity();
    }

    private SQLiteJournalHelper db() {
        return SQLiteJournalHelper.getWritableInstance(activity());
    }

    private void leavingStyle(Runnable action) {
        BlankStyleFragment.whenLeaving(fragment.getFragmentManager(), action);
    }

    /** "Final grade, semester 2", or the title of a column of the table. */
    private String columnTitle(String key) {
        BlankData data = fragment.blankData();
        if (data != null && data.finalTable != null) {
            FinalGrades.Column column = data.finalTable.column(key);
            if (column != null && !column.isSemester()) {
                return FinalTableColumns.title(activity(), data.finalTable, column);
            }
        }
        Integer semester = FinalColumn.semesterOf(key);
        return semester != null ? activity().getString(R.string.final_grade_of_semester, semester)
                : "";
    }

    //============================= A grade ========================================================

    /** Opens a student's grade to set it by hand, or to take that off. */
    void showGrade(final BlankTagHandler tag) {
        final BlankSelection selection = fragment.selection;
        if (selection.groupId == null || selection.subjectId == null
                || tag.getStudentId() == null || tag.getKey() == null) {
            return;
        }
        leavingStyle(() -> {
            fragment.getFragmentManager()
                    .popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            Student student = db().students.get(tag.getStudentId());
            if (student == null) return;
            String title = activity().getString(
                    R.string.final_grade_title,
                    StudentNameFormat.format(student, StudentNameFormat.LAST_FIRST),
                    columnTitle(tag.getKey()));
            FinalGradeDialog.newInstance(fragment, BlankFragment.CODE_DIALOG_FINAL,
                                         selection.groupId, selection.subjectId,
                                         tag.getStudentId(), tag.getKey(), title,
                                         tag.getCalculated(),
                                         tag.isByHand() ? tag.getText() : null)
                    .show(fragment.getFragmentManager(), FinalGradeDialog.TAG);
        });
    }

    //============================= A column's menu ================================================

    /** A tap on the header of a column of grades. */
    void showColumnMenu(final String key) {
        if (key == null || fragment.selection.groupId == null
                || fragment.selection.subjectId == null) {
            return;
        }
        final Integer semester = FinalColumn.semesterOf(key);
        if (semester == null) {
            showColumn(FinalColumn.columnIdOf(key), null);
            return;
        }
        String[] items = {activity().getString(R.string.final_menu_keep),
                activity().getString(R.string.final_menu_source),
                activity().getString(R.string.final_menu_delete_all)};
        new AlertDialog.Builder(activity())
                .setTitle(columnTitle(key))
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        keepCalculated(key);
                    } else if (which == 1) {
                        chooseSource(semester);
                    } else {
                        askToDeleteAll(key);
                    }
                })
                .show();
    }

    /** Sets the calculated grades of the semester as they are now, so they change no more. */
    private void keepCalculated(String key) {
        BlankData data = fragment.blankData();
        if (data == null || data.studentList == null) return;
        long groupId = fragment.selection.groupId;
        long subjectId = fragment.selection.subjectId;
        int kept = 0;
        for (Student student : data.studentList) {
            FinalGrades.Cell cell = data.finalTable != null
                    ? data.finalTable.cell(student.getId(), key)
                    : data.semesterFinals != null ? data.semesterFinals.get(student.getId())
                    : null;
            if (cell == null || cell.byHand || cell.calculated.isEmpty()) continue;
            db().finalGrades.set(groupId, subjectId, student.getId(), key, cell.calculated);
            kept++;
        }
        RunUtils.showToast(activity(), activity().getString(R.string.final_kept, kept));
        if (kept > 0) fragment.refreshBlank();
    }

    private static final List<String> SOURCES = Arrays.asList(
            FinalColumn.SOURCE_AVG, FinalColumn.SOURCE_RESULTS, FinalColumn.SOURCE_NONE);

    /** What the grade of the semester is calculated from. */
    private void chooseSource(final int semester) {
        final long groupId = fragment.selection.groupId;
        final long subjectId = fragment.selection.subjectId;
        String[] items = {activity().getString(R.string.final_source_avg),
                activity().getString(R.string.final_source_results),
                activity().getString(R.string.final_source_none)};
        int checked = SOURCES.indexOf(db().finalColumns
                                              .getSemesterSource(groupId, subjectId, semester));
        new AlertDialog.Builder(activity())
                .setTitle(R.string.final_menu_source)
                .setSingleChoiceItems(items, checked, (dialog, which) -> {
                    db().finalColumns.setSemesterSource(groupId, subjectId, semester,
                                                        SOURCES.get(which));
                    dialog.dismiss();
                    fragment.refreshBlank();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void askToDeleteAll(final String key) {
        new AlertDialog.Builder(activity())
                .setTitle(R.string.final_menu_delete_all)
                .setMessage(R.string.final_delete_all_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    db().finalGrades.deleteAll(fragment.selection.groupId,
                                               fragment.selection.subjectId, key);
                    fragment.refreshBlank();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    //============================= Columns ========================================================

    /** The semesters the table shows. */
    private List<Integer> semesters() {
        List<Integer> semesters = new ArrayList<Integer>();
        BlankData data = fragment.blankData();
        if (data != null && data.finalTable != null) {
            for (FinalGrades.Column column : data.finalTable.columns) {
                if (column.isSemester()) semesters.add(column.semester);
            }
        }
        return semesters;
    }

    /** The column's settings; those of a new column if {@code columnId} is null. */
    private void showColumn(final Long columnId, final Integer semester) {
        leavingStyle(() -> {
            fragment.getFragmentManager()
                    .popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            List<Integer> semesters = semesters();
            int[] shown = new int[semesters.size()];
            for (int i = 0; i < shown.length; i++) shown[i] = semesters.get(i);
            FinalColumnDialog.newInstance(fragment, BlankFragment.CODE_DIALOG_FINAL,
                                          fragment.selection.groupId,
                                          fragment.selection.subjectId, columnId, shown, semester)
                    .show(fragment.getFragmentManager(), FinalColumnDialog.TAG);
        });
    }

    /** "+": ready sets of columns for a school or a university, or a column of one's own. */
    void showAddColumns() {
        if (fragment.selection.groupId == null || fragment.selection.subjectId == null) return;
        String[] items = {activity().getString(R.string.final_set_year),
                activity().getString(R.string.final_set_year_exam),
                activity().getString(R.string.final_set_exam100),
                activity().getString(R.string.final_set_credit),
                activity().getString(R.string.final_set_own)};
        new AlertDialog.Builder(activity())
                .setTitle(R.string.final_add_title)
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            forYear(false);
                            break;
                        case 1:
                            forYear(true);
                            break;
                        case 2:
                            forSemester(semester -> inPoints(semester, this::addExam100));
                            break;
                        case 3:
                            forSemester(semester -> inPoints(semester, this::addCredit));
                            break;
                        default:
                            showColumn(null, null);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private interface SemesterSet {
        void add(int semester);
    }

    /** Asks which semester the set is for, if the table shows more than one. */
    private void forSemester(final SemesterSet set) {
        final List<Integer> semesters = semesters();
        if (semesters.isEmpty()) return;
        if (semesters.size() == 1) {
            set.add(semesters.get(0));
            return;
        }
        String[] items = new String[semesters.size()];
        for (int i = 0; i < items.length; i++) {
            items[i] = activity().getString(R.string.menu_semester_format, semesters.get(i));
        }
        new AlertDialog.Builder(activity())
                .setTitle(R.string.final_choose_semester)
                .setItems(items, (dialog, which) -> set.add(semesters.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private FinalColumn add(Integer semester, int titleResId, int kind, String sources,
            String scale) {
        FinalColumn column = new FinalColumn(fragment.selection.groupId,
                                             fragment.selection.subjectId, semester,
                                             activity().getString(titleResId), kind, sources,
                                             scale);
        db().finalColumns.add(column);
        return column;
    }

    /** A column of the table as it is saved, if it is one of these. */
    private interface ColumnMatch {
        boolean matches(FinalColumn column);
    }

    private FinalColumn find(ColumnMatch match) {
        for (FinalColumn column : db().finalColumns.getColumns(fragment.selection.groupId,
                                                               fragment.selection.subjectId)) {
            if (match.matches(column)) return column;
        }
        return null;
    }

    private static boolean sameSemester(FinalColumn column, Integer semester) {
        return semester == null ? column.getSemester() == null
                : semester.equals(column.getSemester());
    }

    private void alreadyThere() {
        RunUtils.showToast(activity(), R.string.final_set_exists);
    }

    /**
     * Asks which semesters make the year: a year grade is of its own semesters, not of every
     * semester of a subject that goes on for years. The last two with classes are offered; the
     * second of a year can be one yet to come, and the grade waits for it.
     */
    private void forYear(final boolean withExam) {
        List<Integer> shown = semesters();
        List<Integer> withClasses = db().classes.getSemesters(fragment.selection.groupId,
                                                              fragment.selection.subjectId);
        int last = !withClasses.isEmpty() ? withClasses.get(withClasses.size() - 1)
                : !shown.isEmpty() ? shown.get(shown.size() - 1) : 1;
        // A year is semesters 1 and 2, 3 and 4…
        int first = last % 2 == 0 ? last - 1 : last;
        final List<Integer> offered = new ArrayList<Integer>(new java.util.TreeSet<Integer>(shown));
        for (int semester = Math.max(first, 1); semester <= first + 1; semester++) {
            if (!offered.contains(semester)) offered.add(semester);
        }
        java.util.Collections.sort(offered);
        String[] items = new String[offered.size()];
        final boolean[] checked = new boolean[offered.size()];
        for (int i = 0; i < items.length; i++) {
            items[i] = activity().getString(R.string.menu_semester_format, offered.get(i));
            checked[i] = offered.get(i) == first || offered.get(i) == first + 1;
        }
        new AlertDialog.Builder(activity())
                .setTitle(R.string.final_year_semesters)
                .setMultiChoiceItems(items, checked,
                                     (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    List<String> sources = new ArrayList<String>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) sources.add(FinalColumn.semesterKey(offered.get(i)));
                    }
                    if (sources.isEmpty()) {
                        RunUtils.showToast(activity(), R.string.final_column_need_sources);
                    } else {
                        addYear(sources, withExam);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Year: the average of its semesters; with an exam typed by hand and their average. What
     * the table has of it already is not added again.
     */
    private void addYear(final List<String> sources, boolean withExam) {
        FinalColumn found = find(column -> column.getSemester() == null
                && column.getKind() == FinalColumn.KIND_AVG
                && column.sourceKeys().size() == sources.size()
                && column.sourceKeys().containsAll(sources));
        final FinalColumn year = found != null ? found : add(null, R.string.final_col_year,
                FinalColumn.KIND_AVG, android.text.TextUtils.join(",", sources), null);
        boolean hasFinal = find(column -> column.getSemester() == null
                && column.getKind() == FinalColumn.KIND_AVG
                && column.sourceKeys().contains(year.key())) != null;
        if (found != null && (!withExam || hasFinal)) {
            alreadyThere();
            return;
        }
        if (withExam && !hasFinal) {
            FinalColumn exam = add(null, R.string.final_col_exam, FinalColumn.KIND_HAND, null,
                                   null);
            add(null, R.string.final_col_final, FinalColumn.KIND_AVG,
                year.key() + "," + exam.key(), null);
        }
        fragment.refreshBlank();
    }

    /**
     * The sets of a university count a semester in points. Says so before the grade of the
     * semester, in the Rating too, becomes the sum of its points instead of their average.
     */
    private void inPoints(final int semester, final SemesterSet set) {
        final long groupId = fragment.selection.groupId;
        final long subjectId = fragment.selection.subjectId;
        if (FinalColumn.SOURCE_RESULTS.equals(
                db().finalColumns.getSemesterSource(groupId, subjectId, semester))) {
            set.add(semester);
            return;
        }
        new AlertDialog.Builder(activity())
                .setTitle(activity().getString(R.string.menu_semester_format, semester))
                .setMessage(activity().getString(R.string.final_points_message, semester))
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    db().finalColumns.setSemesterSource(groupId, subjectId, semester,
                                                        FinalColumn.SOURCE_RESULTS);
                    set.add(semester);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * A semester with an exam, 100 points: the semester's points, then the exam typed by hand,
     * their total and the grade the scale gives for it.
     */
    private void addExam100(final int semester) {
        final String points = FinalColumn.semesterKey(semester);
        if (find(column -> sameSemester(column, semester)
                && column.getKind() == FinalColumn.KIND_SUM
                && column.sourceKeys().contains(points)) != null) {
            alreadyThere();
            fragment.refreshBlank();
            return;
        }
        FinalColumn exam = add(semester, R.string.final_col_exam, FinalColumn.KIND_HAND, null,
                               null);
        FinalColumn total = add(semester, R.string.final_col_total, FinalColumn.KIND_SUM,
                                points + "," + exam.key(), null);
        add(semester, R.string.final_col_grade, FinalColumn.KIND_SCALE, total.key(),
            activity().getString(R.string.final_scale_100));
        fragment.refreshBlank();
    }

    /** A semester with a credit: a credit is from 60 of its points. */
    private void addCredit(final int semester) {
        final String points = FinalColumn.semesterKey(semester);
        if (find(column -> sameSemester(column, semester)
                && column.getKind() == FinalColumn.KIND_SCALE
                && column.sourceKeys().size() == 1
                && column.sourceKeys().contains(points)) != null) {
            alreadyThere();
        } else {
            add(semester, R.string.final_col_credit, FinalColumn.KIND_SCALE, points,
                activity().getString(R.string.final_scale_credit));
        }
        fragment.refreshBlank();
    }
}
