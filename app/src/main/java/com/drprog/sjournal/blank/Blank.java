package com.drprog.sjournal.blank;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.db.prefs.DimensionsContainer;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.R;
import com.drprog.sjournal.syncscroll.ScrollManager;
import com.drprog.sjournal.syncscroll.SyncedHorizontalScrollView;
import com.drprog.sjournal.utils.RunUtils;

import java.util.List;

/**
 * Builds the views of a blank: the topic, the header row, the student names, and the columns
 * right of them ({@link BlankColumns}). A click on a cell is passed to the blank's layout with
 * the cell's {@link BlankTagHandler} as its tag.
 * <p>
 * Created by Romka on 01.02.14.
 */
public class Blank {
    public static final int KEY_TOPIC_TEXT = 1;
    public static final int KEY_NUM_TOP = 2;
    public static final int KEY_NUM_LEFT = 3;
    public static final int KEY_NAME_TOP = 4;
    public static final int KEY_NAME_LEFT = 5;
    public static final int KEY_CLASS_TOP = 6;
    public static final int KEY_CLASS_BODY = 7;
    public static final int KEY_ADD_COL = 8;
    public static final int KEY_TABLE = 10;
    public static final int KEY_BLANK = 11;
    public static final int KEY_ABSENT_CEIL = 12;

    private Integer bgColor_Blank;
    private Integer bgColor_Table;
    /** The width of the number column in this drawing, or null to wrap its content. */
    private Integer numWidth;
    /** The ★ of the leader, relative to the name. */
    static final float LEADER_MARK_SIZE = 0.8f;

    private final LinearLayout.MarginLayoutParams layoutParams_MP_WC =
            new LinearLayout.MarginLayoutParams(LinearLayout.MarginLayoutParams.MATCH_PARENT,
                                                LinearLayout.MarginLayoutParams.WRAP_CONTENT);
    private final LinearLayout.MarginLayoutParams layoutParams_WC_WC =
            new LinearLayout.MarginLayoutParams(LinearLayout.MarginLayoutParams.WRAP_CONTENT,
                                                LinearLayout.MarginLayoutParams.WRAP_CONTENT);
    private final LinearLayout.MarginLayoutParams layoutParams_WC_MP =
            new LinearLayout.MarginLayoutParams(LinearLayout.MarginLayoutParams.WRAP_CONTENT,
                                                LinearLayout.MarginLayoutParams.MATCH_PARENT);
    private LinearLayout blankLayout;
    private final View.OnClickListener generalClickListener = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            if (blankLayout != null) {
                blankLayout.setTag(v.getTag());
                blankLayout.performClick();
            }
        }
    };
    private final View.OnLongClickListener generalLongClickListener = new View.OnLongClickListener() {
        @Override
        public boolean onLongClick(View v) {
            if (blankLayout != null) {
                blankLayout.setTag(v.getTag());
                blankLayout.performLongClick();
            }
            return true;
        }
    };
    //Layout
    private LinearLayout topScrollLayout;
    private LinearLayout bodyLeftLayout;
    private LinearLayout bodyRightLayout;

    private final int nameTopTextResId;
    private final DimensionsContainer dimensionsContainer;
    private final Context mainContext;

    public Blank(Context mainContext, int nameTopTextResId) {
        this.mainContext = mainContext;
        this.nameTopTextResId = nameTopTextResId;

        // The style profile comes with the data, see BlankData
        dimensionsContainer = new DimensionsContainer(mainContext);
    }

    public static void setTextByPrefs(TextView markView, Integer viewWidth, Integer iPref,
            String str) {
        switch (iPref) {
            case 0:
                markView.setEllipsize(TextUtils.TruncateAt.END);
                break;
            case 1:
                if (viewWidth != null) RunUtils.placeSingleLineText(markView, str, viewWidth, 6);
                break;
            case 2:
                //TODO: Implement: Full Text (Increase Column Width)
                break;
            default:
                str = "err";
        }
        markView.setText(str);
    }

    public void setDimensionsList(List<Dimensions> dimensionsList) {
        dimensionsContainer.setDimensionsList(dimensionsList);
    }

    /**
     * Builds the views of a blank.
     *
     * @return a new layout with the views; its click listeners get the clicks on the cells
     */
    //TODO: Reuse Views.
    LinearLayout draw(String topText, List<Student> studentList, Long leaderId,
            BlankColumns columns) {
        blankLayout = new LinearLayout(mainContext);
        initBaseColors();
        initBlankLayout();
        numWidth = numColumnWidth(studentList == null ? 0 : studentList.size());
        initBaseLayout(topText);
        columns.drawHeaders(this, topScrollLayout);
        drawStudentViews(studentList, leaderId, columns.hasAbsentRow(),
                         columns.offersStudentAddRow());
        columns.drawRows(this, studentList, bodyRightLayout);
        return blankLayout;
    }

    /**
     * The number column is as wide as its style sets, and wider if its header or its biggest
     * number would not fit: the marks' text size is copied to it, and a bigger one must not cut
     * the numbers down to "…".
     *
     * @return the width in pixels, or null if the style lets the column wrap its content
     */
    private Integer numColumnWidth(int rowCount) {
        Dimensions dimsTop = dimensionsContainer.findDimensions(KEY_NUM_TOP);
        Dimensions dimsLeft = dimensionsContainer.findDimensions(KEY_NUM_LEFT);
        if (dimsTop.getViewWidth() == null && dimsLeft.getViewWidth() == null) return null;
        int width = Math.max(dimsTop.getViewWidth() == null ? 0 : dimsTop.getViewWidth(),
                             dimsLeft.getViewWidth() == null ? 0 : dimsLeft.getViewWidth());
        width = Math.max(width, neededWidth(dimsTop, mainContext.getString(R.string.symbol_num)));
        return Math.max(width, neededWidth(dimsLeft, String.valueOf(Math.max(rowCount, 1))));
    }

    /**
     * The leader's name: bold on top of the name style (italic kept), and a ★ that leaves the
     * row as high as the others. The font has no ★, so it comes from a fallback font, which is
     * taller and bigger: drawn smaller, and without the fallback font's line height.
     */
    private static void showAsLeader(TextView nameBody, String name) {
        Typeface typeface = nameBody.getTypeface();
        boolean italic = typeface != null && typeface.isItalic();
        nameBody.setTypeface(typeface, italic ? Typeface.BOLD_ITALIC : Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            nameBody.setFallbackLineSpacing(false);
        }
        SpannableString text = new SpannableString(name);
        int mark = name.lastIndexOf(StudentNameFormat.LEADER_MARK);
        if (mark >= 0) {
            text.setSpan(new RelativeSizeSpan(LEADER_MARK_SIZE), mark,
                         mark + StudentNameFormat.LEADER_MARK.length(),
                         Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        nameBody.setText(text);
    }

    /** The width a cell of this style needs to show the text in full. */
    private int neededWidth(Dimensions dims, String text) {
        return neededWidth(dims, text, null);
    }

    /** The same, with the text in this Typeface style instead of the style's own. */
    int neededWidth(Dimensions dims, String text, Integer typefaceStyle) {
        TextView probe = new TextView(mainContext);
        dims.setStyle(probe);
        if (typefaceStyle != null) probe.setTypeface(null, typefaceStyle);
        return (int) Math.ceil(probe.getPaint().measureText(text))
                + probe.getTotalPaddingLeft() + probe.getTotalPaddingRight();
    }

    //============================= For the columns ================================================

    Context getContext() {
        return mainContext;
    }

    SharedPreferences getPrefs() {
        return PrefsManager.getInstance(mainContext).getPrefs();
    }

    Dimensions findDimensions(int key) {
        return dimensionsContainer.findDimensions(key);
    }

    /** A new row of cells in {@code parent}. */
    LinearLayout addRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(mainContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(layoutParams_WC_WC);
        parent.addView(row);
        return row;
    }

    /** Passes clicks on the view to the blank, and shows them with a pressed state. */
    void setClickableView(View view, Integer bgColor) {
        if (bgColor != null) {
            StateListDrawable states = new StateListDrawable();
            states.addState(new int[]{android.R.attr.state_pressed},
                            mainContext.getResources()
                                    .getDrawable(R.drawable.btn_choice_bg_pressed)
            );

            GradientDrawable gd_normal = new GradientDrawable();
            gd_normal.setColor(bgColor);
            states.addState(new int[]{}, gd_normal);

            view.setBackground(states);
        }
        view.setClickable(true);
        view.setOnClickListener(generalClickListener);
        view.setOnLongClickListener(generalLongClickListener);
    }

    /** Passes clicks, but not long clicks, on the view to the blank. */
    void setClickListener(View view) {
        view.setClickable(true);
        view.setOnClickListener(generalClickListener);
    }

    //============================= Frame ==========================================================

    private void initBaseColors() {
        bgColor_Blank = dimensionsContainer.findDimensions(KEY_BLANK).getBgColor();
        if (bgColor_Blank == null) bgColor_Blank = Color.DKGRAY;
        bgColor_Table = dimensionsContainer.findDimensions(KEY_TABLE).getBgColor();
        if (bgColor_Table == null) bgColor_Table = Color.BLACK;
    }

    private void initBlankLayout() {
        blankLayout.removeAllViews();
        blankLayout.clearDisappearingChildren(); // Clear animation.
        blankLayout.setOrientation(LinearLayout.VERTICAL);
        blankLayout.setBackgroundColor(bgColor_Blank);
    }

    private void initBaseLayout(String topText) {
        //Add the Topic text
        if (topText != null) {
            TextView topicText = new TextView(mainContext);
            topicText.setText(topText);
            dimensionsContainer.setViewStyle(KEY_TOPIC_TEXT, topicText);
            topicText.setTag(new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_topic));
            setClickListener(topicText);
            blankLayout.addView(topicText);
        }
//Add topLayout
        LinearLayout topLayout = new LinearLayout(mainContext);
        topLayout.setOrientation(LinearLayout.HORIZONTAL);
        topLayout.setLayoutParams(layoutParams_WC_WC);
        topLayout.setBackgroundColor(bgColor_Table);
        blankLayout.addView(topLayout);
//Add numTop
        TextView numTop = new TextView(mainContext);
        numTop.setText(R.string.symbol_num);
        dimensionsContainer.setViewStyle(KEY_NUM_TOP, numTop);
        if (numWidth != null) numTop.setWidth(numWidth);
        numTop.setTag(new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_num_top));
        setClickListener(numTop);
        topLayout.addView(numTop);
//Add nameTop
        TextView nameTop = new TextView(mainContext);
        nameTop.setText(nameTopTextResId);
        dimensionsContainer.setViewStyle(KEY_NAME_TOP, nameTop);
        nameTop.setTag(new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_name_top));
        setClickListener(nameTop);
        topLayout.addView(nameTop);

//Add topHScrollView
        SyncedHorizontalScrollView topHScrollView = new SyncedHorizontalScrollView(mainContext);
        topHScrollView.setLayoutParams(layoutParams_WC_MP);
        topHScrollView.setHorizontalScrollBarEnabled(false);
        if (dimensionsContainer.findDimensions(KEY_NAME_TOP).getBgColor() !=
                null) //OverScrollColor
        {
            topHScrollView.setBackgroundColor(
                    dimensionsContainer.findDimensions(KEY_NAME_TOP).getBgColor());
        }
        topLayout.addView(topHScrollView);

//Add topScrollLayout
        topScrollLayout = new LinearLayout(mainContext);
        topScrollLayout.setBackgroundColor(bgColor_Table);
        topHScrollView.addView(topScrollLayout);

//Add bodyScrollView
        ScrollView bodyScrollView = new ScrollView(mainContext);
        bodyScrollView.setLayoutParams(layoutParams_MP_WC);
        bodyScrollView.setVerticalScrollBarEnabled(false);
        blankLayout.addView(bodyScrollView);
//Add bodyLayout
        LinearLayout bodyLayout = new LinearLayout(mainContext);
        bodyLayout.setOrientation(LinearLayout.HORIZONTAL);
        bodyLayout.setLayoutParams(layoutParams_WC_WC);
        bodyScrollView.addView(bodyLayout);

//Add bodyLeftLayout
        bodyLeftLayout = new LinearLayout(mainContext);
        bodyLeftLayout.setOrientation(LinearLayout.VERTICAL);
        bodyLeftLayout.setLayoutParams(layoutParams_WC_WC);
        bodyLeftLayout.setBackgroundColor(bgColor_Table);
        bodyLayout.addView(bodyLeftLayout);

//Add bodyHScrollView
        SyncedHorizontalScrollView bodyHScrollView = new SyncedHorizontalScrollView(mainContext);
        bodyHScrollView.setLayoutParams(layoutParams_WC_WC);
        bodyHScrollView.setHorizontalScrollBarEnabled(false);
        if (dimensionsContainer.findDimensions(KEY_NAME_LEFT).getBgColor() !=
                null)//OverScrollColor
        {
            bodyHScrollView.setBackgroundColor(
                    dimensionsContainer.findDimensions(KEY_NAME_LEFT).getBgColor());
        }
        bodyLayout.addView(bodyHScrollView);

//Add bodyRightLayout
        bodyRightLayout = new LinearLayout(mainContext);
        bodyRightLayout.setOrientation(LinearLayout.VERTICAL);
        bodyRightLayout.setBackgroundColor(bgColor_Table);
        bodyHScrollView.addView(bodyRightLayout);

//Add Scroll Listeners
        ScrollManager scrollManager = new ScrollManager();
        scrollManager.addScrollClient(topHScrollView);
        scrollManager.addScrollClient(bodyHScrollView);
    }

    //============================= Students =======================================================

    private void drawStudentViews(List<Student> studentList, Long leaderId, boolean hasAbsentRow,
                                  boolean offersAddRow) {
        //Add number and Students names
        Dimensions dimsNum = dimensionsContainer.findDimensions(KEY_NUM_LEFT);
        Dimensions dimsName = dimensionsContainer.findDimensions(KEY_NAME_LEFT);
        int nameFormat = Integer.valueOf(getPrefs()
                                                 .getString(PrefsManager.PREFS_BLANK_NAME_FORMAT,
                                                            "0"));
        boolean withNumber = getPrefs().getBoolean(PrefsManager.PREFS_BLANK_STUDENT_ID, false);
        BlankTagHandler tagHandler;
        if ((studentList != null) && (!studentList.isEmpty())) {
            for (int i = 0; i < studentList.size(); i++) {
                //Add LayoutLeft
                LinearLayout layoutLeft = addRow(bodyLeftLayout);
                //Add numBody
                TextView numBody = new TextView(mainContext);
                numBody.setText(String.valueOf(i + 1));
                dimsNum.setStyle(numBody);
                if (numWidth != null) numBody.setWidth(numWidth);
                numBody.setTag(
                        new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_num_body));
                setClickListener(numBody);
                layoutLeft.addView(numBody);
                //Add nameBody
                TextView nameBody = new TextView(mainContext);
                Student student = studentList.get(i);
                boolean isLeader = leaderId != null && leaderId.equals(student.getId());
                String name = StudentNameFormat.format(student, nameFormat, withNumber, isLeader);
                dimsName.setStyle(nameBody);
                if (isLeader) {
                    showAsLeader(nameBody, name);
                } else {
                    nameBody.setText(name);
                }
                setClickableView(nameBody, dimsName.getBgColor());
                //Add tagHandler
                tagHandler =
                        new BlankTagHandler(BlankTagHandler.CeilType.STUDENT, R.id.blank_name_body);
                tagHandler.setStudentId(studentList.get(i).getId());
                tagHandler.setTextView(nameBody);
                nameBody.setTag(tagHandler);
                layoutLeft.addView(nameBody);

            }
        }
//Add addRowCeil / Absent Row
        boolean hasStudents = studentList != null && !studentList.isEmpty();
        boolean addRow = !hasStudents || offersAddRow;
        if (addRow || hasAbsentRow) {
            //Add LayoutLeft
            LinearLayout layoutLeft = new LinearLayout(mainContext);
            layoutLeft.setOrientation(LinearLayout.HORIZONTAL);
            layoutLeft.setLayoutParams(layoutParams_MP_WC);
            layoutLeft.setGravity(Gravity.RIGHT);
            layoutLeft.setBackgroundColor(bgColor_Table);
            bodyLeftLayout.addView(layoutLeft);
            //Add nameBody
            TextView nameBody = new TextView(mainContext);
            Dimensions dimsAbsent = dimensionsContainer.findDimensions(KEY_ABSENT_CEIL);
            dimsAbsent.setStyle(nameBody);
            nameBody.setGravity(Gravity.CENTER);
            int width = 0;
            if (dimsName.getViewWidth() != null) width += dimsName.getViewWidth();
            if (numWidth != null) width += numWidth;
            if (width != 0) {
                width += dimsNum.getMarginsLeft() + dimsNum.getMarginsRight();
                nameBody.setWidth(width);
            }
            if (addRow) {
                nameBody.setText(R.string.symbol_row_add);
                tagHandler = new BlankTagHandler(BlankTagHandler.CeilType.ADD_ROW_CEIL,
                                                 R.id.blank_absent_row);
                setClickableView(nameBody, dimsAbsent.getBgColor());
            } else {
                nameBody.setText(R.string.blank_absent_row);
                tagHandler =
                        new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_absent_row);
                setClickListener(nameBody);
            }
            tagHandler.setTextView(nameBody);
            nameBody.setTag(tagHandler);
            layoutLeft.addView(nameBody);
        }

    }

    public interface OnBlankClickListener {
        void onBlankClick(View v);

        void onBlankLongClick(View v);
    }
}
