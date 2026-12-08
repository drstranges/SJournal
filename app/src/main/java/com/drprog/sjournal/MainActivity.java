package com.drprog.sjournal;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DialogFragment;
import android.app.FragmentManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankStyleFragment;
import com.drprog.sjournal.db.SQLiteBackupHelper;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.exception.NotValidBackupDbException;
import com.drprog.sjournal.db.prefs.SQLiteProfileHelper;
import com.drprog.sjournal.dialogs.AboutDialog;
import com.drprog.sjournal.dialogs.HelpDialog;
import com.drprog.sjournal.dialogs.ProgressDialogFragment;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.RunUtils;

import java.io.IOException;



public class MainActivity extends Activity {

    static final int REQUEST_CODE_PICK_DB_EXPORT_LOCATION = 305;
    static final int REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION = 306;
    // As long as the "press twice to close" toast is shown
    static final long EXIT_CONFIRM_TIMEOUT_MS = 3500;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable cancelExitConfirm = () -> {
        isExitConfirmPending = false;
        updateBackCallback();
    };
    // Back was pressed once on the blank: the next press closes the app
    boolean isExitConfirmPending;
    // API 33+: OnBackInvokedCallback, registered only while back has to be handled here, so the
    // system can show the predictive back animation for the press that closes the app
    private Object backCallback;
    boolean isBackCallbackRegistered;

    // A backup or restore outlives the Activity (rotation): its result is shown by the Activity
    // resumed when it finishes, or by the next one. Main thread only.
    private static boolean isDbOperationRunning;
    private static Integer dbOperationResultMessage;
    private static boolean refreshBlankAfterDbOperation;
    /** Settings were opened: the journal is drawn again with them on coming back. */
    private boolean refreshBlankAfterSettings;
    private static MainActivity resumedActivity;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // With enableOnBackInvokedCallback (the default since targetSdk 36) the system doesn't call
        // onBackPressed() on API 33+
        getFragmentManager().addOnBackStackChangedListener(this::updateBackCallback);
        updateBackCallback();
        setContentView(R.layout.activity_main);
        setTitle(null);
        BlankFragment blankFragment =
                (BlankFragment) getFragmentManager().findFragmentByTag(BlankFragment.TAG);
        if (blankFragment == null) {
            blankFragment = new BlankFragment();
            getFragmentManager().beginTransaction()
                    .add(R.id.mainContainer, blankFragment, BlankFragment.TAG)
                    .commit();

        }
        // The helpers are app-wide singletons and stay open for the process lifetime: closing them
        // here would close the DB under a BlankLoader that survives the configuration change
        SQLiteJournalHelper.getWritableInstance(this);
        SQLiteProfileHelper.getInstance(this, true);



    }

    @Override
    protected void onStart() {
        super.onStart();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumedActivity = this;
        showDbOperationResult();
        if (refreshBlankAfterSettings) {
            refreshBlankAfterSettings = false;
            BlankFragment blankFragment = (BlankFragment)
                    getFragmentManager().findFragmentByTag(BlankFragment.TAG);
            if (blankFragment != null) blankFragment.refreshBlank();
        }
        //SQLiteJournalHelper.getInstance(getApplicationContext(), true);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (resumedActivity == this) resumedActivity = null;


    }

    @Override
    protected void onStop() {
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(cancelExitConfirm);
    }


    @Override
    public boolean onCreateOptionsMenu(Menu menu) {

        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);

//        menu.add("Debug: Clear DB");
//        menu.add("Test 1");
//        menu.add("Test 2");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();
        //                if (item.getTitle().equals("Test 1")) {
        //                    showTest1();
        //                    return true;
        //                }
        //                if (item.getTitle().equals("Test 2")) {
        //
        //                    return true;
        //                }
        if (id == R.id.menu_settings) {
            showPreferences();
            return true;
        } else if (id == R.id.menu_database_export) {
            onDbBackupOptionClicked();
            return true;
        } else if (id == R.id.menu_database_restore) {
            onDbRestoreOptionClicked();
            return true;
        } else if (id == R.id.menu_help) {
            showHelpDialog();
            return true;
        } else if (id == R.id.menu_about) {
            showAboutDialog();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void showAboutDialog() {
        AboutDialog.newInstance()
                .show(getFragmentManager(), "dialog");
    }

    private void showHelpDialog() {
        HelpDialog.newInstance()
                .show(getFragmentManager(), "dialog");
    }

    private void showPreferences() {
        try{
            Intent intent = new Intent(MainActivity.this, com.drprog.sjournal.PrefsActivity.class);
            startActivity(intent);
            refreshBlankAfterSettings = true;
        }catch (ActivityNotFoundException e){
            RunUtils.showToast(this,R.string.error);
        }
    }


    private void onDbBackupOptionClicked() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_TITLE, "sjournal_backup.dbk");

        startActivityForResult(intent, REQUEST_CODE_PICK_DB_EXPORT_LOCATION);
    }

    /** Asks to restore the DB from a backup, as the menu does. */
    public void onDbRestoreOptionClicked() {
        new AlertDialog.Builder(this)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle(R.string.dialog_database_restore_title)
                .setMessage(R.string.dialog_database_restore_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> pickDbSourceToRestore())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void pickDbSourceToRestore() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");

        startActivityForResult(intent, REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_CODE_PICK_DB_EXPORT_LOCATION && resultCode == Activity.RESULT_OK) {
            Uri targetFileUri = data.getData();
            if (targetFileUri != null) {
                backupDb(targetFileUri);
            }
        } else if (requestCode == REQUEST_CODE_PICK_DB_SOURCE_TO_RESTORE_LOCATION && resultCode == Activity.RESULT_OK) {
            Uri sourceFileUri = data.getData();
            if (sourceFileUri != null) {
                restoreDb(sourceFileUri);
            }
        }
    }

    private void backupDb(final Uri destinationUri) {
        final Context context = getApplicationContext();
        runDbOperation(R.string.progress_db_backup, false, () -> {
            try {
                SQLiteBackupHelper.backupDB(context, destinationUri);
                return R.string.db_save_ok;
            } catch (IOException e) {
                e.printStackTrace();
                return R.string.error;
            }
        });
    }

    private void restoreDb(final Uri sourceFileUri) {
        BlankFragment blankFragment = (BlankFragment)
                getFragmentManager().findFragmentByTag(BlankFragment.TAG);
        if (blankFragment != null) blankFragment.clearBlank();
        final Context context = getApplicationContext();
        runDbOperation(R.string.progress_db_restore, true, () -> {
            try {
                SQLiteBackupHelper.restoreDB(context, sourceFileUri);
                return R.string.toast_db_restored_successfully;
            } catch (NotValidBackupDbException e) {
                e.printStackTrace();
                return R.string.toast_db_restore_error;
            }
        });
    }

    /**
     * Runs a backup or restore on the background thread, behind a progress dialog.
     *
     * @param operation returns the message to show when it's done
     */
    private void runDbOperation(int progressMessage, boolean refreshBlank,
            BackgroundTasks.Task<Integer> operation) {
        if (isDbOperationRunning) return;
        isDbOperationRunning = true;
        refreshBlankAfterDbOperation = refreshBlank;
        ProgressDialogFragment.newInstance(progressMessage)
                .show(getFragmentManager(), ProgressDialogFragment.TAG);
        BackgroundTasks.execute(operation, MainActivity::onDbOperationFinished,
                                e -> onDbOperationFinished(R.string.error));
    }

    private static void onDbOperationFinished(int resultMessage) {
        isDbOperationRunning = false;
        dbOperationResultMessage = resultMessage;
        if (resumedActivity != null) resumedActivity.showDbOperationResult();
    }

    private void showDbOperationResult() {
        if (isDbOperationRunning) return;
        // Also a dialog restored after the process was killed during the operation
        DialogFragment progress = (DialogFragment)
                getFragmentManager().findFragmentByTag(ProgressDialogFragment.TAG);
        if (progress != null) progress.dismiss();
        if (dbOperationResultMessage == null) return;
        RunUtils.showToast(this, dbOperationResultMessage);
        boolean restored = dbOperationResultMessage == R.string.toast_db_restored_successfully;
        dbOperationResultMessage = null;
        if (refreshBlankAfterDbOperation) {
            refreshBlankAfterDbOperation = false;
            BlankFragment blankFragment = (BlankFragment)
                    getFragmentManager().findFragmentByTag(BlankFragment.TAG);
            if (blankFragment == null) return;
            if (restored) {
                blankFragment.onDatabaseRestored();
            } else {
                blankFragment.refreshBlank();
            }
        }
    }

    @SuppressLint("GestureBackNavigation") // dispatched via OnBackInvokedCallback on API 33+
    @Override
    public void onBackPressed() {
        FragmentManager fragmentManager = getFragmentManager();
        int count = fragmentManager.getBackStackEntryCount();
        if (count > 0) {
            if (BlankFragment.KEY_FRAGMENT_BLANK_STYLE.equals(
                    fragmentManager.getBackStackEntryAt(count - 1).getName())) {
                // Asks first if the style has changes not saved
                BlankStyleFragment.whenLeaving(fragmentManager, () -> popBackStack(fragmentManager));
            } else {
                popBackStack(fragmentManager);
            }
        } else if (isExitConfirmPending) {
            super.onBackPressed();
        } else {
            isExitConfirmPending = true;
            RunUtils.showToast(getApplicationContext(), R.string.back_to_exit);
            handler.postDelayed(cancelExitConfirm, EXIT_CONFIRM_TIMEOUT_MS);
            updateBackCallback();
        }
    }

    private static void popBackStack(FragmentManager fragmentManager) {
        // As Activity.onBackPressed() does
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !fragmentManager.isStateSaved()) {
            fragmentManager.popBackStackImmediate();
        }
    }

    /** API 33+: handles back here only to pop a fragment or to ask to press it again. */
    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        boolean needed = getFragmentManager().getBackStackEntryCount() > 0
                || !isExitConfirmPending;
        if (needed == isBackCallbackRegistered) return;
        OnBackInvokedDispatcher dispatcher = getOnBackInvokedDispatcher();
        if (backCallback == null) backCallback = (OnBackInvokedCallback) this::onBackPressed;
        if (needed) {
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                                                     (OnBackInvokedCallback) backCallback);
        } else {
            dispatcher.unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
        }
        isBackCallbackRegistered = needed;
    }
//        defaultExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
//        Thread.setDefaultUncaughtExceptionHandler(uncaughtExceptionHandler);

//    Thread.UncaughtExceptionHandler defaultExceptionHandler;
//    Thread.UncaughtExceptionHandler uncaughtExceptionHandler = new Thread.UncaughtExceptionHandler() {
//        @Override
//        public void uncaughtException(Thread t, Throwable e) {
//            e.printStackTrace();
//
//            PrefsManager.clearBackgroundPrefs(getActivity());
//            RunUtils.showNotify(getActivity(), R.string.error_uncaught);
//
//            defaultExceptionHandler.uncaughtException(t, e);
//        }
//    };
}
