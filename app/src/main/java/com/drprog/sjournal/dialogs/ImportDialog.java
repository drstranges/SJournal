package com.drprog.sjournal.dialogs;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableGroups;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.utils.JournalImporter;
import com.drprog.sjournal.db.utils.SQLBaseTable;
import com.drprog.sjournal.dialogs.utils.BaseDialogFragment;
import com.drprog.sjournal.dialogs.utils.StudentImportListAdapter;
import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.RunUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Created by Romka on 11.08.2014.
 */
public class ImportDialog extends BaseDialogFragment {
    private static final String TAG = "IMPORT_DIALOG_FRAGMENT";
    private static final String ARG_GROUP_ID = "ARG_GROUP_ID";

    private static final int PICK_FILE = 301;
    /** How long typing pauses before the list is read again. */
    static final long EDIT_DELAY_MS = 400;

    // The dialog is retained: these outlive its views, e.g. on rotation
    private List<Student> studentList = new ArrayList<Student>();
    private int[] statuses = new int[0];
    private Long argGroupId;
    private Long selectedGroupId;
    private Uri fileUri;
    /** In the "encoding" array; -1 until the dialog is first shown. */
    private int encodingPos = -1;
    /** Only the latest reading of the list is shown. */
    private int readingNumber;
    /** A file is being read: its text will replace the text box's, which is locked meanwhile. */
    private boolean readingFile;
    private boolean isImporting;
    private volatile boolean isImportCancelled;
    private String pendingImportResult;

    private StudentImportListAdapter adapterListView;
    private Button pasteButton;
    private Button openFileButton;
    private EditText importText;
    private View encodingRow;
    private Spinner spinnerEncoding;
    private Spinner spinnerGroup;
    private TextView summary;
    private ListView listView;
    private Button btnOk;
    private ProgressBar progressBar;
    private final Runnable readEditedText = this::readText;
    private boolean settingText;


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
        selectedGroupId = argGroupId;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {

        if (getDialog() != null) {
            getDialog().setTitle(R.string.dialog_import_students_title);
        }
        final View v = inflater.inflate(R.layout.dialog_import, container);
        pasteButton = (Button) v.findViewById(R.id.pasteButton);
        pasteButton.setOnClickListener(view -> paste());
        openFileButton = (Button) v.findViewById(R.id.openFileButton);
        openFileButton.setOnClickListener(view -> pickFile());
        importText = (EditText) v.findViewById(R.id.importText);
        encodingRow = v.findViewById(R.id.encodingRow);
        spinnerEncoding = (Spinner) v.findViewById(R.id.spinner2);
        spinnerGroup = (Spinner) v.findViewById(R.id.spinner3);
        summary = (TextView) v.findViewById(R.id.importSummary);
        listView = (ListView) v.findViewById(R.id.listView);
        btnOk = (Button) v.findViewById(R.id.button_ok);
        TextView emptyViewList = (TextView) v.findViewById(R.id.emptyList);
        listView.setEmptyView(emptyViewList);
        TextView emptyViewGroup = (TextView) v.findViewById(R.id.emptyGroup);
        spinnerGroup.setEmptyView(emptyViewGroup);
        progressBar = (ProgressBar) v.findViewById(R.id.progressBar);
        // As Back: an import going on stops
        v.findViewById(R.id.button_cancel).setOnClickListener(view -> {
            if (getDialog() != null) getDialog().cancel();
        });
        return v;
    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        // Restores the text before the listener below is there
        super.onActivityCreated(savedInstanceState);
        setRetainInstance(true);

        String[] encodings = getActivity().getResources().getStringArray(R.array.encoding);
        if (encodingPos < 0) {
            encodingPos = Math.max(0, Arrays.asList(encodings)
                    .indexOf(getString(R.string.import_encoding_default)));
        }
        ArrayAdapter<String> adapterEncoding =
                new ArrayAdapter<String>(getActivity(), R.layout.item_spinner_plain, encodings);
        adapterEncoding.setDropDownViewResource(R.layout.item_spinner_plain);
        spinnerEncoding.setAdapter(adapterEncoding);
        spinnerEncoding.setSelection(encodingPos);
        spinnerEncoding.setOnItemSelectedListener(new OnSelected(position -> {
            // Another encoding: read the file again
            if (position == encodingPos) return;
            encodingPos = position;
            if (fileUri != null) readFile();
        }));
        encodingRow.setVisibility(fileUri != null ? View.VISIBLE : View.GONE);

        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        final List<StudyGroup> groupList = dbHelper.groups.getAll(SQLBaseTable.alphabetically(TableGroups.KEY_CODE));
        ArrayAdapter<StudyGroup> adapterGroup =
                new ArrayAdapter<StudyGroup>(getActivity(), R.layout.item_spinner_plain,
                                             groupList);
        adapterGroup.setDropDownViewResource(R.layout.item_spinner_plain);
        spinnerGroup.setAdapter(adapterGroup);
        int pos = getJournalItemPos(selectedGroupId, groupList);
        if (pos >= 0) spinnerGroup.setSelection(pos);
        spinnerGroup.setOnItemSelectedListener(new OnSelected(position -> {
            // Who is already in the group changes
            Long groupId = groupList.get(position).getId();
            if (groupId.equals(selectedGroupId)) return;
            selectedGroupId = groupId;
            // Not until the list is read again: its statuses are of the group before
            btnOk.setEnabled(false);
            if (readingFile) {
                readFile();
            } else if (importText.length() > 0) {
                readText();
            }
        }));

        adapterListView = new StudentImportListAdapter(getActivity(), studentList);
        adapterListView.setStudentList(studentList, statuses);
        listView.setAdapter(adapterListView);
        showSummary();

        importText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Not an edit: the file's text being set, or, while a file is read (the box is
                // locked then), the text restored after a rotation. It would drop the file
                if (settingText || readingFile) return;
                // Not the list being imported any more
                readingNumber++;
                btnOk.setEnabled(false);
                importText.removeCallbacks(readEditedText);
                importText.postDelayed(readEditedText, EDIT_DELAY_MS);
            }
        });

        btnOk.setOnClickListener(v -> asyncDoImport());

        if (isImporting) {
            preImportExecute();
        } else if (readingFile) {
            // Rotated while a file was being read: its text had no views to go to
            readFile();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PICK_FILE && resultCode == Activity.RESULT_OK) {
            if (data != null && data.getData() != null) {
                fileUri = data.getData();
                readFile();
            }
        }
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/*");

        startActivityForResult(intent, PICK_FILE);
    }

    /** Puts the clipboard's text where the cursor is, on a line of its own. */
    private void paste() {
        ClipboardManager clipboard =
                (ClipboardManager) getActivity().getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = clipboard != null ? clipboard.getPrimaryClip() : null;
        CharSequence text = clip != null && clip.getItemCount() > 0
                ? clip.getItemAt(0).coerceToText(getActivity()) : null;
        if (text == null || text.toString().trim().isEmpty()) {
            RunUtils.showToast(getActivity(), R.string.import_clipboard_empty);
            return;
        }
        // The text is not the file's any more
        fileUri = null;
        encodingRow.setVisibility(View.GONE);

        Editable editable = importText.getText();
        int start = Math.max(0, Math.min(importText.getSelectionStart(),
                                         importText.getSelectionEnd()));
        int end = Math.max(start, Math.max(importText.getSelectionStart(),
                                           importText.getSelectionEnd()));
        String insert = text.toString();
        if (start > 0 && editable.charAt(start - 1) != '\n') insert = "\n" + insert;
        if (end < editable.length() && editable.charAt(end) != '\n' && !insert.endsWith("\n")) {
            insert += "\n";
        }
        editable.replace(start, end, insert);
        readText();
    }

    /** Reads the file into the text box and lists its students. */
    private void readFile() {
        // An edit waiting to be read would make this reading stale, and the file be dropped
        importText.removeCallbacks(readEditedText);
        clearLists();
        encodingRow.setVisibility(View.VISIBLE);
        String charsetName = (String) spinnerEncoding.getSelectedItem();
        if (charsetName == null) charsetName = "UTF-8";

        showReadingFile(true);
        final int number = ++readingNumber;
        final String charset = charsetName;
        final Uri uri = fileUri;
        final Long groupId = selectedGroupId;
        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        BackgroundTasks.execute(() -> {
            String text;
            try {
                text = JournalImporter.readText(uri, charset);
            } catch (IOException e) {
                text = "";
            }
            return new Preview(text, dbHelper, groupId);
        }, preview -> {
            // Stale: a newer reading of the file shows it. No views: it is read again with them
            if (getView() == null || number != readingNumber) return;
            showReadingFile(false);
            settingText = true;
            importText.setText(preview.text);
            settingText = false;
            showPreview(preview);
            if (preview.students.isEmpty()) {
                RunUtils.showToast(getActivity(), R.string.dialog_import_data_empty);
            }
        }, null);
    }

    /**
     * The progress bar while a file is read. The text box and Paste are locked then: the
     * file's text replaces the box's, and an edit would only make the reading stale.
     */
    private void showReadingFile(boolean reading) {
        readingFile = reading;
        progressBar.setIndeterminate(reading);
        progressBar.setVisibility(reading ? View.VISIBLE : View.GONE);
        importText.setEnabled(!reading);
        pasteButton.setEnabled(!reading);
    }

    /** Lists the students of the text box. */
    private void readText() {
        if (getView() == null || isImporting || readingFile) return;
        importText.removeCallbacks(readEditedText);
        final int number = ++readingNumber;
        final String text = importText.getText().toString();
        final Long groupId = selectedGroupId;
        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        BackgroundTasks.execute(() -> new Preview(text, dbHelper, groupId), preview -> {
            if (getView() == null || number != readingNumber || isImporting) return;
            showPreview(preview);
        }, null);
    }

    private void clearLists() {
        studentList = new ArrayList<Student>();
        statuses = new int[0];
        adapterListView.setStudentList(studentList, statuses);
        showSummary();
    }

    private void showPreview(Preview preview) {
        studentList = preview.students;
        statuses = preview.statuses;
        adapterListView.setStudentList(studentList, statuses);
        showSummary();
    }

    private int toImport() {
        int toImport = 0;
        for (int status : statuses) {
            if (status == StudentImportListAdapter.STATUS_OK) toImport++;
        }
        return toImport;
    }

    /** How many will be imported, and if any, the Import button. */
    private void showSummary() {
        int toImport = toImport();
        summary.setVisibility(studentList.isEmpty() ? View.GONE : View.VISIBLE);
        summary.setText(getString(R.string.import_summary, toImport,
                                  studentList.size() - toImport));
        btnOk.setEnabled(toImport > 0);
    }

    /** The students of a text, and whether each will be imported, read off the main thread. */
    static class Preview {
        final String text;
        final List<Student> students;
        final int[] statuses;

        Preview(String text, SQLiteJournalHelper dbHelper, Long groupId) {
            this.text = text;
            students = JournalImporter.parseStudents(text);
            statuses = statuses(dbHelper, students, groupId);
        }
    }

    /**
     * A STATUS_ of {@link StudentImportListAdapter} for each student: invalid; already in the
     * group, by name; listed before, by name; or OK. Student IDs don't have to be unique.
     */
    static int[] statuses(SQLiteJournalHelper dbHelper, List<Student> students, Long groupId) {
        Set<String> inGroup = new HashSet<String>();
        if (groupId != null) {
            for (Student student : dbHelper.students.getStudentsByGroupId(groupId)) {
                inGroup.add(nameKey(student));
            }
        }
        Set<String> listed = new HashSet<String>();
        int[] statuses = new int[students.size()];
        for (int i = 0; i < students.size(); i++) {
            Student student = students.get(i);
            String key = nameKey(student);
            if (student.isValid() != Student.CODE_VALID) {
                statuses[i] = StudentImportListAdapter.STATUS_INVALID;
            } else if (inGroup.contains(key)) {
                statuses[i] = StudentImportListAdapter.STATUS_IN_GROUP;
            } else if (!listed.add(key)) {
                statuses[i] = StudentImportListAdapter.STATUS_LISTED_TWICE;
            } else {
                statuses[i] = StudentImportListAdapter.STATUS_OK;
            }
        }
        return statuses;
    }

    private static String nameKey(Student student) {
        return (part(student.getLastName()) + '\n' + part(student.getFirstName()) + '\n'
                + part(student.getMiddleName())).toLowerCase(Locale.ROOT);
    }

    private static String part(String name) {
        return name != null ? name.trim().replaceAll("\\s+", " ") : "";
    }

    /** An item listener that skips "nothing selected". */
    private static class OnSelected implements AdapterView.OnItemSelectedListener {
        interface Listener {
            void onSelected(int position);
        }

        private final Listener listener;

        OnSelected(Listener listener) {
            this.listener = listener;
        }

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            listener.onSelected(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }

    private void asyncDoImport() {
        Object o = spinnerGroup.getSelectedItem();
        if (o == null) {
            RunUtils.showToast(getActivity(), R.string.dialog_import_group_not_selected);
            return;
        }
        final long groupId = ((StudyGroup) o).getId();
        if (selectedGroupId == null || groupId != selectedGroupId) {
            // The list was checked against another group: read it again first
            selectedGroupId = groupId;
            btnOk.setEnabled(false);
            readText();
            return;
        }
        if (isImporting) return;
        isImporting = true;
        isImportCancelled = false;
        preImportExecute();

        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        final List<Student> students = new ArrayList<Student>();
        for (int i = 0; i < studentList.size(); i++) {
            if (statuses[i] == StudentImportListAdapter.STATUS_OK) students.add(studentList.get(i));
        }
        final int listed = studentList.size();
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
                return String.format(resultFormat, result.numImported, listed);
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
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setMax(toImport());
        spinnerGroup.setEnabled(false);
        spinnerEncoding.setEnabled(false);
        pasteButton.setEnabled(false);
        openFileButton.setEnabled(false);
        importText.setEnabled(false);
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
        importText.removeCallbacks(readEditedText);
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
                    if (student.isValid() == Student.CODE_VALID) {
                        long studentId = dbHelper.students.insert(student);
                        if (studentId != -1) {
                            if (dbHelper.students.insertStudentInGroup(studentId, groupId) != -1) {
                                result.numImported++;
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
