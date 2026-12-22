package com.drprog.sjournal.blank;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.RunUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Exports the blank shown. The user picks the file first; the blank is then reloaded and
 * exported once drawn, see {@link #exportIfPicked}.
 */
class BlankExport {
    static final int REQUEST_CODE_PICK_EXPORT_LOCATION = 302;
    static final int REQUEST_CODE_PICK_CSV_LOCATION = 303;

    private static final String KEY_EXPORT_KEY = "KEY_EXPORT_KEY";
    private static final String KEY_EXPORT_FILE_URI = "KEY_EXPORT_FILE_URI";

    private enum ExportKey {NO_EXPORT, EXPORT_IMG}

    private final BlankFragment fragment;
    private ExportKey exportKey = ExportKey.NO_EXPORT;
    private Uri exportFileUri;

    BlankExport(BlankFragment fragment) {
        this.fragment = fragment;
    }

    /** Keeps an export waiting for its blank to load. */
    void saveTo(Bundle outState) {
        outState.putString(KEY_EXPORT_KEY, exportKey.name());
        outState.putParcelable(KEY_EXPORT_FILE_URI, exportFileUri);
    }

    void restoreFrom(Bundle savedInstanceState) {
        String savedExportKey = savedInstanceState.getString(KEY_EXPORT_KEY);
        if (savedExportKey != null) exportKey = ExportKey.valueOf(savedExportKey);
        Uri savedExportFileUri = savedInstanceState.getParcelable(KEY_EXPORT_FILE_URI);
        if (savedExportFileUri != null) exportFileUri = savedExportFileUri;
    }

    /** Asks where to save the blank as an image. */
    void exportImg(BlankSelection selection, BlankData.Type type) {
        String fileName = fileName(selection, type);
        if (fileName != null) pickLocationToSaveFile(fileName);
    }

    /** Asks where to save the blank as CSV, see {@link JournalCsv}. */
    void exportCsv(BlankSelection selection, BlankData.Type type) {
        String fileName = fileName(selection, type);
        if (fileName == null) return;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, fileName + "_"
                + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + ".csv");
        fragment.startActivityForResult(intent, REQUEST_CODE_PICK_CSV_LOCATION);
    }

    /**
     * Saves the blank shown as CSV into the file picked: loaded and written in the background,
     * so it needn't be drawn.
     */
    void onCsvPicked(int resultCode, Intent data, BlankSelection selection, BlankData.Type type) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final Context context = fragment.getActivity().getApplicationContext();
        final Long groupId = selection.groupId;
        final Long subjectId = selection.subjectId;
        final Long classTypeId = selection.classTypeId;
        BackgroundTasks.execute(() -> {
            BlankData blank = BlankData.load(context, groupId, subjectId, classTypeId, type);
            if (blank == null) return false;
            String csv = JournalCsv.BOM + JournalCsv.of(context, blank);
            try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) return false;
                out.write(csv.getBytes(StandardCharsets.UTF_8));
                return true;
            } catch (IOException e) {
                return false;
            }
        }, saved -> RunUtils.showToast(context, saved ? R.string.toast_blank_export_success
                : R.string.error), e -> RunUtils.showToast(context, R.string.error));
    }

    /** "IT-11_Math_Lab" for the blank shown; null, with a toast, if none is. */
    private String fileName(BlankSelection selection, BlankData.Type type) {
        Context context = fragment.getActivity();
        if (selection.groupId == null || selection.subjectId == null ||
                (selection.classTypeId == null && type == BlankData.Type.CLASSES)) {
            RunUtils.showToast(context, R.string.toast_blank_not_selected);
            return null;
        }

        String fileName = "";
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.get(selection.groupId);
        if(group != null){
            fileName += group.getCode();
        }
        StudySubject subject = dbHelper.subjects.get(selection.subjectId);
        if(subject != null){
            fileName += "_" + subject.getAbbr();
        }
        if (type == BlankData.Type.CLASSES) {
            StudyClassType classType = dbHelper.classTypes.get(selection.classTypeId);
            if (classType != null){
                fileName += "_" + classType.getAbbr();
            }
        } else if (type == BlankData.Type.FINAL) {
            fileName += "_" + context.getString(R.string.final_grades).replace(' ', '-');
        }
        return fileName.isEmpty() ? null : fileName;
    }

    private void pickLocationToSaveFile(String filename) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_TITLE, filename);

        fragment.startActivityForResult(intent, REQUEST_CODE_PICK_EXPORT_LOCATION);
    }

    /** @return true if a file to export to was picked: reload the blank to export it */
    boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_CODE_PICK_EXPORT_LOCATION && resultCode == Activity.RESULT_OK) {
            exportFileUri = data.getData();
            if (exportFileUri != null) {
                exportKey = ExportKey.EXPORT_IMG;
                return true;
            } else {
                exportKey = ExportKey.NO_EXPORT;
            }
        }
        return false;
    }

    /** Exports the blank just drawn, if a file was picked for it. */
    void exportIfPicked(LinearLayout data, BlankSelection selection, BlankData.Type type) {
        if (data == null || exportFileUri == null || selection.groupId == null
                || selection.subjectId == null || (selection.classTypeId == null && type == BlankData.Type.CLASSES)) {
            return;
        }

        switch (exportKey){
            case NO_EXPORT:
                break;
            case EXPORT_IMG:
                ExportUtils.exportToBitmap(fragment.getActivity(), exportFileUri, data);

                exportKey = ExportKey.NO_EXPORT;
                break;
        }
    }
}
