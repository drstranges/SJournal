package com.drprog.sjournal.blank;

import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.FinalGrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The final grades of a group in a subject: a grade for each semester, calculated from its
 * rating, then the columns the teacher added ({@link FinalColumn}): typed by hand, a sum or an
 * average of other columns, or a grade by a scale. A grade set by hand stands in place of the
 * calculated one, and the columns after it are calculated from it.
 */
final class FinalGrades {

    private FinalGrades() {
    }

    /** What a cell shows. */
    static final class Cell {
        static final Cell EMPTY = new Cell("", "", false);

        final String text;
        /** What it would show if not set by hand; "" if nothing is calculated. */
        final String calculated;
        final boolean byHand;

        Cell(String text, String calculated, boolean byHand) {
            this.text = text;
            this.calculated = calculated;
            this.byHand = byHand;
        }
    }

    /** A column of the table: the grade of a semester, or one the teacher added. */
    static final class Column {
        final String key;
        /** The semester it stands in, or null: after all semesters. */
        final Integer semester;
        /** Null for the grade of a semester. */
        final FinalColumn column;

        Column(String key, Integer semester, FinalColumn column) {
            this.key = key;
            this.semester = semester;
            this.column = column;
        }

        boolean isSemester() {
            return column == null;
        }
    }

    static final class Table {
        final List<Column> columns = new ArrayList<Column>();
        /** The cells of each student, one per column. */
        final Map<Long, List<Cell>> rows = new HashMap<Long, List<Cell>>();

        Cell cell(long studentId, String key) {
            List<Cell> row = rows.get(studentId);
            for (int i = 0; row != null && i < columns.size(); i++) {
                if (columns.get(i).key.equals(key)) return row.get(i);
            }
            return Cell.EMPTY;
        }

        Column column(String key) {
            for (Column column : columns) {
                if (column.key.equals(key)) return column;
            }
            return null;
        }
    }

    /**
     * The grade a semester's rating gives.
     *
     * @param source a FinalColumn.SOURCE_*
     * @param totals {result, cells counted}, see {@link SummaryColumns#resultOf}
     * @return "" if the student has no points, or nothing is calculated
     */
    static String semesterGrade(String source, int[] totals) {
        if (totals == null || totals[1] == 0) return "";
        if (FinalColumn.SOURCE_RESULTS.equals(source)) return String.valueOf(totals[0]);
        if (FinalColumn.SOURCE_NONE.equals(source)) return "";
        return String.valueOf(Math.round((float) totals[0] / totals[1]));
    }

    /** A semester's grade of a student: calculated, or the one set by hand. */
    static Cell semesterCell(String calculated, String byHand) {
        if (calculated == null) calculated = "";
        return byHand != null ? new Cell(byHand, calculated, true)
                : new Cell(calculated, calculated, false);
    }

    /**
     * @param semesters     the semesters to show, in order
     * @param everySemester what "every semester" stands for as a source: the semesters the
     *                      subject has classes or grades set by hand in, not an empty one the
     *                      group has moved on to
     * @param semesterCalc  for each semester, the calculated grade of each student
     * @param columns       the columns the teacher added, in their order
     * @param grades        the grades set by hand
     */
    static Table build(List<Integer> semesters, List<Integer> everySemester,
            Map<Integer, Map<Long, String>> semesterCalc, List<FinalColumn> columns, List<FinalGrade> grades, List<Long> studentIds) {
        Table table = new Table();
        for (Integer semester : semesters) {
            table.columns.add(new Column(FinalColumn.semesterKey(semester), semester, null));
            for (FinalColumn column : columns) {
                if (semester.equals(column.getSemester())) {
                    table.columns.add(new Column(column.key(), semester, column));
                }
            }
        }
        for (FinalColumn column : columns) {
            if (column.getSemester() == null || !semesters.contains(column.getSemester())) {
                table.columns.add(new Column(column.key(), null, column));
            }
        }
        Map<String, String> byHand = new HashMap<String, String>();
        for (FinalGrade grade : grades) byHand.put(grade.studentId + ":" + grade.key, grade.value);
        for (Long studentId : studentIds) {
            Row row = new Row(studentId, table, everySemester, semesterCalc, byHand);
            List<Cell> cells = new ArrayList<Cell>();
            for (Column column : table.columns) cells.add(row.cell(column.key));
            table.rows.put(studentId, cells);
        }
        return table;
    }

    /** Works out the cells of one student, each once. */
    private static final class Row {
        private final long studentId;
        private final Table table;
        private final List<Integer> semesters;
        private final Map<Integer, Map<Long, String>> semesterCalc;
        private final Map<String, String> byHand;
        private final Map<String, Cell> done = new HashMap<String, Cell>();
        /** The columns being worked out: one that needs itself is empty. */
        private final Set<String> busy = new HashSet<String>();

        Row(long studentId, Table table, List<Integer> semesters,
                Map<Integer, Map<Long, String>> semesterCalc, Map<String, String> byHand) {
            this.studentId = studentId;
            this.table = table;
            this.semesters = semesters;
            this.semesterCalc = semesterCalc;
            this.byHand = byHand;
        }

        Cell cell(String key) {
            Cell cell = done.get(key);
            if (cell != null) return cell;
            if (!busy.add(key)) return Cell.EMPTY;
            String calculated = calculate(key);
            busy.remove(key);
            cell = semesterCell(calculated, byHand.get(studentId + ":" + key));
            done.put(key, cell);
            return cell;
        }

        private String calculate(String key) {
            Integer semester = FinalColumn.semesterOf(key);
            if (semester != null) {
                Map<Long, String> grades = semesterCalc.get(semester);
                String grade = grades != null ? grades.get(studentId) : null;
                return grade != null ? grade : "";
            }
            Column column = table.column(key);
            if (column == null || column.column == null) return "";
            FinalColumn c = column.column;
            List<String> sources = new ArrayList<String>();
            for (String source : c.sourceKeys()) {
                if (FinalColumn.ALL_SEMESTERS.equals(source)) {
                    for (Integer s : semesters) sources.add(FinalColumn.semesterKey(s));
                } else {
                    sources.add(source);
                }
            }
            if (sources.isEmpty()) return "";
            switch (c.getKind()) {
                case FinalColumn.KIND_SUM:
                case FinalColumn.KIND_AVG: {
                    double sum = 0;
                    for (String source : sources) {
                        Double number = number(cell(source).text);
                        if (number == null) return "";
                        sum += number;
                    }
                    return c.getKind() == FinalColumn.KIND_SUM ? format(sum)
                            : String.valueOf(Math.round(sum / sources.size()));
                }
                case FinalColumn.KIND_SCALE: {
                    Double number = number(cell(sources.get(0)).text);
                    return number == null ? "" : byScale(c.getScale(), number);
                }
                default:
                    return "";
            }
        }
    }

    /** The number a cell shows, or null if it is empty or not a number. */
    static Double number(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            return Double.valueOf(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String format(double number) {
        return number == Math.rint(number) ? String.valueOf((long) number)
                : String.format(Locale.ROOT, "%.1f", number);
    }

    /**
     * The grade of the scale for the number: that of the highest "from" the number reaches, or
     * the one for anything lower.
     *
     * @param scale lines of "from|grade"; "|grade" is for anything lower
     */
    static String byScale(String scale, double number) {
        if (scale == null) return "";
        String otherwise = "";
        String grade = null;
        double reached = 0;
        for (String line : scale.split("\n")) {
            int bar = line.indexOf('|');
            if (bar < 0) continue;
            String text = line.substring(bar + 1).trim();
            Double from = number(line.substring(0, bar));
            if (from == null) {
                otherwise = text;
            } else if (number >= from && (grade == null || from > reached)) {
                grade = text;
                reached = from;
            }
        }
        return grade != null ? grade : otherwise;
    }
}
