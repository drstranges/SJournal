package com.drprog.sjournal.blank;

import android.content.Context;
import android.widget.LinearLayout;

import com.drprog.sjournal.R;
import com.drprog.sjournal.preferences.AbsenceSymbols;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.FinalGrade;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.db.prefs.DimensionsContainer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Everything needed to draw a blank, loaded from the DB in the background.
 * <p>
 * Holds no Views and no Activity: the views are built from it on the main thread
 * by {@link #draw(Blank, List)}.
 */
public class BlankData {
    public static final String TAG = "BLANK_DATA";

    /** What a blank shows. */
    public enum Type {
        /** The marks of the classes of a class type. */
        CLASSES,
        /** The rating of the current semester. */
        SUMMARY,
        /** The final grades of every semester. */
        FINAL
    }

    final Type type;
    /** The rating: {@link Type#SUMMARY}. */
    final boolean isSummary;
    final List<Dimensions> dimensionsList;
    String topText;
    /** The group's current semester: the one shown. */
    int semester;
    /** What the choice bar shows for this blank. */
    BlankSetup.Names names;
    List<StudyClass> classList;
    List<Student> studentList;
    /** The group leader's student id, or null. */
    Long leaderId;
    List<StudyMark> markList;
    List<SummaryEntry> summaryEntryList;
    List<BlankTagHandler> tagHandlerList;
    /** In the rating: each student's final grade of the semester shown. */
    Map<Long, FinalGrades.Cell> semesterFinals;
    /** The final grades table. */
    FinalGrades.Table finalTable;

    private BlankData(Type type, List<Dimensions> dimensionsList) {
        this.type = type;
        this.isSummary = type == Type.SUMMARY;
        this.dimensionsList = dimensionsList;
    }

    /**
     * What a class is called in the rating: its short title, or its date if it has none, so
     * it is never an empty header or an empty line to choose.
     */
    public static String classTitle(Context context, StudyClass studyClass) {
        String abbr = studyClass.getAbbr();
        return abbr != null && !abbr.trim().isEmpty() ? abbr
                : ClassColumns.formatDate(context, studyClass.getDate());
    }

    /**
     * Loads a blank of classes, or the summary blank if {@code isSummary}. Call it off the main
     * thread.
     *
     * @return null if the blank is not selected or doesn't exist anymore
     */
    public static BlankData load(Context context, Long groupId, Long subjectId, Long classTypeId,
            boolean isSummary) {
        return load(context, groupId, subjectId, classTypeId,
                    isSummary ? Type.SUMMARY : Type.CLASSES);
    }

    /**
     * Loads the blank of this type. Call it off the main thread.
     *
     * @return null if the blank is not selected or doesn't exist anymore
     */
    public static BlankData load(Context context, Long groupId, Long subjectId, Long classTypeId,
            Type type) {
        context = context.getApplicationContext();
        List<Dimensions> dimensionsList =
                new DimensionsContainer(context).loadCurrentDimensionProfile();
        BlankData data = new BlankData(type, dimensionsList);
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        dbHelper.setFrozenOn(TAG);
        try {
            boolean loaded = type == Type.CLASSES
                    ? data.loadClasses(dbHelper, groupId, subjectId, classTypeId)
                    : data.loadSummary(context, dbHelper, groupId, subjectId, classTypeId);
            return loaded ? data : null;
        } finally {
            dbHelper.setFrozenOff(TAG);
        }
    }

    private boolean loadClasses(SQLiteJournalHelper dbHelper, Long groupId, Long subjectId,
            Long classTypeId) {
        if (groupId == null || subjectId == null || classTypeId == null) return false;
        StudyGroup studyGroup = dbHelper.groups.get(groupId);
        StudySubject studySubject = dbHelper.subjects.get(subjectId);
        StudyClassType studyClassType = dbHelper.classTypes.get(classTypeId);
        if (studyGroup == null || studySubject == null || studyClassType == null) return false;
        topText = studyGroup.getCode() + "  |  " +
                studySubject.toString() + "  |  " +
                studyClassType.getAbbr();
        semester = studyGroup.getSemester();
        classList = dbHelper.classes.getClasses(groupId, subjectId, classTypeId,
                                                studyGroup.getSemester());
        studentList = dbHelper.students.getStudentsByGroupId(groupId, studyGroup.getSemester());
        leaderId = studyGroup.getLeaderId();
        names = BlankSetup.Names.of(groupId, subjectId, classTypeId, studyGroup,
                                    studentList.size(), studySubject, studyClassType);
        markList = dbHelper.marks.getMarks(groupId, subjectId, classTypeId,
                                           studyGroup.getSemester());
        return true;
    }

    private boolean loadSummary(Context context, SQLiteJournalHelper dbHelper, Long groupId,
            Long subjectId, Long classTypeId) {
        if (groupId == null || subjectId == null) return false;
        StudyGroup studyGroup = dbHelper.groups.get(groupId);
        StudySubject studySubject = dbHelper.subjects.get(subjectId);
        if (studyGroup == null || studySubject == null) return false;
        studentList = dbHelper.students.getStudentsByGroupId(groupId, studyGroup.getSemester());
        leaderId = studyGroup.getLeaderId();
        semester = studyGroup.getSemester();
        // The class type is not part of the summary, but stays chosen in the choice bar
        names = BlankSetup.Names.of(groupId, subjectId, classTypeId, studyGroup,
                                    studentList.size(), studySubject,
                                    classTypeId != null ? dbHelper.classTypes.get(classTypeId)
                                            : null);
        if (type == Type.FINAL) {
            loadFinal(context, dbHelper, groupId, subjectId);
            topText = studyGroup.getCode() + "  |  " + studySubject.toString() + "  |  "
                    + context.getString(R.string.final_grades);
            return true;
        }
        tagHandlerList = new ArrayList<BlankTagHandler>();
        summaryEntryList = loadEntries(context, dbHelper, groupId, subjectId, semester,
                                       studentList, tagHandlerList);
        String source = dbHelper.finalColumns.getSemesterSource(groupId, subjectId, semester);
        Map<Long, String> byHand = new HashMap<Long, String>();
        String key = FinalColumn.semesterKey(semester);
        for (FinalGrade grade : dbHelper.finalGrades.getGrades(groupId, subjectId)) {
            if (key.equals(grade.key)) byHand.put(grade.studentId, grade.value);
        }
        semesterFinals = new HashMap<Long, FinalGrades.Cell>();
        for (Student student : studentList) {
            String calculated = FinalGrades.semesterGrade(source, SummaryColumns
                    .resultOf(student.getId(), summaryEntryList, tagHandlerList));
            semesterFinals.put(student.getId(), FinalGrades
                    .semesterCell(calculated, byHand.get(student.getId())));
        }
        topText = studyGroup.getCode() + "  |  " + studySubject.toString();
        return true;
    }

    /**
     * The final grades table: the grade of each semester the subject has classes or grades set
     * by hand in, and of the current one, calculated from that semester's rating for the students listed in it;
     * then the columns the teacher added.
     */
    private void loadFinal(Context context, SQLiteJournalHelper dbHelper, long groupId,
            long subjectId) {
        List<FinalColumn> columns = dbHelper.finalColumns.getColumns(groupId, subjectId);
        List<FinalGrade> byHand = dbHelper.finalGrades.getGrades(groupId, subjectId);
        // The semesters with something in them: classes, or a grade set by hand
        TreeSet<Integer> filled =
                new TreeSet<Integer>(dbHelper.classes.getSemesters(groupId, subjectId));
        for (FinalGrade grade : byHand) {
            Integer of = FinalColumn.semesterOf(grade.key);
            if (of != null) filled.add(of);
        }
        List<Integer> withClasses = new ArrayList<Integer>(filled);
        TreeSet<Integer> semesters = new TreeSet<Integer>(filled);
        semesters.add(semester);
        for (FinalColumn column : columns) {
            if (column.getSemester() != null) semesters.add(column.getSemester());
        }
        Map<Integer, Map<Long, String>> semesterCalc = new HashMap<Integer, Map<Long, String>>();
        for (Integer s : semesters) {
            List<Student> students = s == semester ? studentList
                    : dbHelper.students.getStudentsByGroupId(groupId, s);
            List<BlankTagHandler> tags = new ArrayList<BlankTagHandler>();
            List<SummaryEntry> entries =
                    loadEntries(context, dbHelper, groupId, subjectId, s, students, tags);
            String source = dbHelper.finalColumns.getSemesterSource(groupId, subjectId, s);
            Map<Long, String> grades = new HashMap<Long, String>();
            for (Student student : students) {
                grades.put(student.getId(), FinalGrades.semesterGrade(source, SummaryColumns
                        .resultOf(student.getId(), entries, tags)));
            }
            semesterCalc.put(s, grades);
        }
        List<Long> studentIds = new ArrayList<Long>();
        for (Student student : studentList) studentIds.add(student.getId());
        List<Integer> shown = new ArrayList<Integer>(semesters);
        finalTable = FinalGrades.build(shown, withClasses.isEmpty() ? shown : withClasses,
                                       semesterCalc, columns,
                                       byHand, studentIds);
    }

    /**
     * The rating columns of a semester, with their titles and rules.
     *
     * @param tagHandlerList gets the cell of each student in each column
     */
    private static List<SummaryEntry> loadEntries(Context context, SQLiteJournalHelper dbHelper,
            long groupId, long subjectId, int semester, List<Student> studentList,
            List<BlankTagHandler> tagHandlerList) {
        List<SummaryEntry> summaryEntryList =
                dbHelper.summaryEntries.getEntries(groupId, subjectId, semester);
        String absentSymbol = AbsenceSymbols.of(context).first();

        for (SummaryEntry entry : summaryEntryList) {
            entry.ruleList = dbHelper.rules.getRules(entry.getId());
            if (entry.getClassId() != null) {
                StudyClass studyClass = dbHelper.classes.get(entry.getClassId());
                if (studyClass != null) {
                    entry.setText(classTitle(context, studyClass));
                } else {
                    entry.setText(context.getString(R.string.summary_entry_deleted));
                }

                // The class is gone: no cells, no "otherwise" points for everyone
                if (studyClass == null) continue;
                Map<Long, StudyMark> marksByStudent = new HashMap<Long, StudyMark>();
                for (StudyMark mark : dbHelper.marks.getMarks(groupId, entry.getClassId())) {
                    marksByStudent.put(mark.getStudentId(), mark);
                }
                // Every student, an empty cell too: a rule may give it points
                for (Student student : studentList) {
                    BlankTagHandler tagHandler =
                            new BlankTagHandler(BlankTagHandler.CeilType.MARK,
                                                R.id.blank_class_body);
                    tagHandler.setClassId(entry.getId());
                    tagHandler.setStudentId(student.getId());
                    tagHandler.setValue(entry.pointsOf(marksByStudent.get(student.getId()),
                                                       absentSymbol));
                    tagHandlerList.add(tagHandler);
                }
            } else {
                String text = "";
                if (entry.getClassTypeId() != null) {
                    StudyClassType classType = dbHelper.classTypes.get(entry.getClassTypeId());
                    String abbr = classType != null ? classType.getAbbr()
                            : context.getString(R.string.summary_entry_deleted);
                    text = abbr + "\n";
                }
                text = text + context.getResources().getString(R.string.absent_num);
                entry.setText(text);

                for (Student student : studentList) {
                    BlankTagHandler tagHandler =
                            new BlankTagHandler(BlankTagHandler.CeilType.MARK,
                                                R.id.blank_class_body);
                    tagHandler.setClassId(entry.getId());
                    tagHandler.setStudentId(student.getId());
                    int absentNum = dbHelper.marks.getAbsentNumInSemester(groupId,
                                                                          student.getId(),
                                                                          entry.getSubjectId(),
                                                                          entry.getClassTypeId(),
                                                                          semester);
                    tagHandler.setValue(entry.pointsOfAbsences(absentNum));
                    tagHandlerList.add(tagHandler);
                }
            }
        }
        return summaryEntryList;
    }

    /**
     * Builds the views of this blank with {@code blank}. Call it on the main thread.
     *
     * @param styleOverride a style to use instead of the saved one (while it's being edited),
     *                      or null
     */
    public LinearLayout draw(Blank blank, List<Dimensions> styleOverride) {
        blank.setDimensionsList(styleOverride != null ? styleOverride : dimensionsList);
        BlankColumns columns;
        switch (type) {
            case SUMMARY:
                columns = new SummaryColumns(summaryEntryList, tagHandlerList, semester,
                                             semesterFinals);
                break;
            case FINAL:
                columns = new FinalTableColumns(finalTable, semester);
                break;
            default:
                columns = new ClassColumns(classList, markList);
        }
        return blank.draw(topText, studentList, leaderId, columns);
    }
}
