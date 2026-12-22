package com.drprog.sjournal.db.entity;

import com.drprog.sjournal.db.utils.BaseJournalEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * A column of the final grades table of a group and subject, added by the teacher: an exam typed
 * by hand, a sum or an average of other columns, or a grade by a scale. A row of
 * {@link #KIND_SEMESTER} is not a column of its own: it says what the grade of that semester is
 * calculated from.
 */
public class FinalColumn extends BaseJournalEntity {
    /** Typed by hand, e.g. an exam. */
    public static final int KIND_HAND = 0;
    /** The sum of the source columns; empty until each has a number. */
    public static final int KIND_SUM = 1;
    /** The average of the source columns, rounded; empty until each has a number. */
    public static final int KIND_AVG = 2;
    /** The grade that {@link #getScale()} gives for the number in the one source column. */
    public static final int KIND_SCALE = 3;
    /** What a semester's grade is calculated from: {@link #getSources()} is one SOURCE_*. */
    public static final int KIND_SEMESTER = 4;

    /** A semester's grade from the rating's average, rounded: the default. */
    public static final String SOURCE_AVG = "AVG";
    /** A semester's grade is the rating's result, the sum of the points. */
    public static final String SOURCE_RESULTS = "RES";
    /** A semester's grade is not calculated, only set by hand. */
    public static final String SOURCE_NONE = "NONE";

    /** In {@link #getSources()}: the grade of every semester. */
    public static final String ALL_SEMESTERS = "S*";

    private long groupId;
    private long subjectId;
    /** The semester the column stands in, or null: after all semesters. */
    private Integer semester;
    private int position;
    private String title;
    private int kind;
    private String sources;
    private String scale;

    public FinalColumn() {
    }

    public FinalColumn(long groupId, long subjectId, Integer semester, String title, int kind,
            String sources, String scale) {
        this.groupId = groupId;
        this.subjectId = subjectId;
        this.semester = semester;
        this.title = title;
        this.kind = kind;
        this.sources = sources;
        this.scale = scale;
    }

    /** The key of the grade of a semester, as columns refer to it. */
    public static String semesterKey(int semester) {
        return "S" + semester;
    }

    /** The semester of a {@link #semesterKey}, or null if the key is of a column. */
    public static Integer semesterOf(String key) {
        if (key == null || !key.startsWith("S") || key.equals(ALL_SEMESTERS)) return null;
        try {
            return Integer.valueOf(key.substring(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String columnKey(long columnId) {
        return "C" + columnId;
    }

    /** The id of the column of a {@link #columnKey}, or null if the key is of a semester. */
    public static Long columnIdOf(String key) {
        if (key == null || !key.startsWith("C")) return null;
        try {
            return Long.valueOf(key.substring(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The key other columns refer to this one by. */
    public String key() {
        return columnKey(getId());
    }

    /** The keys of the columns this one is calculated from. */
    public List<String> sourceKeys() {
        List<String> keys = new ArrayList<String>();
        if (sources == null) return keys;
        for (String key : sources.split(",")) {
            if (!key.trim().isEmpty()) keys.add(key.trim());
        }
        return keys;
    }

    public void setSourceKeys(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            if (sb.length() > 0) sb.append(',');
            sb.append(key);
        }
        sources = sb.toString();
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(long subjectId) {
        this.subjectId = subjectId;
    }

    public Integer getSemester() {
        return semester;
    }

    public void setSemester(Integer semester) {
        this.semester = semester;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getKind() {
        return kind;
    }

    public void setKind(int kind) {
        this.kind = kind;
    }

    public String getSources() {
        return sources;
    }

    public void setSources(String sources) {
        this.sources = sources;
    }

    /** Lines of "from|grade", the highest first; a line "|grade" is for anything lower. */
    public String getScale() {
        return scale;
    }

    public void setScale(String scale) {
        this.scale = scale;
    }

    @Override
    public String toString() {
        return title;
    }
}
