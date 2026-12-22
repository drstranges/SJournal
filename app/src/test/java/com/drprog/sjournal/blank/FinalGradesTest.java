package com.drprog.sjournal.blank;

import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.FinalGrade;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** How the final grades are worked out from the semesters' ratings and the teacher's columns. */
public class FinalGradesTest {
    private static final long ANN = 1;
    private static final long BOB = 2;
    private static final String SCALE = "90|A\n82|B\n74|C\n64|D\n60|E\n|FX";

    private final List<FinalColumn> columns = new ArrayList<FinalColumn>();
    private final List<FinalGrade> byHand = new ArrayList<FinalGrade>();
    private final Map<Integer, Map<Long, String>> semesters =
            new HashMap<Integer, Map<Long, String>>();
    private long nextId = 1;
    /** The semesters the subject has classes in; null: all of them. */
    private List<Integer> withClasses;

    private void semester(int semester, String ann, String bob) {
        Map<Long, String> grades = new HashMap<Long, String>();
        grades.put(ANN, ann);
        grades.put(BOB, bob);
        semesters.put(semester, grades);
    }

    private FinalColumn column(Integer semester, String title, int kind, String sources,
            String scale) {
        FinalColumn column = new FinalColumn(1L, 1L, semester, title, kind, sources, scale);
        column.setId(nextId++);
        columns.add(column);
        return column;
    }

    private void byHand(long studentId, String key, String value) {
        FinalGrade grade = new FinalGrade(studentId, key, value);
        byHand.add(grade);
    }

    private FinalGrades.Table build() {
        List<Integer> shown = new ArrayList<Integer>(semesters.keySet());
        java.util.Collections.sort(shown);
        return FinalGrades.build(shown, withClasses != null ? withClasses : shown, semesters,
                                 columns, byHand, Arrays.asList(ANN, BOB));
    }

    private static List<String> texts(FinalGrades.Table table, long studentId) {
        List<String> texts = new ArrayList<String>();
        for (FinalGrades.Cell cell : table.rows.get(studentId)) texts.add(cell.text);
        return texts;
    }

    @Test
    public void semesterGrade_isTheRoundedAverage_theResult_orNothing() {
        assertEquals("8", FinalGrades.semesterGrade(FinalColumn.SOURCE_AVG, new int[]{23, 3}));
        assertEquals("23", FinalGrades.semesterGrade(FinalColumn.SOURCE_RESULTS, new int[]{23, 3}));
        assertEquals("", FinalGrades.semesterGrade(FinalColumn.SOURCE_NONE, new int[]{23, 3}));
        assertEquals("half goes up", "3", FinalGrades.semesterGrade(null, new int[]{5, 2}));
        assertEquals("no points yet", "", FinalGrades.semesterGrade(null, new int[]{0, 0}));
    }

    @Test
    public void scale_givesTheGradeOfTheHighestStepReached() {
        assertEquals("A", FinalGrades.byScale(SCALE, 90));
        assertEquals("B", FinalGrades.byScale(SCALE, 89.5));
        assertEquals("E", FinalGrades.byScale(SCALE, 60));
        assertEquals("FX", FinalGrades.byScale(SCALE, 59));
        assertEquals("in any order of lines", "B", FinalGrades.byScale("|F\n60|E\n82|B", 85));
        assertEquals("nothing lower", "", FinalGrades.byScale("60|pass", 10));
    }

    @Test
    public void school_yearIsTheAverageOfTheSemesters_finalOfYearAndExam() {
        semester(1, "9", "7");
        semester(2, "10", "8");
        FinalColumn year = column(null, "Year", FinalColumn.KIND_AVG, FinalColumn.ALL_SEMESTERS,
                                  null);
        FinalColumn exam = column(null, "Exam", FinalColumn.KIND_HAND, null, null);
        column(null, "Final", FinalColumn.KIND_AVG, year.key() + "," + exam.key(), null);
        byHand(ANN, exam.key(), "8");

        FinalGrades.Table table = build();

        assertEquals("9.5 rounds up", Arrays.asList("9", "10", "10", "8", "9"), texts(table, ANN));
        assertEquals("no exam yet: no final",
                     Arrays.asList("7", "8", "8", "", ""), texts(table, BOB));
        assertTrue(table.cell(ANN, exam.key()).byHand);
        assertFalse(table.cell(ANN, year.key()).byHand);
    }

    @Test
    public void everySemester_isThoseWithClasses_notTheEmptyOneTheGroupMovedOnTo() {
        semester(1, "9", "7");
        semester(2, "10", "8");
        semester(3, "", "");
        withClasses = Arrays.asList(1, 2);
        FinalColumn year = column(null, "Year", FinalColumn.KIND_AVG, FinalColumn.ALL_SEMESTERS,
                                  null);

        assertEquals("10", build().cell(ANN, year.key()).text);
    }

    @Test
    public void aYearOfItsSemesters_waitsForTheOneYetToCome() {
        semester(1, "9", "7");
        FinalColumn year = column(null, "Year", FinalColumn.KIND_AVG, "S1,S2", null);
        assertEquals("", build().cell(ANN, year.key()).text);

        semester(2, "10", "8");
        semester(3, "2", "2");
        assertEquals("not of semester 3", "10", build().cell(ANN, year.key()).text);
    }

    @Test
    public void university_totalOfPointsAndExam_thenTheGradeByScale() {
        semester(1, "52", "40");
        FinalColumn exam = column(1, "Exam", FinalColumn.KIND_HAND, null, null);
        FinalColumn total = column(1, "Total", FinalColumn.KIND_SUM,
                                   FinalColumn.semesterKey(1) + "," + exam.key(), null);
        column(1, "Grade", FinalColumn.KIND_SCALE, total.key(), SCALE);
        byHand(ANN, exam.key(), "38");
        byHand(BOB, exam.key(), "15");

        FinalGrades.Table table = build();

        assertEquals(Arrays.asList("52", "38", "90", "A"), texts(table, ANN));
        assertEquals(Arrays.asList("40", "15", "55", "FX"), texts(table, BOB));
    }

    @Test
    public void aGradeSetByHand_standsInPlaceOfTheCalculated_andIsWhatTheNextColumnsUse() {
        semester(1, "52", "40");
        FinalColumn grade = column(1, "Grade", FinalColumn.KIND_SCALE,
                                   FinalColumn.semesterKey(1), "60|pass\n|fail");
        byHand(ANN, FinalColumn.semesterKey(1), "61");
        byHand(BOB, grade.key(), "pass");

        FinalGrades.Table table = build();

        assertEquals(Arrays.asList("61", "pass"), texts(table, ANN));
        assertEquals("52", table.cell(ANN, FinalColumn.semesterKey(1)).calculated);
        assertEquals(Arrays.asList("40", "pass"), texts(table, BOB));
        assertEquals("fail", table.cell(BOB, grade.key()).calculated);
        assertTrue(table.cell(BOB, grade.key()).byHand);
    }

    @Test
    public void columnsOfASemester_standAfterIt_thoseOfTheCourseLast() {
        semester(1, "5", "5");
        semester(2, "5", "5");
        FinalColumn year = column(null, "Year", FinalColumn.KIND_AVG, FinalColumn.ALL_SEMESTERS,
                                  null);
        FinalColumn exam1 = column(1, "Exam", FinalColumn.KIND_HAND, null, null);

        List<String> keys = new ArrayList<String>();
        for (FinalGrades.Column column : build().columns) keys.add(column.key);

        assertEquals(Arrays.asList("S1", exam1.key(), "S2", year.key()), keys);
    }

    @Test
    public void aSumOfTextOrOfAnEmptyCell_isEmpty_andAColumnOfItself_too() {
        semester(1, "5", "");
        FinalColumn exam = column(null, "Exam", FinalColumn.KIND_HAND, null, null);
        FinalColumn sum = column(null, "Sum", FinalColumn.KIND_SUM, "S1," + exam.key(), null);
        FinalColumn loop = column(null, "Loop", FinalColumn.KIND_SUM, "S1,C" + nextId, null);
        loop.setSources("S1," + loop.key());
        byHand(ANN, exam.key(), "absent");
        byHand(BOB, exam.key(), "4");

        FinalGrades.Table table = build();

        assertEquals("", table.cell(ANN, sum.key()).text);
        assertEquals("", table.cell(BOB, sum.key()).text);
        assertEquals("", table.cell(ANN, loop.key()).text);
    }

    @Test
    public void aSum_keepsOneDecimalOfHalves() {
        semester(1, "5", "5");
        FinalColumn exam = column(null, "Exam", FinalColumn.KIND_HAND, null, null);
        FinalColumn sum = column(null, "Sum", FinalColumn.KIND_SUM, "S1," + exam.key(), null);
        byHand(ANN, exam.key(), "4,5");

        assertEquals("9.5", build().cell(ANN, sum.key()).text);
    }
}
