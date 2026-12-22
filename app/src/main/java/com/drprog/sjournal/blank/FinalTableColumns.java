package com.drprog.sjournal.blank;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.prefs.Dimensions;

import java.util.ArrayList;
import java.util.List;

/**
 * The columns of the final grades table: the grade of each semester, the columns the teacher
 * added, and "+" to add one. A calculated grade is in italic, one set by hand in bold.
 */
class FinalTableColumns implements BlankColumns {
    private final FinalGrades.Table table;
    /** The group's current semester. */
    private final int semester;
    /** The width of each column, as wide as its longest text needs. */
    private int[] widths;

    FinalTableColumns(FinalGrades.Table table, int semester) {
        this.table = table;
        this.semester = semester;
    }

    /** "Semester 2", or the column's title, with its semester if there are several. */
    static String title(Context context, FinalGrades.Table table, FinalGrades.Column column) {
        if (column.isSemester()) {
            return context.getString(R.string.menu_semester_format, column.semester);
        }
        String title = column.column.getTitle() != null ? column.column.getTitle() : "";
        int semesters = 0;
        for (FinalGrades.Column other : table.columns) {
            if (other.isSemester()) semesters++;
        }
        return column.semester != null && semesters > 1
                ? context.getString(R.string.final_column_in_semester, title, column.semester)
                : title;
    }

    /**
     * The width for a column of grades: the style's, or more if the header or a grade, which
     * can be a word, needs it.
     */
    static int columnWidth(Blank blank, String header, List<String> texts) {
        Dimensions top = blank.findDimensions(Blank.KEY_CLASS_TOP);
        Dimensions body = blank.findDimensions(Blank.KEY_CLASS_BODY);
        int width = Math.max(top.getViewWidth() != null ? top.getViewWidth() : 0,
                             body.getViewWidth() != null ? body.getViewWidth() : 0);
        width = Math.max(width, blank.neededWidth(top, header, Typeface.BOLD));
        for (String text : texts) {
            width = Math.max(width, blank.neededWidth(body, text, Typeface.BOLD));
        }
        return width;
    }

    /** The header of a column of grades; a tap opens the column's menu. */
    static TextView headerCell(Blank blank, String title, String key, int width) {
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_TOP);
        TextView view = new TextView(blank.getContext());
        view.setText(title);
        dims.setStyle(view);
        view.setWidth(width);
        blank.setClickableView(view, dims.getBgColor());
        BlankTagHandler tagHandler =
                new BlankTagHandler(BlankTagHandler.CeilType.FINAL_COLUMN, R.id.blank_class_top);
        tagHandler.setKey(key);
        tagHandler.setText(title);
        tagHandler.setTextView(view);
        view.setTag(tagHandler);
        return view;
    }

    /** A student's grade; a tap opens it to set by hand. */
    static TextView gradeCell(Blank blank, FinalGrades.Cell cell, long studentId, String key,
            int width) {
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_BODY);
        TextView view = new TextView(blank.getContext());
        dims.setStyle(view);
        view.setWidth(width);
        view.setText(cell.text);
        view.setTypeface(null, cell.byHand ? Typeface.BOLD : Typeface.ITALIC);
        BlankTagHandler tagHandler =
                new BlankTagHandler(BlankTagHandler.CeilType.FINAL, R.id.blank_class_body);
        tagHandler.setStudentId(studentId);
        tagHandler.setKey(key);
        tagHandler.setText(cell.text);
        tagHandler.setCalculated(cell.calculated);
        tagHandler.setByHand(cell.byHand);
        tagHandler.setTextView(view);
        blank.setClickListener(view);
        view.setTag(tagHandler);
        return view;
    }

    @Override
    public boolean hasAbsentRow() {
        return false;
    }

    @Override
    public boolean offersStudentAddRow() {
        return false;
    }

    @Override
    public void drawHeaders(Blank blank, LinearLayout headerRow) {
        Context context = blank.getContext();
        widths = new int[table.columns.size()];
        for (int i = 0; i < table.columns.size(); i++) {
            FinalGrades.Column column = table.columns.get(i);
            String title = title(context, table, column);
            List<String> texts = new ArrayList<String>();
            for (List<FinalGrades.Cell> row : table.rows.values()) texts.add(row.get(i).text);
            widths[i] = columnWidth(blank, title, texts);
            TextView header = headerCell(blank, title, column.key, widths[i]);
            // The current semester stands out among the others
            if (column.isSemester() && column.semester == semester) {
                header.setTypeface(null, Typeface.BOLD);
            }
            headerRow.addView(header);
        }
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_TOP);
        TextView addColView = new TextView(context);
        addColView.setText(context.getString(R.string.symbol_col_add));
        blank.findDimensions(Blank.KEY_ADD_COL).setStyle(addColView);
        if (dims.getTextSize() != null) addColView.setTextSize(dims.getTextSize());
        blank.setClickableView(addColView, dims.getBgColor());
        BlankTagHandler tagHandler = new BlankTagHandler(
                BlankTagHandler.CeilType.ADD_COL_CEIL_FINAL, R.id.blank_add_column);
        tagHandler.setTextView(addColView);
        addColView.setTag(tagHandler);
        headerRow.addView(addColView);
    }

    @Override
    public void drawRows(Blank blank, List<Student> studentList, LinearLayout body) {
        if (studentList == null) return;
        Dimensions dimsAdd = blank.findDimensions(Blank.KEY_ADD_COL);
        for (Student student : studentList) {
            LinearLayout row = blank.addRow(body);
            List<FinalGrades.Cell> cells = table.rows.get(student.getId());
            for (int i = 0; i < table.columns.size(); i++) {
                row.addView(gradeCell(blank, cells.get(i), student.getId(),
                                      table.columns.get(i).key, widths[i]));
            }
            TextView addBody = new TextView(blank.getContext());
            dimsAdd.setStyle(addBody);
            BlankTagHandler tagHandler =
                    new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_add_column);
            blank.setClickListener(addBody);
            tagHandler.setTextView(addBody);
            addBody.setTag(tagHandler);
            row.addView(addBody);
        }
    }
}
