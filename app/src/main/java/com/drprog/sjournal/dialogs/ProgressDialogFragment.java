package com.drprog.sjournal.dialogs;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * A spinner with a message, which the user can't dismiss. The code that shows it dismisses it.
 */
public class ProgressDialogFragment extends DialogFragment {
    public static final String TAG = "PROGRESS_DIALOG";
    private static final String ARG_MESSAGE = "ARG_MESSAGE";

    public static ProgressDialogFragment newInstance(int messageResId) {
        ProgressDialogFragment dialog = new ProgressDialogFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_MESSAGE, messageResId);
        dialog.setArguments(args);
        dialog.setCancelable(false);
        return dialog;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        int padding = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 24,
                                                      getResources().getDisplayMetrics());
        LinearLayout layout = new LinearLayout(getActivity());
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setPadding(padding, padding, padding, padding);
        layout.addView(new ProgressBar(getActivity()));
        TextView message = new TextView(getActivity());
        message.setText(getArguments().getInt(ARG_MESSAGE));
        message.setPadding(padding, 0, 0, 0);
        layout.addView(message);
        return new AlertDialog.Builder(getActivity()).setView(layout).create();
    }
}
