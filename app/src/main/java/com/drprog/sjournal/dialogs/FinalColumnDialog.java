package com.drprog.sjournal.dialogs;

import android.app.AlertDialog;
import android.app.Fragment;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.FinalColumn;
import com.drprog.sjournal.dialogs.utils.BaseDialogFragment;
import com.drprog.sjournal.utils.Constants;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A column of the final grades table: its name, the semester it stands in, and its value:
 * typed by hand, the sum or the average of other columns, or the grade a scale gives for the
 * number in one column.
 */
public class FinalColumnDialog extends BaseDialogFragment {
    public static final String TAG = "FinalColumnDialog";

    private static final String ARG_COLUMN_ID = "argColumnId";
    private static final String ARG_SEMESTERS = "argSemesters";
    private static final String ARG_SEMESTER = "argSemester";
    private static final String STATE_SOURCES = "stateSources";
    private static final String STATE_SCALE = "stateScale";

    private long groupId;
    private long subjectId;
    /** The column edited, or null for a new one. */
    private FinalColumn column;
    private int[] semesters;

    /** The columns one can be calculated from: keys and what they are called. */
    private final List<String> sourceKeys = new ArrayList<String>();
    private final List<String> sourceTitles = new ArrayList<String>();

    private EditText editTitle;
    private Spinner spinnerSemester;
    private RadioGroup radioKind;
    private TextView labelSources;
    private LinearLayout sourcesLayout;
    private Spinner spinnerSource;
    private View scaleBlock;
    private LinearLayout scaleRows;
    private EditText editOtherwise;

    /**
     * @param columnId  the column to edit, or null for a new one
     * @param semesters the semesters the table shows
     * @param semester  the semester a new column stands in, or null: after all semesters
     */
    public static FinalColumnDialog newInstance(Fragment clickListener, int requestCode,
            long groupId, long subjectId, Long columnId, int[] semesters, Integer semester) {
        FinalColumnDialog dialog = new FinalColumnDialog();
        dialog.setTargetFragment(clickListener, requestCode);
        Bundle args = new Bundle();
        args.putLong(Constants.KEY_GROUP_ID, groupId);
        args.putLong(Constants.KEY_SUBJECT_ID, subjectId);
        if (columnId != null) args.putLong(ARG_COLUMN_ID, columnId);
        args.putIntArray(ARG_SEMESTERS, semesters);
        if (semester != null) args.putInt(ARG_SEMESTER, semester);
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        groupId = args.getLong(Constants.KEY_GROUP_ID);
        subjectId = args.getLong(Constants.KEY_SUBJECT_ID);
        semesters = args.getIntArray(ARG_SEMESTERS);
        if (semesters == null) semesters = new int[0];
        if (args.containsKey(ARG_COLUMN_ID)) {
            column = SQLiteJournalHelper.getWritableInstance(getActivity()).finalColumns
                    .get(args.getLong(ARG_COLUMN_ID));
            // Deleted meanwhile, e.g. the dialog is made again after a restore
            if (column == null) {
                setShowsDialog(false);
                dismissAllowingStateLoss();
            }
        }
    }

    private boolean isClosing() {
        return getArguments().containsKey(ARG_COLUMN_ID) && column == null;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        if (isClosing()) return null;
        getDialog().setTitle(column == null ? R.string.final_column_new
                                     : R.string.dialog_sum_entry_update_title);
        View v = inflater.inflate(R.layout.dialog_final_column, container, false);
        editTitle = (EditText) v.findViewById(R.id.edit_title);
        spinnerSemester = (Spinner) v.findViewById(R.id.spinner_semester);
        radioKind = (RadioGroup) v.findViewById(R.id.radio_kind);
        labelSources = (TextView) v.findViewById(R.id.label_sources);
        sourcesLayout = (LinearLayout) v.findViewById(R.id.sources);
        spinnerSource = (Spinner) v.findViewById(R.id.spinner_source);
        scaleBlock = v.findViewById(R.id.scale_block);
        scaleRows = (LinearLayout) v.findViewById(R.id.scale_rows);
        editOtherwise = (EditText) v.findViewById(R.id.edit_otherwise);

        List<String> places = new ArrayList<String>();
        for (int semester : semesters) {
            places.add(getString(R.string.menu_semester_format, semester));
        }
        places.add(getString(R.string.final_column_after_all));
        spinnerSemester.setAdapter(plainAdapter(places));

        loadSources();
        spinnerSource.setAdapter(plainAdapter(
                sourceTitles.subList(1, sourceTitles.size())));

        List<String> checked;
        String scale;
        if (savedInstanceState != null) {
            checked = savedInstanceState.getStringArrayList(STATE_SOURCES);
            scale = savedInstanceState.getString(STATE_SCALE);
        } else {
            Integer semester = column != null ? column.getSemester()
                    : getArguments().containsKey(ARG_SEMESTER)
                    ? Integer.valueOf(getArguments().getInt(ARG_SEMESTER)) : null;
            spinnerSemester.setSelection(placeOf(semester));
            checked = column != null ? column.sourceKeys() : new ArrayList<String>();
            scale = column != null ? column.getScale() : null;
            if (column != null) editTitle.setText(column.getTitle());
            radioKind.check(radioOf(column != null ? column.getKind() : FinalColumn.KIND_HAND));
        }
        showSources(checked);
        showScale(scale);
        showKind();
        radioKind.setOnCheckedChangeListener((group, checkedId) -> showKind());

        v.findViewById(R.id.button_add_rule).setOnClickListener(b -> addScaleRow("", ""));
        v.findViewById(R.id.button_cancel).setOnClickListener(b -> dismiss());
        v.findViewById(R.id.button_ok).setOnClickListener(b -> save());
        Button delete = (Button) v.findViewById(R.id.button_delete);
        delete.setVisibility(column == null ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(b -> askToDelete());
        return v;
    }

    private ArrayAdapter<String> plainAdapter(List<String> items) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                getActivity(), android.R.layout.simple_spinner_item, new ArrayList<String>(items));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private int placeOf(Integer semester) {
        for (int i = 0; semester != null && i < semesters.length; i++) {
            if (semesters[i] == semester) return i;
        }
        return semesters.length;
    }

    private Integer semesterChosen() {
        int position = spinnerSemester.getSelectedItemPosition();
        return position >= 0 && position < semesters.length ? semesters[position] : null;
    }

    private static int radioOf(int kind) {
        switch (kind) {
            case FinalColumn.KIND_SUM:
                return R.id.radio_sum;
            case FinalColumn.KIND_AVG:
                return R.id.radio_avg;
            case FinalColumn.KIND_SCALE:
                return R.id.radio_scale;
            default:
                return R.id.radio_hand;
        }
    }

    private int kindChosen() {
        int id = radioKind.getCheckedRadioButtonId();
        return id == R.id.radio_sum ? FinalColumn.KIND_SUM
                : id == R.id.radio_avg ? FinalColumn.KIND_AVG
                : id == R.id.radio_scale ? FinalColumn.KIND_SCALE : FinalColumn.KIND_HAND;
    }

    /**
     * Every semester together, each semester, and the other columns; not the column itself nor
     * those calculated from it, which would go round in a circle.
     */
    private void loadSources() {
        sourceKeys.clear();
        sourceTitles.clear();
        sourceKeys.add(FinalColumn.ALL_SEMESTERS);
        sourceTitles.add(getString(R.string.final_every_semester));
        // With the semesters it is calculated from that are yet to come, e.g. the second of a year
        java.util.TreeSet<Integer> sourceSemesters = new java.util.TreeSet<Integer>();
        for (int semester : semesters) sourceSemesters.add(semester);
        if (column != null) {
            for (String source : column.sourceKeys()) {
                Integer semester = FinalColumn.semesterOf(source);
                if (semester != null) sourceSemesters.add(semester);
            }
        }
        for (int semester : sourceSemesters) {
            sourceKeys.add(FinalColumn.semesterKey(semester));
            sourceTitles.add(getString(R.string.menu_semester_format, semester));
        }
        List<FinalColumn> columns = SQLiteJournalHelper.getWritableInstance(getActivity())
                .finalColumns.getColumns(groupId, subjectId);
        Set<String> dependent = new HashSet<String>();
        if (column != null) {
            dependent.add(column.key());
            boolean found = true;
            while (found) {
                found = false;
                for (FinalColumn other : columns) {
                    if (dependent.contains(other.key())) continue;
                    for (String source : other.sourceKeys()) {
                        if (dependent.contains(source)) {
                            dependent.add(other.key());
                            found = true;
                            break;
                        }
                    }
                }
            }
        }
        for (FinalColumn other : columns) {
            if (dependent.contains(other.key())) continue;
            String title = other.getTitle() != null ? other.getTitle() : "";
            sourceKeys.add(other.key());
            sourceTitles.add(other.getSemester() != null && semesters.length > 1
                                     ? getString(R.string.final_column_in_semester, title,
                                                 other.getSemester()) : title);
        }
    }

    /** A check box for each column to add up, and the one column a scale is for. */
    private void showSources(List<String> checked) {
        sourcesLayout.removeAllViews();
        for (int i = 0; i < sourceKeys.size(); i++) {
            CheckBox box = new CheckBox(getActivity());
            box.setText(sourceTitles.get(i));
            box.setMinHeight(dp(48));
            box.setChecked(checked != null && checked.contains(sourceKeys.get(i)));
            box.setTag(sourceKeys.get(i));
            sourcesLayout.addView(box);
        }
        for (int i = 1; checked != null && i < sourceKeys.size(); i++) {
            if (checked.contains(sourceKeys.get(i))) {
                spinnerSource.setSelection(i - 1);
                break;
            }
        }
    }

    private void showScale(String scale) {
        scaleRows.removeAllViews();
        editOtherwise.setText("");
        if (scale == null) return;
        for (String line : scale.split("\n")) {
            int bar = line.indexOf('|');
            if (bar < 0) continue;
            String from = line.substring(0, bar).trim();
            String grade = line.substring(bar + 1).trim();
            if (from.isEmpty()) {
                editOtherwise.setText(grade);
            } else {
                addScaleRow(from, grade);
            }
        }
    }

    /** "≥ 90 ⇒ A ✕" */
    private void addScaleRow(String from, String grade) {
        final LinearLayout row = new LinearLayout(getActivity());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView sign = new TextView(getActivity());
        sign.setText("≥");
        sign.setTextAppearance(android.R.style.TextAppearance_Medium);
        row.addView(sign);
        EditText editFrom = new EditText(getActivity());
        editFrom.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                                      | InputType.TYPE_NUMBER_FLAG_SIGNED);
        editFrom.setEms(4);
        editFrom.setText(from);
        editFrom.setContentDescription(getString(R.string.final_scale_from));
        row.addView(editFrom);
        TextView arrow = new TextView(getActivity());
        arrow.setText("⇒");
        arrow.setTextAppearance(android.R.style.TextAppearance_Medium);
        row.addView(arrow);
        EditText editGrade = new EditText(getActivity());
        editGrade.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editGrade.setSingleLine(true);
        editGrade.setText(grade);
        editGrade.setContentDescription(getString(R.string.final_col_grade));
        row.addView(editGrade, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button remove = new Button(getActivity(), null, android.R.attr.borderlessButtonStyle);
        remove.setText("✕");
        remove.setMinWidth(dp(48));
        remove.setMinimumWidth(dp(48));
        remove.setContentDescription(getString(R.string.delete));
        remove.setOnClickListener(b -> scaleRows.removeView(row));
        row.addView(remove, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scaleRows.addView(row);
    }

    private int dp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    /** Shows what the chosen kind of value needs. */
    private void showKind() {
        int kind = kindChosen();
        boolean several = kind == FinalColumn.KIND_SUM || kind == FinalColumn.KIND_AVG;
        boolean scale = kind == FinalColumn.KIND_SCALE;
        labelSources.setVisibility(several || scale ? View.VISIBLE : View.GONE);
        labelSources.setText(scale ? R.string.final_source_column : R.string.final_sources);
        sourcesLayout.setVisibility(several ? View.VISIBLE : View.GONE);
        spinnerSource.setVisibility(scale ? View.VISIBLE : View.GONE);
        scaleBlock.setVisibility(scale ? View.VISIBLE : View.GONE);
    }

    private ArrayList<String> checkedSources() {
        ArrayList<String> checked = new ArrayList<String>();
        if (kindChosen() == FinalColumn.KIND_SCALE) {
            int position = spinnerSource.getSelectedItemPosition();
            if (position >= 0 && position + 1 < sourceKeys.size()) {
                checked.add(sourceKeys.get(position + 1));
            }
            return checked;
        }
        boolean all = false;
        for (int i = 0; i < sourcesLayout.getChildCount(); i++) {
            CheckBox box = (CheckBox) sourcesLayout.getChildAt(i);
            if (!box.isChecked()) continue;
            String key = (String) box.getTag();
            if (FinalColumn.ALL_SEMESTERS.equals(key)) all = true;
            // "Every semester" has each of them already
            if (all && FinalColumn.semesterOf(key) != null) continue;
            checked.add(key);
        }
        return checked;
    }

    /** "from|grade" lines, the highest first, then "|grade" for anything lower. */
    private String scaleText() {
        List<String[]> rules = new ArrayList<String[]>();
        for (int i = 0; i < scaleRows.getChildCount(); i++) {
            LinearLayout row = (LinearLayout) scaleRows.getChildAt(i);
            String from = ((EditText) row.getChildAt(1)).getText().toString().trim();
            String grade = ((EditText) row.getChildAt(3)).getText().toString().trim();
            if (from.isEmpty() || grade.isEmpty() || !isNumber(from)) continue;
            rules.add(new String[]{from, grade.replace('|', '/')});
        }
        rules.sort((a, b) -> Double.compare(number(b[0]), number(a[0])));
        StringBuilder sb = new StringBuilder();
        for (String[] rule : rules) sb.append(rule[0]).append('|').append(rule[1]).append('\n');
        String otherwise = editOtherwise.getText().toString().trim().replace('|', '/');
        if (!otherwise.isEmpty()) sb.append('|').append(otherwise);
        return sb.toString().trim();
    }

    private static double number(String text) {
        return Double.parseDouble(text.replace(',', '.'));
    }

    private static boolean isNumber(String text) {
        try {
            number(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (sourcesLayout == null) return;
        outState.putStringArrayList(STATE_SOURCES, checkedSources());
        // As typed, the rows not filled in yet too
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < scaleRows.getChildCount(); i++) {
            LinearLayout row = (LinearLayout) scaleRows.getChildAt(i);
            String from = ((EditText) row.getChildAt(1)).getText().toString().trim();
            sb.append(from.isEmpty() ? " " : from).append('|')
                    .append(((EditText) row.getChildAt(3)).getText().toString().trim())
                    .append('\n');
        }
        sb.append('|').append(editOtherwise.getText().toString().trim());
        outState.putString(STATE_SCALE, sb.toString());
    }

    private void save() {
        String title = editTitle.getText().toString().trim();
        if (title.isEmpty()) {
            showNotify(editTitle, R.string.final_column_need_name);
            return;
        }
        int kind = kindChosen();
        List<String> sources = checkedSources();
        if (kind != FinalColumn.KIND_HAND && sources.isEmpty()) {
            showNotify(null, R.string.final_column_need_sources);
            return;
        }
        String scale = kind == FinalColumn.KIND_SCALE ? scaleText() : null;
        if (kind == FinalColumn.KIND_SCALE && scale.isEmpty()) {
            showNotify(null, R.string.final_column_need_scale);
            return;
        }
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        FinalColumn saved = column != null ? column
                : new FinalColumn(groupId, subjectId, null, null, kind, null, null);
        saved.setTitle(title);
        saved.setSemester(semesterChosen());
        saved.setKind(kind);
        saved.setSourceKeys(kind == FinalColumn.KIND_HAND ? new ArrayList<String>() : sources);
        saved.setScale(scale);
        if (column != null) {
            dbHelper.finalColumns.update(column.getId(), saved);
        } else {
            dbHelper.finalColumns.add(saved);
        }
        sendCallbackOk();
    }

    private void askToDelete() {
        String message = getString(R.string.final_column_delete_message, column.getTitle());
        // The columns calculated from it go on without it: said before, not found out after
        List<String> using = new ArrayList<String>();
        for (FinalColumn other : SQLiteJournalHelper.getWritableInstance(getActivity())
                .finalColumns.getColumnsUsing(column)) {
            using.add(other.getTitle() != null ? other.getTitle() : "");
        }
        if (!using.isEmpty()) {
            message += "\n\n" + getString(R.string.final_column_delete_used,
                                          android.text.TextUtils.join(", ", using));
        }
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.dialog_sum_entry_delete_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    if (getActivity() == null) return;
                    SQLiteJournalHelper.getWritableInstance(getActivity()).finalColumns
                            .deleteColumn(column);
                    sendCallbackOk();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
