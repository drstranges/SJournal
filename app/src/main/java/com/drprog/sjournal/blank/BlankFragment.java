package com.drprog.sjournal.blank;

import android.Manifest;
import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.dialogs.utils.DialogClickListener;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.CalendarSyncUtils;
import com.drprog.sjournal.utils.Constants;
import com.drprog.sjournal.utils.RunUtils;


import java.util.List;

/**
 * Shows the blank of the chosen group, subject and class type, or the summary blank of the
 * group and subject. The dialogs it opens are in {@link BlankDialogs}, what a click on a cell
 * opens in {@link BlankCellClicks}, and the export in {@link BlankExport}.
 * <p>
 * Created by Romka on 17.07.2014.
 */
public class BlankFragment extends Fragment implements DialogClickListener {
    public static final String TAG = "TAG_BLANK_FRAGMENT";
    public static final int CODE_DIALOG_CHOICE_GROUP = 1;
    public static final int CODE_DIALOG_CHOICE_SUBJECT = 2;
    public static final int CODE_DIALOG_CHOICE_CLASS_TYPE = 3;
    public static final int CODE_DIALOG_GROUP_AUD = 4;
    public static final int CODE_DIALOG_SUBJECT_AUD = 5;
    public static final int CODE_DIALOG_CLASS_TYPE_AUD = 6;
    public static final int CODE_DIALOG_CLASS_AUD = 7;
    public static final int CODE_DIALOG_STUDENT_AUD = 8;
    public static final int CODE_DIALOG_MARK_AUD = 9;
    public static final int CODE_DIALOG_IMPORT = 10;
    public static final int CODE_FRAGMENT_BLANK_STYLE = 11;
    public static final int CODE_DIALOG_SUM_ENTRY_AUD = 12;
    public static final int CODE_ADD_CLASS_WITH_ABSENT = 13;
    public static final int CODE_DIALOG_FINAL = 14;

    public static final String KEY_DIALOG_AUD = "KEY_DIALOG_AUD";
    public static final String KEY_DIALOG_CHOICE = "KEY_DIALOG_CHOICE";
    public static final String KEY_DIALOG_CHOICE_SUBJECT = "KEY_DIALOG_CHOICE_SUBJECT";
    public static final String KEY_DIALOG_CHOICE_GROUP = "KEY_DIALOG_CHOICE_GROUP";
    public static final String KEY_DIALOG_CHOICE_CLASS_TYPE = "KEY_DIALOG_CHOICE_CLASS_TYPE";
    public static final String KEY_DIALOG_CLASS_AUD = "KEY_DIALOG_CLASS_AUD";
    public static final String KEY_DIALOG_MARK_AUD = "KEY_DIALOG_MARK_AUD";
    public static final String KEY_DIALOG_IMPORT = "KEY_DIALOG_IMPORT";
    public static final String KEY_FRAGMENT_BLANK_STYLE = "KEY_FRAGMENT_BLANK_STYLE";
    public static final String KEY_DIALOG_SUM_ENTRY_AUD = "KEY_DIALOG_SUM_ENTRY_AUD";


    private static final String KEY_LAST_GST_HANDLER_TITLE = "KEY_LAST_GST_HANDLER_TITLE";
    private static final String KEY_BLANK_SUMMARY = "KEY_BLANK_SUMMARY";
    private static final String KEY_BLANK_FINAL = "KEY_BLANK_FINAL";
    private static final String KEY_AWAITING_CALENDAR_GRANT = "KEY_AWAITING_CALENDAR_GRANT";
    public static final int REQUEST_CODE_CHECK_CALENDAR_PERMISSION = 3001;

    /** The app's system settings were opened to allow the calendar there. */
    private boolean awaitingCalendarGrant;
    private ProgressBar progressBar;
    private LinearLayout topChoiceBar;
    private int topChoiceBarVisibility = View.VISIBLE;

    final BlankSelection selection = new BlankSelection();
    boolean isBlankSummary = false;
    /** The final grades table is shown; not together with {@link #isBlankSummary}. */
    boolean isBlankFinal = false;
    String lastGstHandlerTitle;

    private final BlankDialogs dialogs = new BlankDialogs(this);
    private final FinalDialogs finalDialogs = new FinalDialogs(this);
    private final BlankCellClicks cellClicks = new BlankCellClicks(this, dialogs, finalDialogs);
    private final BlankExport export = new BlankExport(this);
    private final BlankSetup setup = new BlankSetup(this, dialogs);
    private final JournalTabs journalTabs = new JournalTabs(this);

    // Built with the current Activity; the data is loaded in the background, see refreshBlank()
    private Blank blank;
    private BlankData blankData;
    private int loadGeneration;
    private boolean isLoading;

    //============================= Create Fragment ================================================
    private Menu menu;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            restoreSavedInPrefs();
        } else {
            restoreInstanceState(savedInstanceState);
        }

    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        setHasOptionsMenu(true);
        topChoiceBarVisibility = PrefsManager.getInstance(getActivity()).getPrefs()
                .getInt(PrefsManager.PREFS_TOP_CHOICE_PANEL_VISIBILITY, View.VISIBLE);
        if (topChoiceBarVisibility == View.GONE) {
            topChoiceBar.setVisibility(View.GONE);
        }

    }

    @Override
    public void onRequestPermissionsResult(final int requestCode, final String[] permissions, final int[] grantResults) {
        if (requestCode == REQUEST_CODE_CHECK_CALENDAR_PERMISSION) {
            if (grantResults.length == 0) {
                // The request was interrupted (e.g. by a configuration change), not denied.
                // It is requested again in onResume().
            } else if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                calendarSync();
            } else {
                PrefsManager.getInstance(getActivity()).getPrefs()
                        .edit().putBoolean(PrefsManager.PREFS_CALENDAR_SYNC, false).apply();
                // Not silently: the user turned it on, and should know why it is off now
                if (shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
                    RunUtils.showToast(getActivity(), getString(R.string.calendar_sync_permission_denied));
                } else {
                    // Android asks no more (denied twice, or "Don't ask again"): only the
                    // app's page in the system settings can grant it now
                    showCalendarSettingsOffer();
                }
            }
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void showCalendarSettingsOffer() {
        new android.app.AlertDialog.Builder(getActivity())
                .setTitle(R.string.calendar_sync_no_access_title)
                .setMessage(R.string.calendar_sync_no_access_message)
                .setPositiveButton(R.string.calendar_sync_open_settings, (dialog, which) -> {
                    awaitingCalendarGrant = true;
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                             Uri.fromParts("package", getActivity().getPackageName(), null)));
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Back from the system settings: sync is on again if the calendar was allowed there. */
    private void resumeCalendarSyncIfGranted() {
        if (!awaitingCalendarGrant) return;
        awaitingCalendarGrant = false;
        if (getActivity().checkCallingOrSelfPermission(Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED) {
            PrefsManager.getInstance(getActivity()).getPrefs()
                    .edit().putBoolean(PrefsManager.PREFS_CALENDAR_SYNC, true).apply();
        }
    }

    /**
     * Looks for a calendar event happening now in the background, and switches to its blank.
     */
    private void calendarSync() {
        Boolean isSync = PrefsManager.getInstance(getActivity()).getPrefs()
                                                .getBoolean(PrefsManager.PREFS_CALENDAR_SYNC, false);
        if (! isSync) return;


        if (getContext().checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_DENIED) {
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQUEST_CODE_CHECK_CALENDAR_PERMISSION);
            return;
        }

        Boolean isWindow = PrefsManager.getInstance(getActivity()).getPrefs()
                .getBoolean(PrefsManager.PREFS_CALENDAR_SYNC_WINDOW,
                            true);
        final long window = isWindow ? 5 * 60 * 1000 : 0; //5 minutes in milliseconds
        final Context context = getActivity().getApplicationContext();
        BackgroundTasks.execute(() -> {
            SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
            List<StudyGroup> groupList = dbHelper.groups.getAll(null);
            List<StudySubject> subjectList = dbHelper.subjects.getAll(null);
            List<StudyClassType> classTypeList = dbHelper.classTypes.getAll(null);
            return CalendarSyncUtils.syncCalendarEvents(context, window, groupList, subjectList,
                                                        classTypeList);
        }, gstHandler -> {
            if (getView() == null) return;
            if (selectCalendarEventBlank(gstHandler)) refreshBlank();
        }, null);
    }

    /** @return true if the blank of the event is selected now, and was not before */
    private boolean selectCalendarEventBlank(CalendarSyncUtils.GSTHandler gstHandler) {
        if (gstHandler != null && gstHandler.eventTitle != null && (lastGstHandlerTitle == null || !gstHandler.eventTitle.equals(lastGstHandlerTitle))){
            if (!selection.is(gstHandler.groupId, gstHandler.subjectId, gstHandler.classTypeId)) {
                lastGstHandlerTitle = gstHandler.eventTitle;
                selection.set(gstHandler.groupId, gstHandler.subjectId, gstHandler.classTypeId);
                RunUtils.showToast(getActivity(), String.format(getString(R.string.calendar_sync_with_event_complete),gstHandler.eventTitle));
                return true;
            }
        }
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        resumeCalendarSyncIfGranted();
        calendarSync();
        if (blankData == null && !isLoading) refreshBlank();

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        final View rootView = inflater.inflate(R.layout.fragment_blank, container, false);
        assert rootView != null;

        if (savedInstanceState == null) {
            restoreSavedInPrefs();
        } else {
            restoreInstanceState(savedInstanceState);
        }

        Button btnSubjectTypeChoice = (Button) rootView.findViewById(R.id.btn_class_type_choice);
        Button btnSubjectChoice = (Button) rootView.findViewById(R.id.btn_subject_choice);
        Button btnGroupChoice = (Button) rootView.findViewById(R.id.btn_group_choice);

        btnGroupChoice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialogs.showGroupChoiceDialog(null, null);
            }
        });
        btnSubjectChoice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialogs.showSubjectChoiceDialog(null, null);
            }
        });
        btnSubjectTypeChoice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialogs.showClassTypeChoiceDialog(selection.subjectId, selection.groupId);
            }
        });

        progressBar = (ProgressBar) rootView.findViewById(R.id.progressBar);
        topChoiceBar = (LinearLayout) rootView.findViewById(R.id.topChoiceBar);
        setup.bind(rootView);
        journalTabs.bind(rootView);
        blank = new Blank(getActivity(), R.string.fio);


        return rootView;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        blank = null;
        blankData = null;
        setup.unbind();
        journalTabs.unbind();
        // A load still running is for the destroyed views
        loadGeneration++;
        isLoading = false;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        saveStateInPrefs();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        selection.saveTo(outState);
        if (lastGstHandlerTitle != null){
            outState.putString(KEY_LAST_GST_HANDLER_TITLE, lastGstHandlerTitle);
        }
        outState.putBoolean(KEY_BLANK_SUMMARY, isBlankSummary);
        outState.putBoolean(KEY_BLANK_FINAL, isBlankFinal);
        outState.putBoolean(KEY_AWAITING_CALENDAR_GRANT, awaitingCalendarGrant);
        export.saveTo(outState);
        setup.saveTo(outState);
        saveStateInPrefs();
    }

    private void restoreInstanceState(Bundle savedInstanceState) {
        if (savedInstanceState == null) return;
        isBlankSummary = savedInstanceState.getBoolean(KEY_BLANK_SUMMARY, isBlankSummary);
        isBlankFinal = savedInstanceState.getBoolean(KEY_BLANK_FINAL, isBlankFinal);
        awaitingCalendarGrant = savedInstanceState.getBoolean(KEY_AWAITING_CALENDAR_GRANT);
        export.restoreFrom(savedInstanceState);
        setup.restoreFrom(savedInstanceState);
        if (selection.isEmpty()) {
            selection.restoreFrom(savedInstanceState);
            if (savedInstanceState.containsKey(KEY_LAST_GST_HANDLER_TITLE)) {
                lastGstHandlerTitle = savedInstanceState.getString(KEY_LAST_GST_HANDLER_TITLE);
            }
        }
    }

    private void restoreSavedInPrefs() {
        selection.restoreFrom(PrefsManager.getInstance(getActivity()).getPrefs());
    }

    private void saveStateInPrefs() {
        selection.saveTo(PrefsManager.getInstance(getActivity()).getPrefs());
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.blank, menu);
        this.menu = menu;
        updateBlankTypeMenuItem();
        updateChoiceMenuItems();
        menu.findItem(R.id.menu_journal_tabs).setChecked(journalTabs.isShown());
        // The blank may have loaded before the menu was made, or the menu is made again
        if (blankData != null) refreshSemester(null);
    }

    @Override
    public void onPrepareOptionsMenu(Menu menu) {
        super.onPrepareOptionsMenu(menu);
        // Always shown, so that it's known where the hidden are; they are those of a group
        MenuItem hidden = menu.findItem(R.id.menu_student_hidden);
        if (hidden != null) hidden.setEnabled(selection.groupId != null);
    }

    /**
     * On a phone the group, subject and class type are in the action bar only while the choice
     * bar is hidden: it has room for little else.
     */
    private void updateChoiceMenuItems() {
        if (menu == null) return;
        boolean visible = getResources().getBoolean(R.bool.choice_menu_items_with_choice_bar)
                || topChoiceBar.getVisibility() == View.GONE;
        menu.findItem(R.id.menu_blank_group_select).setVisible(visible);
        menu.findItem(R.id.menu_blank_subject_select).setVisible(visible);
        menu.findItem(R.id.menu_blank_class_type_select).setVisible(visible);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        final int itemId = item.getItemId();
        if (itemId == R.id.menu_blank_panel_show) {
            // Only shows or hides the choice bar: what is open stays
            showChoicePanel();
            return true;
        }
        if (itemId == R.id.menu_journal_tabs) {
            journalTabs.setShown(!journalTabs.isShown());
            return true;
        }
        if (!BLANK_MENU_ITEMS.contains(itemId)) return super.onOptionsItemSelected(item);
        // The choice panels and the style editor itself close it after asking
        boolean closesStyle = itemId != R.id.menu_blank_group_select
                && itemId != R.id.menu_blank_subject_select
                && itemId != R.id.menu_blank_class_type_select
                && itemId != R.id.menu_blank_style;
        if (closesStyle) {
            BlankStyleFragment.whenLeaving(getFragmentManager(), () -> {
                if (getView() == null) return;
                getFragmentManager()
                        .popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                onMenuItem(itemId);
            });
        } else {
            onMenuItem(itemId);
        }
        return true;
    }

    private static final List<Integer> BLANK_MENU_ITEMS = java.util.Arrays.asList(
            R.id.menu_blank_group_select, R.id.menu_blank_subject_select,
            R.id.menu_blank_class_type_select, R.id.menu_blank_type_select,
            R.id.menu_blank_final,
            R.id.menu_semester_select, R.id.menu_blank_add_class_absents_select,
            R.id.menu_group_add, R.id.menu_group_update, R.id.menu_group_delete,
            R.id.menu_subject_add, R.id.menu_subject_update, R.id.menu_subject_delete,
            R.id.menu_class_type_add, R.id.menu_class_type_update, R.id.menu_class_type_delete,
            R.id.menu_student_add, R.id.menu_student_update, R.id.menu_student_delete,
            R.id.menu_student_import, R.id.menu_student_hidden, R.id.menu_blank_style, R.id.menu_export_img,
            R.id.menu_export_csv);

    private void onMenuItem(int itemId) {
        if (itemId == R.id.menu_blank_group_select) {
            dialogs.showGroupChoiceDialog(null, null);
        } else if (itemId == R.id.menu_blank_subject_select) {
            dialogs.showSubjectChoiceDialog(null, null);
        } else if (itemId == R.id.menu_blank_class_type_select) {
            dialogs.showClassTypeChoiceDialog(selection.subjectId, selection.groupId);
        } else if (itemId == R.id.menu_blank_type_select) {
            toggleBlankType();
        } else if (itemId == R.id.menu_blank_final) {
            showFinalGrades();
        } else if (itemId == R.id.menu_semester_select) {
            showSemesterSelectDialog();
        } else if (itemId == R.id.menu_blank_add_class_absents_select) {
            dialogs.showAbsentsSelectDialog();
        } else if (itemId == R.id.menu_group_add) {
            dialogs.showGroupAUDDialog(BaseAUDDialog.DIALOG_ADD);
        } else if (itemId == R.id.menu_group_update) {
            dialogs.showGroupAUDDialog(BaseAUDDialog.DIALOG_UPDATE);
        } else if (itemId == R.id.menu_group_delete) {
            dialogs.showGroupAUDDialog(BaseAUDDialog.DIALOG_DELETE);
        } else if (itemId == R.id.menu_subject_add) {
            dialogs.showSubjectAUDDialog(BaseAUDDialog.DIALOG_ADD);
        } else if (itemId == R.id.menu_subject_update) {
            dialogs.showSubjectAUDDialog(BaseAUDDialog.DIALOG_UPDATE);
        } else if (itemId == R.id.menu_subject_delete) {
            dialogs.showSubjectAUDDialog(BaseAUDDialog.DIALOG_DELETE);
        } else if (itemId == R.id.menu_class_type_add) {
            dialogs.showClassTypeAUDDialog(BaseAUDDialog.DIALOG_ADD);
        } else if (itemId == R.id.menu_class_type_update) {
            dialogs.showClassTypeAUDDialog(BaseAUDDialog.DIALOG_UPDATE);
        } else if (itemId == R.id.menu_class_type_delete) {
            dialogs.showClassTypeAUDDialog(BaseAUDDialog.DIALOG_DELETE);
        } else if (itemId == R.id.menu_student_add) {
            dialogs.showStudentAUDDialog(BaseAUDDialog.DIALOG_ADD, null, selection.groupId);
        } else if (itemId == R.id.menu_student_update) {
            dialogs.showStudentAUDDialog(BaseAUDDialog.DIALOG_UPDATE, null, null);
        } else if (itemId == R.id.menu_student_delete) {
            dialogs.showStudentAUDDialog(BaseAUDDialog.DIALOG_DELETE, null, null);
        } else if (itemId == R.id.menu_student_import) {
            dialogs.showImportDialog();
        } else if (itemId == R.id.menu_student_hidden) {
            dialogs.showHiddenStudentsDialog();
        } else if (itemId == R.id.menu_blank_style) {
            dialogs.showBlankStyleFragment();
        } else if (itemId == R.id.menu_export_img) {
            if (!RunUtils.showMessageIfFree(getFragmentManager())) {
                export.exportImg(selection, blankType());
            }
        } else if (itemId == R.id.menu_export_csv) {
            if (!RunUtils.showMessageIfFree(getFragmentManager())) {
                export.exportCsv(selection, blankType());
            }
        }
    }

    //============================= Refresh/Draw Blank =============================================

    private void showChoicePanel() {
        if (topChoiceBar.getVisibility() != View.GONE) {
            topChoiceBarVisibility = View.GONE;
        } else {
            topChoiceBarVisibility = View.VISIBLE;
        }
        topChoiceBar.setVisibility(topChoiceBarVisibility);
        updateChoiceMenuItems();
        SharedPreferences.Editor editor = PrefsManager.getInstance(
                getActivity()).getPrefs().edit();
        editor.putInt(PrefsManager.PREFS_TOP_CHOICE_PANEL_VISIBILITY, topChoiceBarVisibility);
        editor.apply();
    }

    public LinearLayout clearBlank() {

        LinearLayout blankLayout = (LinearLayout) getActivity().findViewById(R.id.blankLayout);
        if (blankLayout != null) { blankLayout.removeAllViews(); }
        return blankLayout;
    }

    private void refreshMark(BlankTagHandler tagHandler) {
        LinearLayout blankLayout = (LinearLayout) getActivity().findViewById(R.id.blankLayout);
        if (blankLayout == null) return;
        // Look the cell up in the current layout: the handler may come from a restored dialog
        // state (no view) or hold a view of the Activity destroyed on rotation
        TextView targetView = findCell(blankLayout, tagHandler);
        if (targetView == null) {
            refreshBlank();
            return;
        }

        if (tagHandler.getCeilType() == BlankTagHandler.CeilType.SYMBOL) {
            int iPref = Integer.valueOf(PrefsManager.getInstance(getActivity()).getPrefs()
                                                .getString(PrefsManager.PREFS_BLANK_SYMBOL_FORMAT,
                                                           "0"));
            Blank.setTextByPrefs(targetView, targetView.getWidth(), iPref, tagHandler.getText());
        } else { targetView.setText(tagHandler.getText()); }
        targetView.setTag(tagHandler);
        targetView = findCell(blankLayout, new BlankTagHandler(
                BlankTagHandler.CeilType.ABSENT_ROW_CEIL, tagHandler.getClassId(), -1L, null));
        if (targetView == null) return;
        targetView.setText(String.valueOf(SQLiteJournalHelper.getWritableInstance(getActivity()).marks
                                                  .getAbsentNumInClass(selection.groupId,tagHandler.getClassId())));
    }

    /**
     * The cell with this tag. Not findViewWithTag: a tap copies the cell's tag to the blank
     * layout itself, which findViewWithTag would return first.
     */
    private static TextView findCell(ViewGroup parent, BlankTagHandler tag) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof TextView && tag.equals(child.getTag())) return (TextView) child;
            if (child instanceof ViewGroup) {
                TextView cell = findCell((ViewGroup) child, tag);
                if (cell != null) return cell;
            }
        }
        return null;
    }

    /**
     * Shows the restored data: the same journal if it is there, else the one of the latest
     * class.
     */
    public void onDatabaseRestored() {
        if (getView() == null) return;
        final Context context = getActivity().getApplicationContext();
        final BlankSelection shown = new BlankSelection();
        shown.set(selection.groupId, selection.subjectId, selection.classTypeId);
        BackgroundTasks.execute(
                () -> BlankSelection.afterRestore(SQLiteJournalHelper.getWritableInstance(context),
                                                  shown),
                chosen -> {
                    if (getView() == null) return;
                    if (chosen != null) {
                        selection.set(chosen.groupId, chosen.subjectId, chosen.classTypeId);
                        setup.clearPending();
                    }
                    refreshBlank();
                },
                e -> refreshBlank());
    }

    /** Reloads the blank from the DB in the background, then draws it. */
    public void refreshBlank() {
        if (getView() == null) return;
        clearBlank();
        progressBar.setVisibility(View.VISIBLE);
        final int generation = ++loadGeneration;
        isLoading = true;
        final Context context = getActivity().getApplicationContext();
        final Long groupId = selection.groupId;
        final Long subjectId = selection.subjectId;
        final Long classTypeId = selection.classTypeId;
        final BlankData.Type type = blankType();
        BackgroundTasks.execute(
                () -> BlankData.load(context, groupId, subjectId, classTypeId, type),
                data -> {
                    if (generation != loadGeneration) return; // a newer load or no views
                    isLoading = false;
                    blankData = data;
                    // Here, not in showBlank(): the style editor redraws the blank at each change
                    journalTabs.show(data != null);
                    showBlank(null);
                },
                e -> {
                    if (generation != loadGeneration) return;
                    isLoading = false;
                    progressBar.setVisibility(View.GONE);
                    RunUtils.showToast(getActivity(), R.string.error);
                });
    }

    /** Redraws the loaded blank with a style being edited, without reloading it. */
    public void refreshBlank(List<Dimensions> dimensionsList) {
        if (blankData == null) return;
        showBlank(dimensionsList);
    }

    /**
     * Builds the views of the loaded blank on the main thread.
     *
     * @param dimensionsList a style to use instead of the saved one, or null
     */
    private void showBlank(List<Dimensions> dimensionsList) {
        progressBar.setVisibility(View.GONE);
        LinearLayout blankLayout = clearBlank();
        showSetup(blankData);
        if (blankLayout == null || blankData == null) return;
        // While the style editor has changes not saved, the blank shows them
        if (dimensionsList == null) {
            dimensionsList = BlankStyleFragment.editedStyle(getFragmentManager());
        }
        LinearLayout data = blankData.draw(blank, dimensionsList);
        export.exportIfPicked(data, selection, blankType());
        blankLayout.addView(data);
        data.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BlankStyleFragment frag = (BlankStyleFragment) getFragmentManager()
                        .findFragmentByTag(BlankStyleFragment.TAG);
                if (frag != null && frag.isVisible()) {
                    frag.btnClickListener.onClick(v);
                } else {
                    cellClicks.onBlankClick(v);
                }
            }
        });
        data.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                Fragment frag = getFragmentManager().findFragmentByTag(BlankStyleFragment.TAG);
                if (frag == null || !frag.isVisible()) {
                    cellClicks.onBlankLongClick(v);
                }
                return false;
            }
        });
        refreshSemester(null);
    }


    /**
     * Shows the setup checklist while no blank is chosen, with the choice bar it goes with even
     * if it was hidden; or the card of a blank with nothing in it yet.
     */
    private void showSetup(BlankData data) {
        setup.show(data);
        topChoiceBar.setVisibility(data == null ? View.VISIBLE : topChoiceBarVisibility);
        updateChoiceMenuItems();
    }

    /** Opens a journal, as a journal tab does. */
    void openJournal(final long groupId, final long subjectId, final long classTypeId) {
        BlankStyleFragment.whenLeaving(getFragmentManager(), () -> {
            if (getView() == null) return;
            // The choice panels and dialogs are for the journal left
            getFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            selection.set(groupId, subjectId, classTypeId);
            setup.clearPending();
            refreshBlank();
        });
    }

    //============================= Blank type and semester ========================================

    /** What the blank shows: the marks, the rating or the final grades. */
    BlankData.Type blankType() {
        return isBlankFinal ? BlankData.Type.FINAL
                : isBlankSummary ? BlankData.Type.SUMMARY : BlankData.Type.CLASSES;
    }

    private void setBlankType(BlankData.Type type) {
        isBlankSummary = type == BlankData.Type.SUMMARY;
        isBlankFinal = type == BlankData.Type.FINAL;
        updateBlankTypeMenuItem();
    }

    /** The blank as it was loaded, or null. */
    BlankData blankData() {
        return blankData;
    }

    /** From the marks to the rating; from the rating or the final grades to the marks. */
    private void toggleBlankType() {
        getFragmentManager()
                .popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        setBlankType(blankType() == BlankData.Type.CLASSES ? BlankData.Type.SUMMARY
                             : BlankData.Type.CLASSES);
        refreshBlank();
    }

    private void showFinalGrades() {
        getFragmentManager()
                .popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        if (selection.groupId == null || selection.subjectId == null) {
            RunUtils.showToast(getActivity(), R.string.toast_blank_not_selected);
            return;
        }
        setBlankType(BlankData.Type.FINAL);
        refreshBlank();
    }

    /** Offers the other blank type. */
    private void updateBlankTypeMenuItem() {
        if (menu == null) return;
        MenuItem menuItem = menu.findItem(R.id.menu_blank_type_select);
        if (isBlankSummary || isBlankFinal) {
            menuItem.setTitle(R.string.menu_blank_type_classes);
            menuItem.setIcon(R.drawable.ic_menu_sheet);
        } else {
            menuItem.setTitle(R.string.menu_blank_type_summary);
            menuItem.setIcon(R.drawable.ic_menu_summary);
        }
    }

    private void refreshSemester(Integer newSemester) {
        if (menu == null) return;
        MenuItem menuItem = menu.findItem(R.id.menu_semester_select);
        if (selection.groupId != null) {
            SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
            StudyGroup studyGroup = dbHelper.groups.get(selection.groupId);
            if (studyGroup != null) {
                if (newSemester != null) {
                    studyGroup.setSemester(newSemester);
                    dbHelper.groups.update(studyGroup.getId(), studyGroup);
                    refreshBlank();
                }
                menuItem.setVisible(true);
                menuItem.setTitle(
                        getString(R.string.menu_semester_format, studyGroup.getSemester()));
                return;
            }
        }
        menuItem.setVisible(false);

    }

    private void showSemesterSelectDialog() {
        if (selection.groupId == null) return;
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        StudyGroup studyGroup = dbHelper.groups.get(selection.groupId);
        if (studyGroup == null) return;
        final NumberPicker numberPicker = new NumberPicker(getActivity());
        numberPicker.setMinValue(1);
        numberPicker.setMaxValue(12);
        numberPicker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        DialogInterface.OnClickListener okClickListener = new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                refreshSemester(numberPicker.getValue());
            }
        };
        RunUtils.getAlertDialog(getActivity(), android.R.drawable.ic_dialog_info,
                                R.string.dialog_semester_choice_title, null, true, true,
                                okClickListener, null, null, numberPicker).show();
        numberPicker.setValue(studyGroup.getSemester());

    }

    //============================= onDialogResult =================================================

    private void requestChoiceLogic(int requestCode, Bundle bundle) {
        Long subjectId = null;
        Long groupId = null;
        Long classTypeId = null;
        if (bundle.containsKey(Constants.KEY_SUBJECT_ID)) {
            subjectId = bundle.getLong(Constants.KEY_SUBJECT_ID);
        }
        if (bundle.containsKey(Constants.KEY_GROUP_ID)) {
            groupId = bundle.getLong(Constants.KEY_GROUP_ID);
        }
        if (bundle.containsKey(Constants.KEY_CLASS_TYPE_ID)) {
            classTypeId = bundle.getLong(Constants.KEY_CLASS_TYPE_ID);
        }
        // The class type panel has the Rating and the Final grades too: a class type opens
        // the marks
        BlankData.Type type = null;
        if (requestCode == CODE_DIALOG_CHOICE_CLASS_TYPE) {
            boolean summary = bundle.getBoolean(ClassTypeChoiceFragment.KEY_RATING, false)
                    || bundle.getBoolean(ClassTypeChoiceFragment.KEY_FINAL, false);
            type = bundle.getBoolean(ClassTypeChoiceFragment.KEY_FINAL, false)
                    ? BlankData.Type.FINAL
                    : summary ? BlankData.Type.SUMMARY : BlankData.Type.CLASSES;
            // The rating of the journal shown keeps its class type, to go back to its marks
            Long g = groupId != null ? groupId : setup.pending.groupId;
            Long s = subjectId != null ? subjectId : setup.pending.subjectId;
            if (summary && selection.classTypeId != null && selection.groupId != null
                    && selection.groupId.equals(g) && selection.subjectId.equals(s)) {
                classTypeId = selection.classTypeId;
            }
        }
        // Steps done one at a time add up, e.g. a subject chosen after the group
        setup.addPending(groupId, subjectId, classTypeId);
        BlankSelection chosen = setup.pending;
        if (chosen.isComplete()) {
            getFragmentManager()
                    .popBackStack(KEY_DIALOG_CHOICE, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            selection.set(chosen.groupId, chosen.subjectId, chosen.classTypeId);
            setup.clearPending();
            if (type != null && type != blankType()) setBlankType(type);
            refreshBlank();
        } else {
            dialogs.showChoiceDialog(chosen.subjectId, chosen.groupId, chosen.classTypeId);
        }
    }

    @Override
    public void onDialogResult(int requestCode, DialogResultCode resultCode,
            Bundle bundle) {

        if (resultCode == DialogResultCode.RESULT_OK) {

            if (requestCode == CODE_DIALOG_CHOICE_GROUP || requestCode ==
                    CODE_DIALOG_CHOICE_SUBJECT ||
                    requestCode == CODE_DIALOG_CHOICE_CLASS_TYPE) {
                requestChoiceLogic(requestCode, bundle);
            } else if (requestCode == CODE_DIALOG_MARK_AUD) {
                if (bundle != null &&
                        bundle.containsKey(DialogClickListener.KEY_CALLBACK_BUNDLE_TAG)) {
                    BlankTagHandler tagHandler = (BlankTagHandler) bundle
                            .getSerializable(DialogClickListener.KEY_CALLBACK_BUNDLE_TAG);
                    refreshMark(tagHandler);
                }
            } else {
                refreshBlank();
            }

        } else if (resultCode == DialogResultCode.RESULT_NO) {
            getFragmentManager()
                    .popBackStack(KEY_DIALOG_CHOICE, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == BlankExport.REQUEST_CODE_PICK_CSV_LOCATION) {
            export.onCsvPicked(resultCode, data, selection, blankType());
        } else if (export.onActivityResult(requestCode, resultCode, data)) {
            refreshBlank();
        }
    }
}
