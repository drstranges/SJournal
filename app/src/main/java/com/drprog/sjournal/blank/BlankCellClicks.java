package com.drprog.sjournal.blank;

import android.os.SystemClock;
import android.view.View;
import android.widget.Toast;

import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.RunUtils;

/**
 * What a click or a long click on a cell of the blank opens. A click opens the same as a long
 * click, except on a class header, where the prefs can make it open the class at once. With
 * "long press only" in the prefs, a click on a cell only says to long-press it, so a mark isn't
 * opened by accident; the "+" cells still open with a click.
 */
class BlankCellClicks implements Blank.OnBlankClickListener {
    /** The hint is not shown again on taps within this time. */
    private static final long HINT_PAUSE_MS = 10_000;
    private long lastHintAt = -HINT_PAUSE_MS;

    private final BlankFragment fragment;
    private final BlankDialogs dialogs;
    private final FinalDialogs finalDialogs;

    BlankCellClicks(BlankFragment fragment, BlankDialogs dialogs, FinalDialogs finalDialogs) {
        this.fragment = fragment;
        this.dialogs = dialogs;
        this.finalDialogs = finalDialogs;
    }

    @Override
    public void onBlankClick(View v) {
        Object o = v.getTag();
        if (!(o instanceof BlankTagHandler)) return;
        BlankTagHandler tagHandler = (BlankTagHandler) o;
        switch (tagHandler.getCeilType()) {
            case NONE:
                break;
            case CLASS:
                if (!dialogs.showClassUpdateDialogIfPrefs(tagHandler.getClassId())) {
                    openOrHint(v);
                }
                break;
            case SUM_ENTRY:
            case STUDENT:
            case FINAL:
            case FINAL_COLUMN:
                // A tap opens what a long click opens: long clicks are hard to find, more so
                // on a phone
                openOrHint(v);
                break;
            case NO_MARK:
            case MARK:
            case SYMBOL:
            case ABSENT:
                // The cells of the summary blank are worked out from the marks
                if (!fragment.isBlankSummary) openOrHint(v);
                break;
            case ADD_COL_CEIL:
                dialogs.showClassAUDDialog(BaseAUDDialog.DIALOG_ADD, null);
                break;
            case ADD_ROW_CEIL:
                dialogs.showStudentAUDDialog(BaseAUDDialog.DIALOG_ADD, null,
                                             fragment.selection.groupId);
                break;
            case ADD_COL_CEIL_SUM:
                dialogs.showSumEntryAUDDialog(BaseAUDDialog.DIALOG_ADD, null);
                break;
            case ADD_COL_CEIL_FINAL:
                finalDialogs.showAddColumns();
                break;
        }
    }

    /** On a tap: opens what a long press opens, unless the prefs say long press only. */
    private void openOrHint(View v) {
        if (!PrefsManager.getInstance(fragment.getActivity()).getPrefs()
                .getBoolean(PrefsManager.PREFS_BLANK_OPEN_ON_LONG_PRESS, false)) {
            onBlankLongClick(v);
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now - lastHintAt >= HINT_PAUSE_MS) {
            lastHintAt = now;
            RunUtils.showToast(fragment.getActivity(), R.string.toast_long_press_to_open,
                               Toast.LENGTH_SHORT);
        }
    }

    @Override
    public void onBlankLongClick(View v) {
        Object o = v.getTag();
        if (!(o instanceof BlankTagHandler)) return;
        BlankTagHandler tagHandler = (BlankTagHandler) o;
        switch (tagHandler.getCeilType()) {
            case CLASS:
                dialogs.showClassContextMenu(tagHandler.getClassId());
                break;
            case SUM_ENTRY:
                dialogs.showSumEntryContextMenu(tagHandler.getClassId());
                break;
            case STUDENT:
                dialogs.showStudentContextMenu(tagHandler.getStudentId());
                break;
            case FINAL:
                finalDialogs.showGrade(tagHandler);
                break;
            case FINAL_COLUMN:
                finalDialogs.showColumnMenu(tagHandler.getKey());
                break;
            case NO_MARK:
                dialogs.showMarkAUDDialog(BaseAUDDialog.DIALOG_ADD, tagHandler);
                break;
            case MARK:
            case SYMBOL:
            case ABSENT:
                dialogs.showMarkAUDDialog(BaseAUDDialog.DIALOG_UPDATE, tagHandler);
                break;
            case ADD_COL_CEIL:
                dialogs.showClassAUDDialog(BaseAUDDialog.DIALOG_ADD, null);
                break;
            default:
                break;
        }
    }
}
