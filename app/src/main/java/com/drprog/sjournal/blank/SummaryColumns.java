package com.drprog.sjournal.blank;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.preferences.PrefsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A column for each summary entry with the students' results, then their sum and average, and
 * the final grade of the semester: calculated from them (italic) or set by hand (bold).
 */
class SummaryColumns implements BlankColumns {
    private final List<SummaryEntry> summaryEntryList;
    private final List<BlankTagHandler> tagHandlerList;

    private final int semester;
    private final Map<Long, FinalGrades.Cell> finals;
    private int finalWidth;

    SummaryColumns(List<SummaryEntry> summaryEntryList, List<BlankTagHandler> tagHandlerList,
            int semester, Map<Long, FinalGrades.Cell> finals) {
        this.summaryEntryList = summaryEntryList;
        this.tagHandlerList = tagHandlerList;
        this.semester = semester;
        this.finals = finals;
    }

    private BlankTagHandler findSumTag(long studentId, long entryId) {
        return findSumTag(tagHandlerList, studentId, entryId);
    }

    /** The cell of a student in a column; an empty one if there is none. */
    static BlankTagHandler findSumTag(List<BlankTagHandler> tagHandlerList, long studentId,
            long entryId) {
        if (tagHandlerList == null) return null;
        for (BlankTagHandler tagHandler : tagHandlerList) {
            if ((tagHandler.getStudentId() == studentId) && (tagHandler.getClassId() == entryId)) {
                return tagHandler;
            }
        }
        // A student added after the blank was loaded
        return new BlankTagHandler(BlankTagHandler.CeilType.NO_MARK, entryId, studentId, "");
    }

    /**
     * A student's result: the points of the columns counted in it, and how many cells had
     * points, for the average. A cell without points counts in neither.
     *
     * @return {result, cells counted}
     */
    static int[] resultOf(long studentId, List<SummaryEntry> entries,
            List<BlankTagHandler> tagHandlerList) {
        int result = 0;
        int counted = 0;
        for (SummaryEntry entry : entries) {
            Integer points = findSumTag(tagHandlerList, studentId, entry.getId()).getValue();
            if (entry.isCountedInResult() && points != null) {
                result += points;
                counted++;
            }
        }
        return new int[]{result, counted};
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
        //Add entriesViews
        BlankTagHandler tagHandler;
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_TOP);
        if ((summaryEntryList != null) && (!summaryEntryList.isEmpty())) {
            for (SummaryEntry entry : summaryEntryList) {
                TextView entryView = new TextView(context);
                entryView.setText(entry.toString());
                dims.setStyle(entryView);
                if (entry.getRowColor() != null) {
                    blank.setClickableView(entryView, entry.getRowColor());
                } else {
                    blank.setClickableView(entryView, dims.getBgColor());
                }
                if (entry.getTextColor() != null) {
                    entryView.setTextColor(entry.getTextColor());
                }

                //Add tagHandler
                tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.SUM_ENTRY,
                                                 R.id.blank_class_top);
                tagHandler.setClassId(entry.getId());
                tagHandler.setTextView(entryView);
                entryView.setTag(tagHandler);
                headerRow.addView(entryView);
            }
        }
//Add addColumnView
        TextView addColView = new TextView(context);
        addColView.setText(context.getString(R.string.symbol_col_add));
        //TODO: Set Image to AddColumnView
        Dimensions dimsAddCol = blank.findDimensions(Blank.KEY_ADD_COL);
        dimsAddCol.setStyle(addColView);
        if (dims.getTextSize() != null) addColView.setTextSize(dims.getTextSize());
        blank.setClickableView(addColView, dims.getBgColor());
        //Add tagHandler
        tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.ADD_COL_CEIL_SUM,
                                         R.id.blank_add_column);
        tagHandler.setTextView(addColView);
        addColView.setTag(tagHandler);
        headerRow.addView(addColView);
//Add resultView
        TextView resultView = new TextView(context);
        resultView.setText(context.getString(R.string.result));
        dims.setStyle(resultView);
        if (dims.getTextSize() != null) resultView.setTextSize(dims.getTextSize());
        blank.setClickableView(resultView, dims.getBgColor());
        //Add tagHandler
        tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.SUM_RESULT, -1); //!!!
        tagHandler.setTextView(resultView);
        resultView.setTag(tagHandler);
        headerRow.addView(resultView);
//Add avgResultView
        boolean isPref = blank.getPrefs()
                .getBoolean(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, true);
        if (isPref) {
            TextView avgResultView = new TextView(context);
            avgResultView.setText(context.getString(R.string.result_avg));
            dims.setStyle(avgResultView);
            if (dims.getTextSize() != null) avgResultView.setTextSize(dims.getTextSize());
            blank.setClickableView(avgResultView, dims.getBgColor());
            //Add tagHandler
            tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.SUM_RESULT, -1); //!!!
            tagHandler.setTextView(avgResultView);
            avgResultView.setTag(tagHandler);
            headerRow.addView(avgResultView);
        }
        if (finals != null) {
            String title = context.getString(R.string.final_grade);
            List<String> texts = new ArrayList<String>();
            for (FinalGrades.Cell cell : finals.values()) texts.add(cell.text);
            finalWidth = FinalTableColumns.columnWidth(blank, title, texts);
            headerRow.addView(FinalTableColumns.headerCell(
                    blank, title, FinalColumn.semesterKey(semester), finalWidth));
        }
    }

    @Override
    public void drawRows(Blank blank, List<Student> studentList, LinearLayout body) {
        Context context = blank.getContext();
        int resultMark;
        int markNum;
        //Add sumView
        BlankTagHandler tagHandler;
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_BODY);
        Dimensions dims1 = blank.findDimensions(Blank.KEY_ADD_COL);
        boolean isAvgPref = blank.getPrefs()
                .getBoolean(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, true);
        if ((studentList != null) && (!studentList.isEmpty()) && (summaryEntryList != null) &&
                (!summaryEntryList.isEmpty())) {
            for (Student student : studentList) {
                //Add layoutRight
                LinearLayout layoutRight = blank.addRow(body);

                int[] totals = resultOf(student.getId(), summaryEntryList, tagHandlerList);
                resultMark = totals[0];
                markNum = totals[1];

                for (SummaryEntry entry : summaryEntryList) {
                    //Add markView
                    TextView markView = new TextView(context);
                    dims.setStyle(markView);
                    if (entry.getRowColor() != null) {
                        markView.setBackgroundColor(entry.getRowColor());
                    }
                    if (entry.getTextColor() != null) {
                        markView.setTextColor(entry.getTextColor());
                    }
                    //Add tagHandler and setText
                    tagHandler = findSumTag(student.getId(), entry.getId());
                    markView.setText(tagHandler.toString());
                    tagHandler.setTextView(markView);
                    blank.setClickListener(markView);
                    markView.setTag(tagHandler);
                    layoutRight.addView(markView);
                }
                //Add EntryAddView
                TextView addEntryViewBody = new TextView(context);
                dims1.setStyle(addEntryViewBody);
                //Add tagHandler
                tagHandler =
                        new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_add_column);
                blank.setClickListener(addEntryViewBody);
                tagHandler.setTextView(addEntryViewBody);
                addEntryViewBody.setTag(tagHandler);
                layoutRight.addView(addEntryViewBody);

                //Add ResultView
                TextView addResultViewBody = new TextView(context);
                dims.setStyle(addResultViewBody);
                addResultViewBody.setText(String.valueOf(resultMark));
                //Add tagHandler
                tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.NONE, -1);
                //TODO: Add id
                tagHandler.setTextView(addResultViewBody);
                addResultViewBody.setTag(tagHandler);
                layoutRight.addView(addResultViewBody);
                //Add avgResultView
                if (isAvgPref){
                    TextView addAvgResultViewBody = new TextView(context);
                    dims.setStyle(addAvgResultViewBody);
                    addAvgResultViewBody.setText(
                            markNum > 0 ? String.format("%.1f", (float) resultMark / markNum)
                                    : "");
                    //Add tagHandler
                    tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.NONE, -1);
                    //TODO: Add id
                    tagHandler.setTextView(addAvgResultViewBody);
                    addAvgResultViewBody.setTag(tagHandler);
                    layoutRight.addView(addAvgResultViewBody);
                }
                FinalGrades.Cell finalCell = finals != null ? finals.get(student.getId()) : null;
                if (finalCell != null) {
                    layoutRight.addView(FinalTableColumns.gradeCell(
                            blank, finalCell, student.getId(),
                            FinalColumn.semesterKey(semester), finalWidth));
                }
            }

        }
    }
}
