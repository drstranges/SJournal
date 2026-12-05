package com.drprog.sjournal.blank;

import android.view.View;

import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;

/**
 * What a click or a long click on a cell of the blank opens. A click opens the same as a long
 * click, except on a class header, where the prefs can make it open the class at once.
 */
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
                if (!dialogs.showClassUpdateDialogIfPrefs(tagHandler.getClassId())) {
                    dialogs.showClassContextMenu(tagHandler.getClassId());
                }
                break;
            case SUM_ENTRY:
            case STUDENT:
                // A tap opens what a long click opens: long clicks are hard to find, more so
                // on a phone
                onBlankLongClick(v);
                break;
            case NO_MARK:
            case MARK:
            case SYMBOL:
            case ABSENT:
                // The cells of the summary blank are worked out from the marks
                if (!fragment.isBlankSummary) onBlankLongClick(v);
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
