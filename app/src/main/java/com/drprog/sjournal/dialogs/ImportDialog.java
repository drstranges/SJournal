package com.drprog.sjournal.dialogs;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableGroups;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.utils.JournalImporter;
import com.drprog.sjournal.dialogs.utils.BaseDialogFragment;
import com.drprog.sjournal.dialogs.utils.StudentImportListAdapter;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.RunUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Created by Romka on 11.08.2014.
 */
public class ImportDialog extends BaseDialogFragment {
    private static final String TAG = "IMPORT_DIALOG_FRAGMENT";
    private static final String ARG_GROUP_ID = "ARG_GROUP_ID";

    private static final int PICK_FILE = 301;
    private List<Student> studentList;
    private SQLiteJournalHelper dbHelper;
    private StudentImportListAdapter adapterListView;
    private Long argGroupId;
    private Button openFileButton;
    private Spinner spinnerEncoding;
    private Spinner spinnerGroup;
    private ListView listView;
    private Button btnOk;
    // The dialog is retained: an import goes on across rotation
    private boolean isImporting;
    private volatile boolean isImportCancelled;
    private String pendingImportResult;
    private ProgressBar progressBar;


    public static ImportDialog newInstance(Fragment callback, Integer requestCode, Long groupId) {
        ImportDialog dialog = new ImportDialog();
        if (callback != null && requestCode != null) {
            dialog.setTargetFragment(callback, requestCode);
        }
        if (groupId != null) {
            Bundle bundle = new Bundle();
            bundle.putLong(ARG_GROUP_ID, groupId);
            dialog.setArguments(bundle);
        }
        return dialog;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            if (getArguments().containsKey(ARG_GROUP_ID)) {
                argGroupId = getArguments().getLong(ARG_GROUP_ID);
            }
        }

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {

        if (getDialog() != null) {
            getDialog().setTitle(R.string.dialog_import_students_title);
        }
        final View v = inflater.inflate(R.layout.dialog_import, container);
        openFileButton = (Button) v.findViewById(R.id.openFileButton);
        openFileButton.setOnClickListener(view -> pickFile());
        spinnerEncoding = (Spinner) v.findViewById(R.id.spinner2);
        spinnerGroup = (Spinner) v.findViewById(R.id.spinner3);
        listView = (ListView) v.findViewById(R.id.listView);
        btnOk = (Button) v.findViewById(R.id.button_ok);
        TextView emptyViewList = (TextView) v.findViewById(R.id.emptyList);
        listView.setEmptyView(emptyViewList);
        TextView emptyViewGroup = (TextView) v.findViewById(R.id.emptyGroup);
        spinnerGroup.setEmptyView(emptyViewGroup);
        progressBar = (ProgressBar) v.findViewById(R.id.progressBar);
        return v;
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        setRetainInstance(true);

        ArrayAdapter<String> adapterEncoding =
                new ArrayAdapter<String>(getActivity(), android.R.layout.simple_spinner_item,
                                         getActivity().getResources()
                                                 .getStringArray(R.array.encoding));
        adapterEncoding.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerEncoding.setAdapter(adapterEncoding);

        dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        List<StudyGroup> groupList = dbHelper.groups.getAll(TableGroups.KEY_CODE);
        ArrayAdapter<StudyGroup> adapterGroup =
                new ArrayAdapter<StudyGroup>(getActivity(), android.R.layout.simple_spinner_item,
                                             groupList);
        adapterGroup.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGroup.setAdapter(adapterGroup);
        int pos = getJournalItemPos(argGroupId, groupList);
        if (pos >= 0) spinnerGroup.setSelection(pos);

        if (studentList == null) { studentList = new ArrayList<Student>(); }
        adapterListView = new StudentImportListAdapter(getActivity(), studentList);
        listView.setAdapter(adapterListView);

        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                asyncDoImport();
                //showImportAlertDialog();
            }
        });

        if (studentList != null && !studentList.isEmpty()) {
            btnOk.setEnabled(true);
            if (isImporting) {
                preImportExecute();
            }
        }

    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PICK_FILE && resultCode == Activity.RESULT_OK) {
            if (data != null) {
                Uri uri = data.getData();
                analyzeFileForImport(uri);
            }
        }
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/*");

        startActivityForResult(intent, PICK_FILE);
    }

    private void analyzeFileForImport(Uri fileUri) {
        clearLists();

        String charsetName = (String) spinnerEncoding.getSelectedItem();
        if (charsetName == null) charsetName = "UTF-8";

        progressBar.setIndeterminate(true);
        final String charset = charsetName;
        BackgroundTasks.execute(
                () -> JournalImporter.importStudentsFromFile(fileUri, charset),
                students -> {
                    if (getView() == null) return;
                    progressBar.setIndeterminate(false);
                    refreshListView(students);
                }, null);
    }

    private void clearLists() {
        if (studentList != null) {
            studentList.clear();
        }
        ListAdapter oldAdapter = listView.getAdapter();
        if (oldAdapter != null) {
            ((StudentImportListAdapter) oldAdapter).clear();
        }
        btnOk.setEnabled(false);
    }

    private void refreshListView(List<Student> studentList) {
        this.studentList = studentList;

        if (listView.getAdapter() == null) {
            adapterListView = new StudentImportListAdapter(getActivity(), this.studentList);
        } else {
            adapterListView = ((StudentImportListAdapter) listView.getAdapter());
        }
        adapterListView.setStudentList(this.studentList);
        adapterListView.notifyDataSetChanged();

        if (studentList.isEmpty()) {
            btnOk.setEnabled(false);
            RunUtils.showToast(getActivity(), R.string.dialog_import_data_empty);
        } else {
            btnOk.setEnabled(true);
        }
    }

//    private void showImportAlertDialog() {
//        AlertDialog.Builder adb = new AlertDialog.Builder(getActivity());
//        adb.setIcon(android.R.drawable.ic_dialog_info);
//        adb.setTitle(R.string.dialog_import_students_request_title);
//        adb.setMessage(R.string.dialog_import_students_request_message);
//        adb.setPositiveButton(android.R.string.ok,this);
//        adb.setNegativeButton(android.R.string.cancel,null);
//        adb.show();
//    }


    private void asyncDoImport() {
        Object o = spinnerGroup.getSelectedItem();
        if (o == null) {
            RunUtils.showToast(getActivity(), R.string.dialog_import_group_not_selected);
            return;
        }
        final long groupId = ((StudyGroup) o).getId();
        if (isImporting) return;
        isImporting = true;
        isImportCancelled = false;
        preImportExecute();

        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        final List<Student> students = studentList;
        final String resultFormat = getString(R.string.dialog_result_format);
        final String errorText = getString(R.string.error);
        BackgroundTasks.execute(() -> {
            try {
                ImportResult result = importStudents(dbHelper, students, groupId,
                                                     new ImportProgress() {
                    @Override
                    public boolean isCancelled() {
                        return isImportCancelled;
                    }

                    @Override
                    public void onProgress(int processed) {
                        BackgroundTasks.postToMain(() -> {
                            if (getView() != null) progressBar.setProgress(processed);
                        });
                    }
                });
                return String.format(resultFormat, result.numImported, students.size(),
                                     result.numGeneratedId);
            } catch (SQLException e) {
                e.printStackTrace();
                return errorText;
            }
        }, this::onImportFinished, null);
    }

    private void onImportFinished(String result) {
        isImporting = false;
        if (isImportCancelled) return;
        if (isResumed()) {
            spinnerGroup.setEnabled(true);
            spinnerEncoding.setEnabled(true);
            openFileButton.setEnabled(true);
            postImportExecute(result);
        } else {
            // Rotating or in background: show it when the dialog is back
            pendingImportResult = result;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (pendingImportResult != null) {
            String result = pendingImportResult;
            pendingImportResult = null;
            postImportExecute(result);
        }
    }

    private void preImportExecute() {
        progressBar.setIndeterminate(false);
        progressBar.setMax(studentList.size());
        spinnerGroup.setEnabled(false);
        spinnerEncoding.setEnabled(false);
        openFileButton.setEnabled(false);
        listView.setVisibility(View.GONE);
        btnOk.setVisibility(View.GONE);
        if (getDialog() != null) { getDialog().setCanceledOnTouchOutside(false); }
    }

    private void postImportExecute(String s) {
        showResultDialog(s);
        sendCallbackOk();
        dismiss();
    }

    private void showResultDialog(String s) {
        AlertDialog.Builder adb = new AlertDialog.Builder(getActivity());
        adb.setIcon(android.R.drawable.ic_dialog_info);
        adb.setTitle(R.string.dialog_import_successful);
        adb.setMessage(s);
        adb.setPositiveButton(android.R.string.ok, null);
        adb.show();
    }

    @Override
    public void onDestroyView() {
        if (getDialog() != null && getRetainInstance()) { getDialog().setDismissMessage(null); }
        super.onDestroyView();
    }

    @Override
    public void onCancel(DialogInterface dialog) {
        super.onCancel(dialog);
        if (isImporting) isImportCancelled = true;
    }

    interface ImportProgress {
        boolean isCancelled();

        void onProgress(int processed);
    }

    static class ImportResult {
        int numImported;
        int numGeneratedId;
    }

    /**
     * Adds the valid students that are not in the DB yet to the group, in one transaction.
     * If cancelled, keeps the students added so far.
     *
     * @throws SQLException if the DB fails; nothing is imported then
     */
    static ImportResult importStudents(SQLiteJournalHelper dbHelper, List<Student> students,
            long groupId, ImportProgress progress) {
        ImportResult result = new ImportResult();
        dbHelper.setFrozenOn(TAG);
        try {
            SQLiteDatabase db = dbHelper.getWritableDatabase();
            db.beginTransaction();
            try {
                for (int pos = 0; pos < students.size(); pos++) {
                    if (progress.isCancelled()) break;
                    Student student = students.get(pos);
                    if (student.isValid() == Student.CODE_VALID
                            && !dbHelper.students.exists(student.getId())) {
                        long studentId = dbHelper.students.insert(student);
                        if (studentId != -1) {
                            if (dbHelper.students.insertStudentInGroup(studentId, groupId) != -1) {
                                result.numImported++;
                                if (student.getId() == null) result.numGeneratedId++;
                            } else {
                                // Don't leave a student without a group
                                dbHelper.students.delete(studentId);
                            }
                        }
                    }
                    progress.onProgress(pos + 1);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            dbHelper.setFrozenOff(TAG);
        }
        return result;
    }
}
