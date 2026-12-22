package com.drprog.sjournal.blank;

import android.content.Context;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.preferences.AbsenceSymbols;
import com.drprog.sjournal.preferences.PrefsManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A journal as CSV, to open in a spreadsheet: what the blank shows, the marks of a class type
 * or the rating.
 * <p>
 * The first line is the group, the subject and the class type (or "Rating"), the semester, and
 * the group leader if the group has one ("Group leader: Potter Harry").
 * Then a row per student: number, Student ID, last, first and middle name in columns of their
 * own, then a column per class with the marks as shown (numbers as numbers, symbols and
 * absences as text) and the student's absences; or a column per rating column with its points,
 * then the result, the average and the final grade of the semester; or the columns of the final
 * grades table. The marks end with the absences of each class.
 * <p>
 * Fields are separated by ";", as spreadsheets expect where the decimal separator is a comma,
 * and quoted only if they need it. The average has a point, whatever the language.
 */
final class JournalCsv {
    static final char SEPARATOR = ';';
    /** Lets Excel know the file is UTF-8: Cyrillic names show right. */
    static final String BOM = "\uFEFF";

    private JournalCsv() {
    }

    /** The CSV of a journal loaded with {@link BlankData#load}; lines end with CRLF. */
    static String of(Context context, BlankData data) {
        List<List<String>> rows = new ArrayList<List<String>>();
        BlankSetup.Names names = data.names;
        List<String> first = new ArrayList<String>(Arrays.asList(
                names.group, names.subject,
                data.type == BlankData.Type.FINAL ? context.getString(R.string.final_grades)
                        : data.isSummary ? context.getString(R.string.menu_blank_type_summary)
                        : names.classTypeShort,
                context.getString(R.string.menu_semester_format, data.semester)));
        Student leader = leaderOf(data);
        if (leader != null) {
            first.add(context.getString(R.string.csv_leader, StudentNameFormat
                    .format(leader, StudentNameFormat.LAST_FIRST)));
        }
        rows.add(first);
        if (data.type == BlankData.Type.FINAL) {
            addFinal(context, data, rows);
        } else if (data.isSummary) {
            addRating(context, data, rows);
        } else {
            addMarks(context, data, rows);
        }
        StringBuilder csv = new StringBuilder();
        for (List<String> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) csv.append(SEPARATOR);
                csv.append(field(row.get(i)));
            }
            csv.append("\r\n");
        }
        return csv.toString();
    }

    private static Student leaderOf(BlankData data) {
        if (data.leaderId == null || data.studentList == null) return null;
        for (Student student : data.studentList) {
            if (data.leaderId.equals(student.getId())) return student;
        }
        return null;
    }

    private static List<String> studentHeader(Context context) {
        return new ArrayList<String>(Arrays.asList(
                context.getString(R.string.symbol_num), context.getString(R.string.student_id),
                context.getString(R.string.name_last), context.getString(R.string.name_first),
                context.getString(R.string.name_middle)));
    }

    private static List<String> studentCells(int position, Student student) {
        return new ArrayList<String>(Arrays.asList(
                String.valueOf(position), student.getNumber(), student.getLastName(),
                student.getFirstName(), student.getMiddleName()));
    }

    private static void addMarks(Context context, BlankData data, List<List<String>> rows) {
        AbsenceSymbols absences = AbsenceSymbols.of(context);
        List<StudyClass> classes = data.classList;
        Map<String, StudyMark> marks = new HashMap<String, StudyMark>();
        for (StudyMark mark : data.markList) {
            marks.put(mark.getStudentId() + ":" + mark.getClassId(), mark);
        }

        List<String> header = studentHeader(context);
        for (StudyClass studyClass : classes) header.add(classHeader(studyClass));
        header.add(context.getString(R.string.absent_num));
        rows.add(header);

        int[] absentInClass = new int[classes.size()];
        for (int i = 0; i < data.studentList.size(); i++) {
            Student student = data.studentList.get(i);
            List<String> row = studentCells(i + 1, student);
            int absent = 0;
            for (int c = 0; c < classes.size(); c++) {
                StudyMark mark = marks.get(student.getId() + ":" + classes.get(c).getId());
                if (mark != null && mark.getType() == StudyMark.TYPE_ABSENT) {
                    absent++;
                    absentInClass[c]++;
                    row.add(absences.shownFor(mark));
                } else {
                    row.add(mark != null ? mark.toString() : "");
                }
            }
            row.add(String.valueOf(absent));
            rows.add(row);
        }

        List<String> absentRow = new ArrayList<String>(
                Arrays.asList("", "", "", "", context.getString(R.string.blank_absent_row)));
        for (int count : absentInClass) absentRow.add(String.valueOf(count));
        rows.add(absentRow);
    }

    private static void addRating(Context context, BlankData data, List<List<String>> rows) {
        boolean withAverage = PrefsManager.getInstance(context).getPrefs()
                .getBoolean(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, true);
        List<SummaryEntry> entries = data.summaryEntryList;

        List<String> header = studentHeader(context);
        for (SummaryEntry entry : entries) header.add(oneLine(entry.toString()));
        header.add(context.getString(R.string.result));
        if (withAverage) header.add(context.getString(R.string.result_avg));
        header.add(context.getString(R.string.final_grade));
        rows.add(header);

        for (int i = 0; i < data.studentList.size(); i++) {
            Student student = data.studentList.get(i);
            List<String> row = studentCells(i + 1, student);
            for (SummaryEntry entry : entries) {
                Integer points = SummaryColumns.findSumTag(data.tagHandlerList, student.getId(),
                                                           entry.getId()).getValue();
                row.add(points != null ? String.valueOf(points) : "");
            }
            int[] totals = SummaryColumns.resultOf(student.getId(), entries, data.tagHandlerList);
            row.add(String.valueOf(totals[0]));
            if (withAverage) {
                row.add(totals[1] > 0 ? String.format(Locale.ROOT, "%.1f",
                                                       (float) totals[0] / totals[1]) : "");
            }
            FinalGrades.Cell finalCell = data.semesterFinals.get(student.getId());
            row.add(finalCell != null ? finalCell.text : "");
            rows.add(row);
        }
    }

    private static void addFinal(Context context, BlankData data, List<List<String>> rows) {
        FinalGrades.Table table = data.finalTable;
        List<String> header = studentHeader(context);
        for (FinalGrades.Column column : table.columns) {
            header.add(FinalTableColumns.title(context, table, column));
        }
        rows.add(header);
        for (int i = 0; i < data.studentList.size(); i++) {
            Student student = data.studentList.get(i);
            List<String> row = studentCells(i + 1, student);
            for (FinalGrades.Cell cell : table.rows.get(student.getId())) row.add(cell.text);
            rows.add(row);
        }
    }

    /** "L1 2026-09-01", or the date alone for a class without a short title. */
    static String classHeader(StudyClass studyClass) {
        String abbr = studyClass.getAbbr();
        String date = studyClass.getDate() != null ? studyClass.getDate() : "";
        return abbr == null || abbr.isEmpty() ? date : (abbr + " " + date).trim();
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s*\\n\\s*", " ").trim();
    }

    /** As it is, or quoted if it has the separator, a quote or a line break. */
    static String field(String value) {
        if (value == null) return "";
        if (value.indexOf(SEPARATOR) < 0 && value.indexOf('"') < 0 && value.indexOf('\n') < 0
                && value.indexOf('\r') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
