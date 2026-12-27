package com.drprog.sjournal.db.entity;

import com.drprog.sjournal.utils.ExcludeFromJacocoGeneratedReport;


import com.drprog.sjournal.db.utils.BaseJournalEntity;

import java.util.Collections;
import java.util.List;

/**
 * Created by Romka on 01.02.14.
 */
public class SummaryEntry extends BaseJournalEntity {
    public List<Rule> ruleList;
    private String text;
    private int semester;
    private long groupId;
    private long subjectId;
    private Long classTypeId;
    private Long classId;
    private Integer rowColor;
    private Integer textColor;
    private boolean isCounted = true;
    /** Null in a new column: an empty cell or an absence is no 0, unless the teacher says so. */
    private Integer otherwise;

    public SummaryEntry() {
    }

    public SummaryEntry(int semester, long groupId, long subjectId, Long classTypeId,
            Long classId) {
        this.semester = semester;
        this.groupId = groupId;
        this.subjectId = subjectId;
        this.classTypeId = classTypeId;
        this.classId = classId;
    }


    public int getSemester() {
        return semester;
    }

    public void setSemester(int semester) {
        this.semester = semester;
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



    public Integer getRowColor() {
        return rowColor;
    }

    public void setRowColor(Integer rowColor) {
        this.rowColor = rowColor;
    }

    public Integer getTextColor() {
        return textColor;
    }

    public void setTextColor(Integer textColor) {
        this.textColor = textColor;
    }


    public Long getClassTypeId() {
        return classTypeId;
    }

    public void setClassTypeId(Long classTypeId) {
        this.classTypeId = classTypeId;
    }

    public List<Rule> getRuleList() {
        return ruleList;
    }

    public void setRuleList(List<Rule> ruleList) {
        this.ruleList = ruleList;
    }

    public Long getClassId() {
        return classId;
    }

    public void setClassId(Long classId) {
        this.classId = classId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    @Override
    public String toString() {
        return text;
    }

    @ExcludeFromJacocoGeneratedReport("boilerplate")
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        SummaryEntry that = (SummaryEntry) o;

        if (groupId != that.groupId) return false;
        if (semester != that.semester) return false;
        if (subjectId != that.subjectId) return false;
        return !(classTypeId != null ? !classTypeId.equals(that.classTypeId) :
                that.classTypeId != null);

    }

    @ExcludeFromJacocoGeneratedReport("boilerplate")
    @Override
    public int hashCode() {
        int result = semester;
        result = 31 * result + (int) (groupId ^ (groupId >>> 32));
        result = 31 * result + (int) (subjectId ^ (subjectId >>> 32));
        result = 31 * result + (classTypeId != null ? classTypeId.hashCode() : 0);
        return result;
    }

    /**
     * Points of a class's cell: a mark as it is when there are no rules; else the first rule
     * that matches, or {@link #getOtherwise()}. A mark tries every rule, the text ones too: a
     * 5 is not "Н", so "≠ Н" matches it (up to v0.11.0 marks skipped text rules; kept on
     * purpose, so the order of rules matters). An empty cell or an absence is matched by text
     * rules only (e.g. "≠ +" or "= Н"), then gets "otherwise" too. Without "otherwise", a cell
     * that no rule matched has no points: it doesn't lower the average.
     *
     * @param mark         the cell, or null if it's empty
     * @param absentSymbol how a plain absence shows in the journal, e.g. "Н"; another kind
     *                     of absence, e.g. "НП", is matched by its own symbol
     * @return the points, or null: the cell counts neither in the result nor in the average
     */
    public Integer pointsOf(StudyMark mark, String absentSymbol) {
        int type = mark == null ? StudyMark.TYPE_NO_MARK : mark.getType();
        switch (type) {
            case StudyMark.TYPE_MARK:
                if (mark.getMark() == null) return pointsOfNothing(null);
                if (rules().isEmpty()) return mark.getMark();
                return firstRuleOrOtherwise(String.valueOf(mark.getMark()));
            case StudyMark.TYPE_SYMBOL:
                return firstRuleOrOtherwise(mark.getSymbol());
            case StudyMark.TYPE_ABSENT:
                return pointsOfNothing(mark.getSymbol() != null && !mark.getSymbol().isEmpty()
                                               ? mark.getSymbol() : absentSymbol);
            default:
                return pointsOfNothing(null);
        }
    }

    /**
     * Points of a number of absences: the number itself when there are no rules (it is not
     * counted in the result then, see {@link #isCountedInResult()}); else the first rule that
     * matches, or {@link #getOtherwise()}.
     */
    public Integer pointsOfAbsences(int absences) {
        if (rules().isEmpty()) return absences;
        for (Rule rule : rules()) {
            Integer res = rule.applyTo(absences);
            if (res != null) return res;
        }
        return otherwise;
    }

    private Integer firstRuleOrOtherwise(String text) {
        for (Rule rule : rules()) {
            Integer res = rule.applyTo(text);
            if (res != null) return res;
        }
        return otherwise;
    }

    /**
     * An empty cell or an absence: only a text rule can match it, e.g. "≠ +" or "= Н", then
     * {@link #getOtherwise()}.
     */
    private Integer pointsOfNothing(String text) {
        for (Rule rule : rules()) {
            if (rule.hasNumberArgument()) continue;
            Integer res = rule.applyTo(text);
            if (res != null) return res;
        }
        return otherwise;
    }

    private List<Rule> rules() {
        return ruleList != null ? ruleList : Collections.<Rule>emptyList();
    }

    /** A column of the absences (not of a class). */
    public boolean isAbsences() {
        return classId == null;
    }

    /**
     * Whether the column's points add up to the result and the average: not when it's left out,
     * nor when it's a number of absences without rules, which is no points.
     */
    public boolean isCountedInResult() {
        return isCounted && !(isAbsences() && rules().isEmpty());
    }

    /** The points of a mark or a symbol that no rule matched, or null: no points. */
    public Integer getOtherwise() {
        return otherwise;
    }

    public void setOtherwise(Integer otherwise) {
        this.otherwise = otherwise;
    }

    public boolean isCounted() {
        return isCounted;
    }

    public void setCounted(boolean isCounted) {
        this.isCounted = isCounted;
    }
}
