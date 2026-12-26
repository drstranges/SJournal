package com.drprog.sjournal.dialogs;

import android.app.DialogFragment;
import android.app.Fragment;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.GridView;

import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableClassTypes;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.utils.SQLBaseTable;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.dialogs.utils.BaseChoiceAdapter;
import com.drprog.sjournal.dialogs.utils.ChoicePanels;
import com.drprog.sjournal.dialogs.utils.ClassTypeChoiceAdapter;
import com.drprog.sjournal.dialogs.utils.DialogClickListener;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * Created by Romka on 28.07.2014.
 */
public class ClassTypeChoiceFragment extends DialogFragment implements DialogClickListener {
    /** The id of the Rating tile: the rating of the group and subject, not a class type. */
    public static final long TILE_RATING = -3;
    /** In the result: the Rating tile was chosen; the class type is the one to go back to. */
    public static final String KEY_RATING = "rating";
    /** The id of the Final grades tile: the final grades of the group and subject. */
    public static final long TILE_FINAL = -4;
    /** In the result: the Final grades tile was chosen. */
    public static final String KEY_FINAL = "final";

    private GridView gridView;
    private List<StudyClassType> classTypeList;
    private boolean showAll;
    private DialogClickListener callback;
    private int requestCode;
    private Long groupId;
    private Long subjectId;

    public static ClassTypeChoiceFragment newInstance(Fragment clickListener, int requestCode,
            Long subjectId, Long groupId) {
        ClassTypeChoiceFragment classTypeChoiceFragment = new ClassTypeChoiceFragment();
        classTypeChoiceFragment.setTargetFragment(clickListener, requestCode);
        if (subjectId != null || groupId != null) {
            Bundle args = new Bundle();
            if (subjectId != null) {
                args.putLong(Constants.KEY_SUBJECT_ID, subjectId);
            }
            if (groupId != null) {
                args.putLong(Constants.KEY_GROUP_ID, groupId);
            }
            classTypeChoiceFragment.setArguments(args);
        }
        return classTypeChoiceFragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            callback = (DialogClickListener) getTargetFragment();
        } catch (ClassCastException e) {
            throw new ClassCastException(
                    "Calling fragment must implement DialogClickListener interface");
        }
        requestCode = getTargetRequestCode();
        if (getArguments() != null) {
            if (getArguments().containsKey(Constants.KEY_GROUP_ID)) {
                groupId = getArguments().getLong(Constants.KEY_GROUP_ID);
            }
            if (getArguments().containsKey(Constants.KEY_SUBJECT_ID)) {
                subjectId = getArguments().getLong(Constants.KEY_SUBJECT_ID);
            }
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        if (getDialog() != null) getDialog().setTitle(R.string.dialog_subject_choice_title);
        final View v = inflater.inflate(R.layout.dialog_grid, container, false);

        gridView = (GridView) v.findViewById(R.id.grid1);
        if (savedInstanceState != null) {
            showAll = savedInstanceState.getBoolean(ChoicePanels.KEY_SHOW_ALL);
        }
        showList();
        registerForContextMenu(gridView);

        gridView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (callback == null) return;

                if (id == BaseChoiceAdapter.TYPE_MORE) {
                    showAll = true;
                    showList();
                } else if (id == BaseChoiceAdapter.TYPE_ADD) {
                    ClassTypeAUDDialog.newInstance(ClassTypeChoiceFragment.this,
                                                   ChoicePanels.CODE_ADD,
                                                   BaseAUDDialog.DIALOG_ADD, null)
                            .show(getFragmentManager(), "dialog");
                } else {
                    Bundle bundle = new Bundle();
                    long classTypeId = id;
                    if (id == TILE_RATING || id == TILE_FINAL) {
                        // The first class type, if none is chosen yet: the marks to go back to
                        classTypeId = classTypeList.get(0).getId();
                        bundle.putBoolean(id == TILE_RATING ? KEY_RATING : KEY_FINAL, true);
                    }
                    bundle.putLong(Constants.KEY_CLASS_TYPE_ID, classTypeId);
                    if (groupId != null) {
                        bundle.putLong(Constants.KEY_GROUP_ID, groupId);
                    }
                    if (subjectId != null) {
                        bundle.putLong(Constants.KEY_SUBJECT_ID, subjectId);
                    }
                    callback.onDialogResult(requestCode,
                                            DialogClickListener.DialogResultCode.RESULT_OK,
                                            bundle);
                    dismiss();
                }
            }
        });

        return v;
    }

    /**
     * The class types of this group and subject this semester; all of them until they have
     * classes, or when asked. Then Rating and Final grades, once there is a class type and the group and subject
     * are known. More is there only if it shows more.
     */
    private void showList() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        List<StudyClassType> allClassTypes = dbHelper.classTypes.getAll(SQLBaseTable.alphabetically(TableClassTypes.KEY_ABBR));
        List<StudyClassType> current = showAll || (subjectId == null && groupId == null)
                ? allClassTypes : dbHelper.classTypes.getAllWithCurrentClasses(subjectId, groupId);
        classTypeList = new ArrayList<StudyClassType>(current.isEmpty() ? allClassTypes : current);
        boolean isMore = classTypeList.size() < allClassTypes.size();
        if (groupId != null && subjectId != null && !classTypeList.isEmpty()) {
            classTypeList.add(new StudyClassType(TILE_RATING,
                                                    getString(R.string.rating_tile_summary),
                                                    getString(R.string.menu_blank_type_summary),
                                                    -1));
            classTypeList.add(new StudyClassType(TILE_FINAL,
                                                    getString(R.string.final_tile_summary),
                                                    getString(R.string.final_grades), -1));
        }
        gridView.setAdapter(new ClassTypeChoiceAdapter(getActivity(), classTypeList, isMore,
                                                       true));
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(ChoicePanels.KEY_SHOW_ALL, showAll);
    }

    /** A class type was added: show it here, to be chosen like the others. */
    @Override
    public void onDialogResult(int requestCode, DialogClickListener.DialogResultCode resultCode,
            Bundle bundle) {
        Long added = ChoicePanels.addedId(requestCode, resultCode, bundle,
                                          Constants.KEY_CLASS_TYPE_ID);
        // The panel can be closed before the add dialog is on the screen, e.g. by Back: nothing
        // to show then (this was a crash)
        if (added == null || gridView == null || !isAdded()) return;
        showList();
        if (!ChoicePanels.contains(gridView, added)) {
            showAll = true;
            showList();
        }
        ChoicePanels.showItem(gridView, added);
    }

    @Override
    public void onCancel(DialogInterface dialog) {
        super.onCancel(dialog);
        callback.onDialogResult(requestCode, DialogClickListener.DialogResultCode.RESULT_CANCEL,
                                null);
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v,
            ContextMenu.ContextMenuInfo menuInfo) {

        AdapterView.AdapterContextMenuInfo info =
                (AdapterView.AdapterContextMenuInfo) menuInfo;
        if (info.id < 0) return;
        StudyClassType classType =
                SQLiteJournalHelper.getWritableInstance(getActivity()).classTypes.get(info.id);
        if (classType != null) {
            menu.setHeaderTitle(classType.toString());
        } else {
            return;
        }
        menu.setHeaderIcon(android.R.drawable.ic_menu_info_details);
        MenuInflater inflater = getActivity().getMenuInflater();
        inflater.inflate(R.menu.contextmenu_choice, menu);
    }


    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info =
                (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        if (info.id < 0) return false;
        int itemId = item.getItemId();
        if (itemId == R.id.context_menu_edit) {
            ClassTypeAUDDialog
                    .newInstance((Fragment) callback, BlankFragment.CODE_DIALOG_CLASS_TYPE_AUD,
                            BaseAUDDialog.DIALOG_UPDATE, info.id)
                    .show(getFragmentManager(), "dialog");
            callback.onDialogResult(requestCode,
                    DialogClickListener.DialogResultCode.RESULT_NO,
                    null);
        } else if (itemId == R.id.context_menu_delete) {
            ClassTypeAUDDialog
                    .newInstance((Fragment) callback, BlankFragment.CODE_DIALOG_CLASS_TYPE_AUD,
                            BaseAUDDialog.DIALOG_DELETE, info.id)
                    .show(getFragmentManager(), "dialog");
            callback.onDialogResult(requestCode,
                    DialogClickListener.DialogResultCode.RESULT_NO,
                    null);
        }
        return true;
    }
}
