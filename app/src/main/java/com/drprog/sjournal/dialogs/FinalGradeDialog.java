package com.drprog.sjournal.dialogs;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.Fragment;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.GridView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.dialogs.utils.BaseChoiceAdapter;
import com.drprog.sjournal.dialogs.utils.BaseDialogFragment;
import com.drprog.sjournal.dialogs.utils.MarkChoiceAdapter;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.Constants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sets a student's final grade by hand: one of the marks of the scale, or any text ("…").
 * Delete takes it off, and the calculated grade shows again.
 */
public class FinalGradeDialog extends BaseDialogFragment {
    public static final String TAG = "FinalGradeDialog";

    private static final String ARG_STUDENT_ID = "argStudentId";
    private static final String ARG_KEY = "argKey";
    private static final String ARG_TITLE = "argTitle";
    private static final String ARG_CALCULATED = "argCalculated";
    private static final String ARG_BY_HAND = "argByHand";

    /**
     * @param key        of the semester or the column, see FinalColumn
     * @param calculated the grade calculated for the cell, "" if none
     * @param byHand     the grade set by hand, or null
     */
    public static FinalGradeDialog newInstance(Fragment clickListener, int requestCode,
            long groupId, long subjectId, long studentId, String key, String title,
            String calculated, String byHand) {
        FinalGradeDialog dialog = new FinalGradeDialog();
        dialog.setTargetFragment(clickListener, requestCode);
        Bundle args = new Bundle();
        args.putLong(Constants.KEY_GROUP_ID, groupId);
        args.putLong(Constants.KEY_SUBJECT_ID, subjectId);
        args.putLong(ARG_STUDENT_ID, studentId);
        args.putString(ARG_KEY, key);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_CALCULATED, calculated);
        args.putString(ARG_BY_HAND, byHand);
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Bundle args = getArguments();
        final String byHand = args.getString(ARG_BY_HAND);
        String calculated = args.getString(ARG_CALCULATED);
        View view = getActivity().getLayoutInflater().inflate(R.layout.dialog_final_grade, null);
        GridView grid = (GridView) view.findViewById(R.id.gridViewMarks);
        String scale = PrefsManager.getInstance(getActivity()).getPrefs()
                .getString(PrefsManager.PREFS_MARK_SCALE_USER_SET,
                           getString(R.string.mark_scale_set_default));
        final List<String> marks = scale == null || scale.isEmpty() ? new ArrayList<String>()
                : Arrays.asList(scale.split(","));
        MarkChoiceAdapter adapter = new MarkChoiceAdapter(getActivity(), marks, false);
        // The grade set by hand is marked: one of the scale, or the text in "…"
        if (byHand != null) {
            if (marks.contains(byHand)) {
                adapter.setCheckedPosition(marks.indexOf(byHand));
            } else {
                adapter.setItemAddText(byHand);
                adapter.setCheckedPosition(marks.size());
            }
        }
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, v, position, id) -> {
            if (id == BaseChoiceAdapter.TYPE_ADD) {
                showTextDialog(byHand);
            } else if (position < marks.size()) {
                save(marks.get(position));
            }
        });
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity())
                .setTitle(args.getString(ARG_TITLE))
                .setMessage(calculated == null || calculated.isEmpty()
                                    ? getString(R.string.final_not_calculated)
                                    : getString(R.string.final_calculated, calculated))
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null);
        if (byHand != null) {
            builder.setNeutralButton(R.string.delete, (dialog, which) -> save(null));
        }
        return builder.create();
    }

    /** Any text for a grade: "pass", "n/a", "4+". */
    private void showTextDialog(String current) {
        final EditText edit = new EditText(getActivity());
        edit.setId(android.R.id.edit);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setSingleLine(true);
        if (current != null) edit.setText(current);
        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.final_enter_title)
                .setView(edit)
                .setPositiveButton(android.R.string.ok,
                                   (dialog, which) -> save(edit.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Sets the grade by hand, or takes it off if null or empty; then closes. */
    private void save(String grade) {
        if (getActivity() == null) return;
        Bundle args = getArguments();
        SQLiteJournalHelper.getWritableInstance(getActivity()).finalGrades
                .set(args.getLong(Constants.KEY_GROUP_ID), args.getLong(Constants.KEY_SUBJECT_ID),
                     args.getLong(ARG_STUDENT_ID), args.getString(ARG_KEY), grade);
        sendCallbackOk();
    }
}
