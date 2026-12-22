package com.drprog.sjournal.db.entity;

/** A final grade set by hand: of a semester, or in a column of the final grades table. */
public class FinalGrade {
    public final long studentId;
    /** {@link FinalColumn#semesterKey} or {@link FinalColumn#columnKey}. */
    public final String key;
    public final String value;

    public FinalGrade(long studentId, String key, String value) {
        this.studentId = studentId;
        this.key = key;
        this.value = value;
    }
}
