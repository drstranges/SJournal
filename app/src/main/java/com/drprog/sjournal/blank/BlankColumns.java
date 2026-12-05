package com.drprog.sjournal.blank;

import android.widget.LinearLayout;

import com.drprog.sjournal.db.entity.Student;

import java.util.List;

/**
 * The columns of a blank right of the student names: classes with their marks
 * ({@link ClassColumns}) or summary entries with their results ({@link SummaryColumns}).
 */
interface BlankColumns {

    /** Adds the column headers to the top row. */
    void drawHeaders(Blank blank, LinearLayout headerRow);

    /** Whether a row of absences is shown under the students. */
    boolean hasAbsentRow();

    /**
     * Whether the "+" row to add a student stays under the students: until there is a class to
     * mark, adding the students is what is left to do. Without students it is always shown.
     */
    boolean offersStudentAddRow();

    /** Adds the cells of each student's row, and the absences row if there is one. */
    void drawRows(Blank blank, List<Student> studentList, LinearLayout body);
}
