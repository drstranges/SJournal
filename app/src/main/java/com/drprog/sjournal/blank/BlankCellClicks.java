package com.drprog.sjournal.blank;

import android.view.View;

import com.drprog.sjournal.R;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.utils.RunUtils;

/** What a click or a long click on a cell of the blank opens. */
class BlankCellClicks implements Blank.OnBlankClickListener {
    private final BlankFragment fragment;
    private final BlankDialogs dialogs;

    BlankCellClicks(BlankFragment fragment, BlankDialogs dialogs) {
        this.fragment = fragment;
        this.dialogs = dialogs;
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
                dialogs.showClassUpdateDialogIfPrefs(tagHandler.getClassId());
                break;
            case SUM_ENTRY:
            case STUDENT:
                RunUtils.showShortToastWithDebounce(fragment.getActivity(),
                                                    R.string.toast_use_long_click_to_edit);
                break;
            case NO_MARK:
            case MARK:
            case SYMBOL:
            case ABSENT:
                if (!fragment.isBlankSummary) {
                    RunUtils.showShortToastWithDebounce(fragment.getActivity(),
                                                        R.string.toast_use_long_click_to_edit);
                }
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
