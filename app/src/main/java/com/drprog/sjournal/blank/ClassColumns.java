package com.drprog.sjournal.blank;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.preferences.AbsenceSymbols;
import com.drprog.sjournal.db.TableClasses;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.preferences.PrefsManager;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A column for each class with the students' marks, and the absences under them. */
class ClassColumns implements BlankColumns {
    private final List<StudyClass> classList;
    private final Map<String, StudyMark> markMap = new HashMap<String, StudyMark>();
    private final boolean hasMarks;

    ClassColumns(List<StudyClass> classList, List<StudyMark> markList) {
        this.classList = classList;
        hasMarks = markList != null;
        if (markList != null) {
            for (StudyMark mark : markList) {
                // Keep the first one, as the lookup by list did
                String key = markKey(mark.getStudentId(), mark.getClassId());
                if (!markMap.containsKey(key)) markMap.put(key, mark);
            }
        }
    }

    private static String markKey(long studentId, long classId) {
        return studentId + ":" + classId;
    }

    private StudyMark findMark(long studentId, long classId) {
        StudyMark mark = markMap.get(markKey(studentId, classId));
        if (mark != null) return mark;
        return new StudyMark(studentId, classId, StudyMark.TYPE_NO_MARK);
    }

    /**
     * The date as the phone writes it, with two digits of the year: "01.09.2026", as in Polish or
     * Turkish, doesn't fit a column.
     */
    static String formatDate(Context context, String dateToFormat) {
        String finalDateTime = "";
        if (dateToFormat != null) {
            try {
                Date date = TableClasses.dateFormat.parse(dateToFormat);
                DateFormat format = android.text.format.DateFormat.getDateFormat(context);
                if (format instanceof SimpleDateFormat) {
                    SimpleDateFormat simple = (SimpleDateFormat) format;
                    simple.applyPattern(simple.toPattern().replaceAll("y+", "yy"));
                }
                finalDateTime = format.format(date);
            } catch (ParseException e) {
                e.printStackTrace();
            }

        }
        return finalDateTime;
    }

    @Override
    public boolean hasAbsentRow() {
        return classList != null && !classList.isEmpty();
    }

    @Override
    public boolean offersStudentAddRow() {
        return !hasAbsentRow();
    }

    @Override
    public void drawHeaders(Blank blank, LinearLayout headerRow) {
        Context context = blank.getContext();
        //Add classViews
        BlankTagHandler tagHandler;
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_TOP);
        Integer iPref = Integer.valueOf(blank.getPrefs()
                                                .getString(PrefsManager.PREFS_BLANK_CLASS_STYLE,
                                                           "0"));
        String str;
        if ((classList != null) && (!classList.isEmpty())) {
            for (StudyClass studyClass : classList) {
                TextView classView = new TextView(context);
                switch (iPref) {
                    case 0:
                        str = studyClass.getAbbr() != null ? studyClass.getAbbr() : "";
                        if (!str.isEmpty()) str += "\n";
                        str += formatDate(context, studyClass.getDate());
                        break;
                    case 1:
                        str = studyClass.getAbbr();
                        // A class with no short title: the date, not an empty header
                        if (str == null || str.isEmpty()) {
                            str = formatDate(context, studyClass.getDate());
                        }
                        break;
                    case 2:
                        str = formatDate(context, studyClass.getDate());
                        break;
                    default:
                        str = "err";
                }

                classView.setText(str);
                dims.setStyle(classView);
                if (studyClass.getRowColor() != null) {
                    blank.setClickableView(classView, studyClass.getRowColor());
                } else {
                    blank.setClickableView(classView, dims.getBgColor());
                }
                if (studyClass.getTextColor() != null) {
                    classView.setTextColor(studyClass.getTextColor());
                }

                //Add tagHandler
                tagHandler =
                        new BlankTagHandler(BlankTagHandler.CeilType.CLASS, R.id.blank_class_top);
                tagHandler.setClassId(studyClass.getId());
                tagHandler.setTextView(classView);
                classView.setTag(tagHandler);
                headerRow.addView(classView);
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
        tagHandler =
                new BlankTagHandler(BlankTagHandler.CeilType.ADD_COL_CEIL, R.id.blank_add_column);
        tagHandler.setTextView(addColView);
        addColView.setTag(tagHandler);
        headerRow.addView(addColView);
        //TODO: Add Absent Col
        //TODO: Add averageMark Col
    }

    @Override
    public void drawRows(Blank blank, List<Student> studentList, LinearLayout body) {
        Context context = blank.getContext();
        int[] absentInClass = new int[classList.size()];
        Arrays.fill(absentInClass, 0);
        //Add markView
        BlankTagHandler tagHandler;
        Dimensions dims = blank.findDimensions(Blank.KEY_CLASS_BODY);
        Dimensions dims1 = blank.findDimensions(Blank.KEY_ADD_COL);
        AbsenceSymbols absences = AbsenceSymbols.of(context);
        Integer iPref = Integer.valueOf(blank.getPrefs()
                                                .getString(PrefsManager.PREFS_BLANK_SYMBOL_FORMAT,
                                                           "0"));
        if ((studentList != null) && (!studentList.isEmpty()) && (classList != null) &&
                (!classList.isEmpty())) {
            StudyClass studyClass;
            for (Student student : studentList) {
                //Add layoutRight
                LinearLayout layoutRight = blank.addRow(body);

                for (int num = 0; num < classList.size(); num++) {
                    studyClass = classList.get(num);
                    //Add markView
                    TextView markView = new TextView(context);
                    dims.setStyle(markView);
                    tagHandler = new BlankTagHandler();
                    tagHandler.setStudentId(student.getId());
                    tagHandler.setClassId(studyClass.getId());
                    if (studyClass.getRowColor() != null) {
                        blank.setClickableView(markView, studyClass.getRowColor());
                    } else {
                        blank.setClickableView(markView, dims.getBgColor());
                    }
                    if (studyClass.getTextColor() != null) {
                        markView.setTextColor(studyClass.getTextColor());
                    }
                    //Add tagHandler and setText
                    if (hasMarks) {
                        StudyMark mark = findMark(student.getId(), studyClass.getId());
                        switch (mark.getType()) {
                            case StudyMark.TYPE_NO_MARK:
                                tagHandler.setCeilType(BlankTagHandler.CeilType.NO_MARK);
                                break;
                            case StudyMark.TYPE_MARK:
                                tagHandler.setCeilType(BlankTagHandler.CeilType.MARK);
                                markView.setText(mark.toString());
                                break;
                            case StudyMark.TYPE_ABSENT:
                                absentInClass[num] += 1;
                                tagHandler.setCeilType(BlankTagHandler.CeilType.ABSENT);
                                markView.setText(absences.shownFor(mark));
                                break;
                            case StudyMark.TYPE_SYMBOL:
                                tagHandler.setCeilType(BlankTagHandler.CeilType.SYMBOL);
                                Blank.setTextByPrefs(markView, dims.getViewWidth(), iPref,
                                                     mark.toString());
                                break;
                        }
                    }
                    tagHandler.setTextView(markView);
                    tagHandler.setViewId(R.id.blank_class_body);
                    markView.setTag(tagHandler);
                    layoutRight.addView(markView);

                }
                //Add ClassAddView
                TextView addClassViewBody = new TextView(context);
                dims1.setStyle(addClassViewBody);
                //Add tagHandler
                tagHandler =
                        new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_add_column);
                blank.setClickListener(addClassViewBody);
                tagHandler.setTextView(addClassViewBody);
                addClassViewBody.setTag(tagHandler);
                layoutRight.addView(addClassViewBody);
            }

//Add Absent Row
            dims = blank.findDimensions(Blank.KEY_ABSENT_CEIL);
            //Add layoutRight
            LinearLayout layoutRight = blank.addRow(body);

            for (int num = 0; num < classList.size(); num++) {
                studyClass = classList.get(num);
                //Add markView
                TextView markView = new TextView(context);
                dims.setStyle(markView);
                tagHandler = new BlankTagHandler();
                tagHandler.setViewId(R.id.blank_absent_row);
                tagHandler.setCeilType(BlankTagHandler.CeilType.ABSENT_ROW_CEIL);
                tagHandler.setClassId(studyClass.getId());
                tagHandler.setStudentId(-1L);
                markView.setText(String.valueOf(absentInClass[num]));
                tagHandler.setTextView(markView);
                markView.setTag(tagHandler);
                layoutRight.addView(markView);
            }
            //Add ClassAddView
            TextView addClassViewBody = new TextView(context);
            dims1.setStyle(addClassViewBody);
            if (dims.getTextSize() != null) addClassViewBody.setTextSize(dims.getTextSize());
            //Add tagHandler
            tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_add_column);
            blank.setClickListener(addClassViewBody);
            tagHandler.setTextView(addClassViewBody);
            addClassViewBody.setTag(tagHandler);
            layoutRight.addView(addClassViewBody);
        }
    }
}
