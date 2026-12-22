package com.drprog.sjournal.blank;

import static com.drprog.sjournal.blank.BlankFragment.KEY_FRAGMENT_BLANK_STYLE;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.db.prefs.DimensionsContainer;
import com.drprog.sjournal.db.prefs.TableDimensions;
import com.drprog.sjournal.dialogs.DimensionSetDialog;
import com.drprog.sjournal.dialogs.utils.ColorAdapter;
import com.drprog.sjournal.dialogs.utils.DialogClickListener;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.RunUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Created by Romka on 15.08.2014.
 */
public class BlankStyleFragment extends Fragment implements DialogClickListener {
    public static final String TAG = "BLANK_STYLE_FRAGMENT";

    private static final int CODE_DIMENSION_SET = 1;
    private static final String KEY_EDITED_STYLE = "KEY_EDITED_STYLE";

    /** Changes shown on the blank and not saved to the current profile yet. */
    private boolean isEdited;
    /** Counts the changes, to tell if the style changed while it was being saved. */
    private int editNumber;

    /**
     * Runs {@code then} once the style editor's unsaved changes, if any, are saved or
     * discarded; at once if there are none or the editor is not open. Call it before anything
     * that closes the editor. Never runs {@code then} if the user cancels.
     */
    public static void whenLeaving(FragmentManager fm, Runnable then) {
        Fragment fragment = fm != null ? fm.findFragmentByTag(TAG) : null;
        if (fragment instanceof BlankStyleFragment && fragment.isAdded()
                && !fragment.isRemoving()) {
            ((BlankStyleFragment) fragment).settleEdits(then, null);
        } else {
            then.run();
        }
    }

    /** The style being edited and not saved, to draw the blank with; null if none. */
    static List<Dimensions> editedStyle(FragmentManager fm) {
        Fragment fragment = fm != null ? fm.findFragmentByTag(TAG) : null;
        if (fragment instanceof BlankStyleFragment && ((BlankStyleFragment) fragment).isEdited) {
            return ((BlankStyleFragment) fragment).dimensionsContainer.getDimensionsList();
        }
        return null;
    }
    public final View.OnClickListener btnClickListener = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Integer key = null;
            int id;
            Object tag = v.getTag();
            if (tag != null && tag instanceof BlankTagHandler) {
                id = ((BlankTagHandler) tag).getViewId();
            } else {

                id = v.getId();
            }
            if (id == R.id.blank_topic) {
                key = Blank.KEY_TOPIC_TEXT;
            } else if (id == R.id.blank_num_top) {
                key = Blank.KEY_NUM_TOP;
            } else if (id == R.id.blank_num_body) {
                key = Blank.KEY_NUM_LEFT;
            } else if (id == R.id.blank_name_top) {
                key = Blank.KEY_NAME_TOP;
            } else if (id == R.id.blank_name_body) {
                key = Blank.KEY_NAME_LEFT;
            } else if (id == R.id.blank_class_top) {
                key = Blank.KEY_CLASS_TOP;
            } else if (id == R.id.blank_class_body) {
                key = Blank.KEY_CLASS_BODY;
            } else if (id == R.id.blank_add_column) {
                key = Blank.KEY_ADD_COL;
            } else if (id == R.id.blank_absent_row) {
                key = Blank.KEY_ABSENT_CEIL;
            }
            showDimensionSetDialog(key);
        }
    };
    private final AdapterView.OnItemSelectedListener spinnerColorSelectedListener =
            new AdapterView.OnItemSelectedListener() {

                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position,
                        long id) {
                    if (position < 0) return;
                    Integer key = null;
                    int parentId = parent.getId();
                    if (parentId == R.id.spinner1) {
                        key = Blank.KEY_BLANK;
                    } else if (parentId == R.id.spinner2) {
                        key = Blank.KEY_TABLE;
                    }
                    if (key == null) return;
                    int color = (int) id;
                    Dimensions dims = dimensionsContainer.findDimensions(key);
                    if (dims.getBgColor() == null || color != dims.getBgColor()) {
                        dims.setBgColor(color);
                        dimensionsContainer.updateDimensions(dims);
                        isEdited = true;
                        editNumber++;
                        refresh();
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {

                }
            };
    private Button btnTopText;
    private Button btnNumTop;
    private Button btnNumBody;
    private Button btnNameTop;
    private Button btnNameBody;
    private Button btnClassTop;
    private Button btnClassBody;
    private Button btnAddCol;
    private Button btnAbsent;
    private Spinner spinnerBgBlank;
    private Spinner spinnerBgTable;
    private Spinner spinnerProfiles;
    private TextView viewCurrentProfile;
    //private Button buttonLoad;
    private Button buttonSave;
    private Button buttonSaveAs;
    private Button buttonDelete;
    private String currentProfile;
    private DimensionsContainer dimensionsContainer;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_blank_style, container, false);
        btnTopText = (Button) v.findViewById(R.id.blank_topic);
        btnNumTop = (Button) v.findViewById(R.id.blank_num_top);
        btnNumBody = (Button) v.findViewById(R.id.blank_num_body);
        btnNameTop = (Button) v.findViewById(R.id.blank_name_top);
        btnNameBody = (Button) v.findViewById(R.id.blank_name_body);
        btnClassTop = (Button) v.findViewById(R.id.blank_class_top);
        btnClassBody = (Button) v.findViewById(R.id.blank_class_body);
        btnAddCol = (Button) v.findViewById(R.id.blank_add_column);
        btnAbsent = (Button) v.findViewById(R.id.blank_absent_row);
        spinnerBgBlank = (Spinner) v.findViewById(R.id.spinner1);
        spinnerBgTable = (Spinner) v.findViewById(R.id.spinner2);
        //viewCurrentProfile = (TextView) v.findViewById(R.id.view_current_profile);
        buttonSave = (Button) v.findViewById(R.id.button_save);
        buttonSaveAs = (Button) v.findViewById(R.id.button_save_as);
        buttonDelete = (Button) v.findViewById(R.id.button_delete);
        //buttonLoad = (Button) v.findViewById(R.id.button_load);
        spinnerProfiles = (Spinner) v.findViewById(R.id.spinner3);
        v.findViewById(R.id.button_close).setOnClickListener(v1 -> settleEdits(() -> {
            if (getFragmentManager() != null) {
                getFragmentManager().popBackStackImmediate(KEY_FRAGMENT_BLANK_STYLE,
                                                           FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        }, null));
        return v;
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        dimensionsContainer = new DimensionsContainer(getActivity());
        List<Dimensions> edited = savedInstanceState != null
                ? savedInstanceState.<Dimensions>getParcelableArrayList(KEY_EDITED_STYLE) : null;
        if (edited != null) {
            // Rotated while editing: the changes stay
            for (Dimensions dims : edited) dims.setMainContext(getActivity());
            dimensionsContainer.setDimensionsList(edited);
            isEdited = true;
        } else {
            dimensionsContainer.loadCurrentDimensionProfile();
        }

        final ColorAdapter colorAdapter =
                new ColorAdapter(getActivity(), android.R.layout.simple_spinner_item);
        colorAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerBgBlank.setAdapter(colorAdapter);
        spinnerBgTable.setAdapter(colorAdapter);
        initColorSpinnerPos(colorAdapter, spinnerBgBlank, Blank.KEY_BLANK);
        initColorSpinnerPos(colorAdapter, spinnerBgTable, Blank.KEY_TABLE);

        initCurrentProfileSpinner();

        spinnerBgBlank.setOnItemSelectedListener(spinnerColorSelectedListener);
        spinnerBgTable.setOnItemSelectedListener(spinnerColorSelectedListener);

        AdapterView.OnItemSelectedListener profileSelectedListener =
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view, int position,
                            long id) {
                        final String newProfile = (String) parent.getSelectedItem();
                        final String current =
                                DimensionsContainer.getCurrentProfile(getActivity());
                        if (newProfile != null && !newProfile.equals(current)) {
                            settleEdits(() -> switchProfile(newProfile),
                                        () -> spinnerProfiles.setSelection(
                                                DimensionsContainer.getProfileNames(getActivity())
                                                        .indexOf(current)));
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {

                    }
                };
        spinnerProfiles.setOnItemSelectedListener(profileSelectedListener);

        buttonDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                DialogInterface.OnClickListener okClickListener =
                        new DialogInterface.OnClickListener() {

                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                if (!isAdded()) return; // the editor closed under the dialog
                                if (DimensionsContainer
                                        .deleteProfile(getActivity(),
                                                       spinnerProfiles.getSelectedItem()
                                                               .toString())) {
                                    initCurrentProfileSpinner();
                                    dimensionsContainer.loadCurrentDimensionProfile();
                                    isEdited = false;
                                    refresh();
                                    RunUtils.showToast(getActivity(),
                                                       R.string.dialog_profile_delete_success);
                                }
                            }
                        };

                AlertDialog dialog = RunUtils.getAlertDialog(getActivity(),
                                                             android.R.drawable.ic_dialog_alert,
                                                             R.string.dialog_delete_profile_title,
                                                             null,
                                                             true, true, okClickListener, null,
                                                             null, null);
                dialog.show();
            }
        });

        btnTopText.setOnClickListener(btnClickListener);
        btnNumTop.setOnClickListener(btnClickListener);
        btnNumBody.setOnClickListener(btnClickListener);
        btnNameTop.setOnClickListener(btnClickListener);
        btnNameBody.setOnClickListener(btnClickListener);
        btnAddCol.setOnClickListener(btnClickListener);
        btnClassTop.setOnClickListener(btnClickListener);
        btnClassBody.setOnClickListener(btnClickListener);
        btnAbsent.setOnClickListener(btnClickListener);
//        buttonLoad.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                showLoadDialog();
//            }
//        });
        buttonSave.setOnClickListener(v -> save());
        buttonSaveAs.setOnClickListener(v -> showSaveDialog(getActivity(), null, null));
    }

    private void initColorSpinnerPos(ColorAdapter colorAdapter, Spinner spinner, int dimsKey) {
        Integer bgColor = dimensionsContainer.findDimensions(dimsKey).getBgColor();
        if (bgColor != null) {
            int pos = colorAdapter.getItemPos(bgColor);
            if (pos != -1) spinner.setSelection(pos);
        }
    }

    /**
     * "Save changes": to the current profile, without asking. Default stays as it is, so on
     * Default it asks for a new profile's name.
     */
    private void save() {
        if (TableDimensions.STR_DEFAULT.equals(currentProfile)) {
            showSaveDialog(getActivity(), null, null);
        } else {
            saveInBackground(getActivity(), currentProfile, false, null, null);
        }
    }

    /**
     * Asks for the name of a new profile to save the style under, offering a free one ("Save
     * as"). An existing name is overwritten, except Default's. The editor can be closed while
     * the dialog stays open: OK still saves the style.
     *
     * @param activity the editor's activity, kept as the editor has none once it is closed
     * @param onSaved  run once it is saved, or null
     * @param onCancel run if it is not, or null
     */
    private void showSaveDialog(final Activity activity, final Runnable onSaved,
            final Runnable onCancel) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final EditText editText = new EditText(activity);
        editText.setInputType(EditorInfo.TYPE_CLASS_TEXT);
        editText.setHint(R.string.dialog_save_dimensions_hint);
        editText.setText(freeProfileName(activity));
        editText.selectAll();
        DialogInterface.OnClickListener okClickListener = new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String profileName = editText.getText().toString();
                if (profileName == null || profileName.isEmpty() || profileName.matches("[ ]+")) {
                    RunUtils.showToast(activity, R.string.dialog_profile_not_saved);
                } else if (TableDimensions.STR_DEFAULT.equals(profileName)) {
                    RunUtils.showToast(activity,
                                       R.string.dialog_not_try_update_default_profile);
                } else {
                    // Looked up now: another save may have added the name meanwhile
                    boolean isNew = !DimensionsContainer.getProfileNames(activity)
                            .contains(profileName);
                    saveInBackground(activity, profileName, isNew, onSaved, onCancel);
                    return;
                }
                if (onCancel != null) onCancel.run();
            }
        };
        new AlertDialog.Builder(activity)
                .setIcon(android.R.drawable.ic_dialog_info)
                .setTitle(R.string.dialog_save_dimensions_title)
                .setView(editText)
                .setPositiveButton(android.R.string.ok, okClickListener)
                .setNegativeButton(android.R.string.cancel, (d, w) -> {
                    if (onCancel != null) onCancel.run();
                })
                .setOnCancelListener(d -> {
                    if (onCancel != null) onCancel.run();
                })
                .show();
    }

    /** "My style", or "My style 2", ... if that is taken. */
    private static String freeProfileName(Context context) {
        List<String> profileList = DimensionsContainer.getProfileNames(context);
        String base = context.getString(R.string.style_new_profile_name);
        String name = base;
        for (int i = 2; profileList.contains(name); i++) name = base + " " + i;
        return name;
    }

    /**
     * Saves the style under {@code profileName} off the main thread, then shows it as saved and
     * runs {@code then}, or {@code onCancel} if it could not be saved. If the editor is closed,
     * before or meanwhile, the style is saved all the same and a toast tells how it went, but
     * neither of them runs. If the style was changed meanwhile, those changes stay as unsaved
     * ones, and {@code then} waits for them to be settled too.
     */
    private void saveInBackground(final Activity activity, final String profileName,
            final boolean isNew, final Runnable then, final Runnable onCancel) {
        final Context context = activity.getApplicationContext();
        final List<Dimensions> style = dimensionsContainer.snapshot();
        final int savedEdit = editNumber;
        BackgroundTasks.execute(
                () -> DimensionsContainer.saveProfile(context, style, profileName, isNew),
                res -> {
                    if (res > 0) {
                        RunUtils.showToast(context, R.string.dialog_profile_save_success);
                        if (!isAdded()) return;
                        if (editNumber == savedEdit) {
                            onSaved();
                            if (then != null) then.run();
                        } else {
                            // Changed while it was being saved: those changes stay, not saved
                            initCurrentProfileSpinner();
                            if (then != null) settleEdits(then, onCancel);
                        }
                    } else {
                        notSaved(context, onCancel);
                    }
                },
                e -> notSaved(context, onCancel));
    }

    private void notSaved(Context context, Runnable onCancel) {
        RunUtils.showToast(context, R.string.dialog_profile_not_saved);
        if (onCancel != null && isAdded()) onCancel.run();
    }

    /** The saved profile is now the current one: saving made it so. */
    private void onSaved() {
        isEdited = false;
        dimensionsContainer.loadCurrentDimensionProfile();
        initCurrentProfileSpinner();
        refresh();
    }

    //============================= Unsaved changes ================================================

    /**
     * Runs {@code then} once the changes, if any, are saved or discarded: asks which. Runs
     * {@code onCancel} (if not null) instead if the user cancels, or doesn't name the new
     * profile.
     */
    void settleEdits(final Runnable then, final Runnable onCancel) {
        if (!isEdited || getActivity() == null) {
            then.run();
            return;
        }
        final Activity activity = getActivity(); // the editor can be closed under the dialog
        final String profile = DimensionsContainer.getCurrentProfile(activity);
        final boolean isDefault = TableDimensions.STR_DEFAULT.equals(profile);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.style_unsaved_title)
                .setMessage(isDefault ? getString(R.string.style_unsaved_new_profile)
                                    : getString(R.string.style_unsaved_to_profile, profile))
                .setPositiveButton(R.string.save, (d, w) -> {
                    if (isDefault) {
                        showSaveDialog(activity, then, onCancel);
                    } else {
                        saveInBackground(activity, profile, false, then, onCancel);
                    }
                })
                .setNegativeButton(R.string.discard, (d, w) -> {
                    discardEdits(activity);
                    then.run();
                })
                .setNeutralButton(android.R.string.cancel, (d, w) -> {
                    if (onCancel != null) onCancel.run();
                })
                .setOnCancelListener(d -> {
                    if (onCancel != null) onCancel.run();
                })
                .show();
    }

    /**
     * Back to the saved style of the current profile, on the blank too.
     *
     * @param activity the editor's activity, kept as the editor has none once it is closed
     */
    private void discardEdits(Activity activity) {
        isEdited = false;
        dimensionsContainer.loadCurrentDimensionProfile();
        if (isAdded()) {
            refresh();
            return;
        }
        // Closed under the dialog: the blank still shows the changes
        Fragment blank = activity.getFragmentManager().findFragmentByTag(BlankFragment.TAG);
        if (blank instanceof BlankFragment && blank.getView() != null) {
            ((BlankFragment) blank).refreshBlank(null);
        }
    }

    private void switchProfile(String profile) {
        if (!isAdded()) return; // closed under the "Save the style changes?" dialog
        DimensionsContainer.setCurrentProfile(getActivity(), profile);
        dimensionsContainer.loadCurrentDimensionProfile();
        isEdited = false;
        initCurrentProfileSpinner();
        refresh();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (isEdited && dimensionsContainer != null) {
            outState.putParcelableArrayList(KEY_EDITED_STYLE, new ArrayList<Dimensions>(
                    dimensionsContainer.getDimensionsList()));
        }
    }

    private void initCurrentProfileSpinner() {
        currentProfile = DimensionsContainer.getCurrentProfile(getActivity());
//        if (currentProfile != null) viewCurrentProfile.setText(currentProfile);
        final List<String> profileList = DimensionsContainer.getProfileNames(getActivity());
        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(getActivity(), android.R.layout.simple_spinner_item,
                                         profileList);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerProfiles.setAdapter(adapter);
        spinnerProfiles.setSelection(profileList.indexOf(currentProfile));
    }

    private void showDimensionSetDialog(Integer key) {
        if (key == null) return;
        Dimensions dims = new Dimensions(dimensionsContainer.findDimensions(key));
        DimensionSetDialog.newInstance(this, CODE_DIMENSION_SET, dims)
                .show(getActivity().getFragmentManager(), "dialog");
    }

    private void refresh() {
        FragmentManager fm = getFragmentManager();
        if (fm == null) return;
        BlankFragment blankFragment = (BlankFragment) fm.findFragmentByTag(BlankFragment.TAG);
        if (blankFragment != null) {
            blankFragment.refreshBlank(dimensionsContainer.getDimensionsList());
        }
    }

    @Override
    public void onDialogResult(int requestCode, DialogResultCode resultCode,
            Bundle bundle) {
        // The editor can be closed while its size dialog stays open: nothing left to apply it to
        if (!isAdded()) return;
        if (requestCode == CODE_DIMENSION_SET && resultCode == DialogResultCode.RESULT_OK) {
            if (bundle != null && bundle.containsKey(DialogClickListener.KEY_CALLBACK_BUNDLE_TAG)) {
                Dimensions dims = bundle.getParcelable(DialogClickListener.KEY_CALLBACK_BUNDLE_TAG);
                if (dims != null) {
                    dims.setMainContext(getActivity());
                    if (sameStyle(dims, dimensionsContainer.findDimensions(dims.getKey()))) return;
                    updateDimensions(dims);
                    isEdited = true;
                    editNumber++;
                    refresh();
                }
            }
        }
    }

    /** What the style dialog sets: OK without changing anything is no change. */
    private static boolean sameStyle(Dimensions a, Dimensions b) {
        return Objects.equals(a.getTextSize(), b.getTextSize())
                && Objects.equals(a.getViewWidth(), b.getViewWidth())
                && Objects.equals(a.getTextStyle(), b.getTextStyle())
                && Objects.equals(a.getBgColor(), b.getBgColor())
                && Objects.equals(a.getTextColor(), b.getTextColor());
    }

    private void updateDimensions(Dimensions dims) {

        dimensionsContainer.updateDimensions(dims);

        int[] textSizeKeys = {};
        int[] viewWidthKeys = {};
        RewriteMode textSizeRewriteMode = RewriteMode.FOR_ALL;

        switch (dims.getKey()) {
            case Blank.KEY_TOPIC_TEXT:
                break;
            case Blank.KEY_NUM_TOP:
//                textSizeKeys = new int[]{};
//                textSizeRewriteMode = RewriteMode.FOR_ALL;
                viewWidthKeys = new int[]{Blank.KEY_NUM_LEFT};
                break;
            case Blank.KEY_NUM_LEFT:
                textSizeKeys =
                        new int[]{Blank.KEY_NAME_LEFT, Blank.KEY_CLASS_BODY, Blank.KEY_ADD_COL};
                textSizeRewriteMode = RewriteMode.FOR_LOWER;
                viewWidthKeys = new int[]{Blank.KEY_NUM_TOP};
                break;
            case Blank.KEY_NAME_TOP:
//                textSizeKeys = new int[]{};
//                textSizeRewriteMode = RewriteMode.FOR_ALL;
                viewWidthKeys = new int[]{Blank.KEY_NAME_LEFT};
                break;
            case Blank.KEY_NAME_LEFT:
                textSizeKeys = new int[]{Blank.KEY_ADD_COL};
                textSizeRewriteMode = RewriteMode.FOR_ALL;
                setTextStyle(dims.getTextStyle(), new int[]{Blank.KEY_ADD_COL});
                viewWidthKeys = new int[]{Blank.KEY_NAME_TOP};
                setTextSize(dims.getTextSize(), new int[]{Blank.KEY_NUM_LEFT, Blank.KEY_CLASS_BODY},
                            RewriteMode.FOR_GREATER);
                break;
            case Blank.KEY_CLASS_TOP:
//                textSizeKeys = new int[]{};
//                textSizeRewriteMode = RewriteMode.FOR_ALL;
                viewWidthKeys = new int[]{Blank.KEY_CLASS_BODY, Blank.KEY_ABSENT_CEIL};
                break;
            case Blank.KEY_CLASS_BODY:
                textSizeKeys =
                        new int[]{Blank.KEY_NUM_LEFT, Blank.KEY_NAME_LEFT, Blank.KEY_ADD_COL};
                textSizeRewriteMode = RewriteMode.FOR_LOWER;
                viewWidthKeys = new int[]{Blank.KEY_CLASS_TOP, Blank.KEY_ABSENT_CEIL};
                break;
            case Blank.KEY_ADD_COL:
                textSizeKeys =
                        new int[]{Blank.KEY_NUM_LEFT, Blank.KEY_NAME_LEFT, Blank.KEY_CLASS_BODY,
                                Blank.KEY_ABSENT_CEIL};
                textSizeRewriteMode = RewriteMode.FOR_ALL;
                setTextStyle(dims.getTextStyle(), textSizeKeys);
//                viewWidthKeys = new int[]{};
                break;
            case Blank.KEY_ABSENT_CEIL:
                viewWidthKeys = new int[]{Blank.KEY_CLASS_BODY, Blank.KEY_CLASS_TOP};
                break;
            default:
                textSizeKeys = new int[]{};
                viewWidthKeys = new int[]{};
                textSizeRewriteMode = RewriteMode.FOR_ALL;
        }
        setTextSize(dims.getTextSize(), textSizeKeys, textSizeRewriteMode);
        setViewWidth(dims.getViewWidth(), viewWidthKeys);
    }

    private void setTextSize(Integer textSize, int[] keys, RewriteMode rewriteMode) {
        if (textSize == null) return;
        switch (rewriteMode) {
            case FOR_ALL:
                for (int key : keys) {
                    dimensionsContainer.findDimensions(key).setTextSize(textSize);
                }
                break;
            case FOR_GREATER:
                for (int key : keys) {
                    Dimensions dims = dimensionsContainer.findDimensions(key);
                    if (dims.getTextSize() == null || dims.getTextSize() > textSize) {
                        dims.setTextSize(textSize);
                    }
                }
                break;
            case FOR_LOWER:
                for (int key : keys) {
                    Dimensions dims = dimensionsContainer.findDimensions(key);
                    if (dims.getTextSize() == null || dims.getTextSize() < textSize) {
                        dims.setTextSize(textSize);
                    }
                }
                break;
        }
    }

    /** Linked widths are all the same: the columns stay in line with their headers. */
    private void setViewWidth(Integer viewWidth, int[] keys) {
        if (viewWidth == null) return;
        for (int key : keys) {
            dimensionsContainer.findDimensions(key).setViewWidth(viewWidth);
        }
    }

    private void setTextStyle(Integer textStyle, int[] keys) {
        if (textStyle == null) return;
        for (int key : keys) {
            dimensionsContainer.findDimensions(key).setTextStyle(textStyle);
        }
    }

    public static enum RewriteMode {FOR_ALL, FOR_GREATER, FOR_LOWER}
}
