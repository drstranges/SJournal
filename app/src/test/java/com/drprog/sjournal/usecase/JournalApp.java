package com.drprog.sjournal.usecase;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankFragment;
import com.drprog.sjournal.blank.BlankTagHandler;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.robolectric.Shadows.shadowOf;

/**
 * Drives the app the way a teacher does: taps the blank's cells, the menu and the choice bar,
 * fills in the dialogs and presses their buttons. The background work runs when the test says
 * so ({@link #settle()}), so every step ends with the screen up to date.
 */
final class JournalApp {

    final Context context = RuntimeEnvironment.getApplication();
    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private ActivityController<MainActivity> controller;
    MainActivity activity;

    /** Before the app starts: a fresh DB, background work held until {@link #settle()}. */
    JournalApp() {
        TestDb.resetHelpers();
        BackgroundTasks.setExecutor(tasks::add);
    }

    /** After each test. */
    void close() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    SQLiteJournalHelper db() {
        return SQLiteJournalHelper.getWritableInstance(context);
    }

    /** The action bar's menu, as the app keeps it up to date. */
    android.view.Menu optionsMenu;

    JournalApp launch() {
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
        attachMenu();
        settle();
        return this;
    }

    /**
     * The action bar makes the menu again, as it does after invalidateOptionsMenu(), or on a
     * device where the blank was loaded before the menu was first made.
     */
    void rebuildMenu() {
        attachMenu();
        settle();
    }

    /** Robolectric builds no options menu for a framework Activity: build it as Android does. */
    private void attachMenu() {
        // A real menu, which finds the items of submenus too
        optionsMenu = new android.widget.PopupMenu(activity, activity.getWindow().getDecorView())
                .getMenu();
        activity.onCreatePanelMenu(android.view.Window.FEATURE_OPTIONS_PANEL, optionsMenu);
        activity.onPreparePanel(android.view.Window.FEATURE_OPTIONS_PANEL, null, optionsMenu);
    }

    /** The app is closed and opened again. */
    JournalApp relaunch() {
        controller.pause().stop().destroy();
        activity = null;
        settle();
        // A new process: the DB and the preferences are opened anew
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
        BackgroundTasks.setExecutor(tasks::add);
        return launch();
    }

    /** The app goes to the background and comes back. */
    JournalApp backgroundAndBack() {
        controller.pause().stop().restart().start().resume();
        settle();
        return this;
    }

    /** The screen is rotated. */
    JournalApp rotate() {
        controller.recreate();
        activity = controller.get();
        attachMenu();
        settle();
        return this;
    }

    /** Runs the work started so far, and what it starts, until the app is idle. */
    void settle() {
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        if (activity != null && !activity.isDestroyed()) activity.getFragmentManager().executePendingTransactions();
        shadowOf(Looper.getMainLooper()).idle();
    }

    //============================= Given ==========================================================

    /** A journal in the DB, the one the app opens on. */
    final class Journal {
        final long groupId;
        final long subjectId;
        final long classTypeId;
        final List<Long> students = new ArrayList<Long>();

        Journal(String group, String subject, String classType, String... lastNames) {
            groupId = db().groups.insert(new StudyGroup(null, group));
            subjectId = db().subjects.insert(new StudySubject(null, subject, subject, -1));
            classTypeId = db().classTypes.insert(new StudyClassType(null, classType, classType, -1));
            for (String lastName : lastNames) students.add(addStudent(lastName, groupId));
            open();
        }

        Journal(long groupId, long subjectId, long classTypeId) {
            this.groupId = groupId;
            this.subjectId = subjectId;
            this.classTypeId = classTypeId;
            for (Student student : db().students.getStudentsByGroupId(groupId)) {
                students.add(student.getId());
            }
        }

        /** Makes it the journal the app opens on. */
        Journal open() {
            PrefsManager.getInstance(context).getPrefs().edit()
                    .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, groupId)
                    .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subjectId)
                    .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classTypeId)
                    .commit();
            return this;
        }

        long student(int i) {
            return students.get(i);
        }

        long addStudent(String lastName, long... groupIds) {
            long id = db().students.insert(
                    new Student(null, lastName, "Ann", null, null, null, null, null));
            for (long group : groupIds) db().students.insertStudentInGroup(id, group);
            return id;
        }

        /** A class of this journal in the group's current semester. */
        long addClass(String abbr, String date) {
            return addClass(abbr, date, classTypeId);
        }

        long addClass(String abbr, String date, long typeId) {
            int semester = db().groups.get(groupId).getSemester();
            return db().classes.insert(new StudyClass(null, semester, groupId, subjectId, typeId,
                                                      date, null, abbr, null, null, null));
        }

        void mark(long studentId, long classId, int mark) {
            db().marks.insert(new StudyMark(null, studentId, classId, StudyMark.TYPE_MARK, mark,
                                            null, null));
        }

        void absent(long studentId, long classId) {
            db().marks.insert(new StudyMark(studentId, classId, StudyMark.TYPE_ABSENT));
        }

        void symbol(long studentId, long classId, String symbol) {
            db().marks.insert(new StudyMark(null, studentId, classId, StudyMark.TYPE_SYMBOL, null,
                                            symbol, null));
        }
    }

    Journal givenJournal(String... lastNames) {
        return new Journal("IT-11", "Math", "Lab", lastNames);
    }

    void givenPref(String key, Object value) {
        android.content.SharedPreferences.Editor editor =
                PrefsManager.getInstance(context).getPrefs().edit();
        if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else editor.putString(key, String.valueOf(value));
        editor.commit();
    }

    //============================= Menu and buttons ===============================================

    void menu(int itemId) {
        ShadowAlertDialog.reset();
        ShadowToast.reset();
        assertTrue("menu item " + context.getResources().getResourceEntryName(itemId),
                   shadowOf(activity).clickMenuItem(itemId));
        settle();
    }

    void tap(View view) {
        ShadowToast.reset();
        assertTrue("not enabled: " + view, view.isEnabled());
        view.performClick();
        settle();
    }

    void tap(int viewId) {
        tap(view(viewId));
    }

    void longTap(View view) {
        ShadowAlertDialog.reset();
        view.performLongClick();
        settle();
    }

    View view(int viewId) {
        View view = activity.findViewById(viewId);
        assertNotNull(context.getResources().getResourceEntryName(viewId), view);
        return view;
    }

    String text(int viewId) {
        return ((TextView) view(viewId)).getText().toString();
    }

    /** The next screen or app the app asked Android to open, or null. */
    android.content.Intent startedActivity() {
        return shadowOf(activity).getNextStartedActivity();
    }

    /**
     * Long-presses a tile of the open choice panel: Android shows the tile's menu, as a list
     * dialog; then picks the item at {@code position} (edit, delete).
     */
    void tileMenuItem(String panelTag, long itemId, int position) {
        AdapterView<?> grid = (AdapterView<?>) fragment(panelTag).getView()
                .findViewById(R.id.grid1);
        View tile = null;
        for (int i = 0; i < grid.getChildCount(); i++) {
            if (grid.getAdapter().getItemId(grid.getFirstVisiblePosition() + i) == itemId) {
                tile = grid.getChildAt(i);
            }
        }
        assertNotNull("tile " + itemId + " on the screen", tile);
        ShadowAlertDialog.reset();
        assertTrue("the tile has a menu", tile.performLongClick());
        settle();
        menuItem(position);
    }

    String toast() {
        return ShadowToast.getTextOfLatestToast();
    }

    String string(int resId, Object... args) {
        return context.getString(resId, args);
    }

    //============================= Choice panels ==================================================

    /** Taps the tile of the item with this id (or More / Add) in the open choice panel. */
    void chooseTile(String panelTag, long itemId) {
        Fragment panel = fragment(panelTag);
        AdapterView<?> grid = (AdapterView<?>) panel.getView().findViewById(R.id.grid1);
        Adapter adapter = grid.getAdapter();
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItemId(i) == itemId) {
                ShadowToast.reset();
                grid.performItemClick(null, i, itemId);
                settle();
                return;
            }
        }
        fail("no tile " + itemId + " in " + panelTag);
    }

    /** The ids of the tiles of the open choice panel. */
    List<Long> tiles(String panelTag) {
        Adapter adapter = ((AdapterView<?>) fragment(panelTag).getView()
                .findViewById(R.id.grid1)).getAdapter();
        List<Long> ids = new ArrayList<Long>();
        for (int i = 0; i < adapter.getCount(); i++) ids.add(adapter.getItemId(i));
        return ids;
    }

    //============================= Dialogs ========================================================

    FragmentManager fm() {
        return activity.getFragmentManager();
    }

    Fragment fragment(String tag) {
        Fragment fragment = fm().findFragmentByTag(tag);
        assertNotNull("shown: " + tag, fragment);
        return fragment;
    }

    boolean isShown(String tag) {
        Fragment fragment = fm().findFragmentByTag(tag);
        return fragment != null && fragment.isAdded() && !fragment.isRemoving();
    }

    /** The open add / update / delete dialog. */
    Form form(String tag) {
        return new Form(fragment(tag).getView());
    }

    /** The latest alert: a confirmation, a context menu or a picker. */
    AlertDialog alert() {
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("an alert is shown", dialog);
        return dialog;
    }

    String quantityString(int resId, int quantity, Object... args) {
        return context.getResources().getQuantityString(resId, quantity, args);
    }

    String alertTitle() {
        return shadowOf(alert()).getTitle().toString();
    }

    /** Picks an item of the context menu shown. */
    void menuItem(int item) {
        AlertDialog menu = alert();
        ShadowAlertDialog.reset();
        shadowOf(menu).clickOnItem(item);
        settle();
    }

    /** Presses OK on the alert shown. */
    void confirm() {
        AlertDialog dialog = alert();
        ShadowAlertDialog.reset();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        settle();
    }

    /** Types into the alert's edit box, then presses OK. */
    void enterAndConfirm(String text) {
        EditText edit = (EditText) alert().findViewById(android.R.id.edit);
        assertNotNull("edit box", edit);
        edit.setText(text);
        confirm();
    }

    /** Checks the items at these positions of the multi choice alert shown. */
    void checkItems(int... positions) {
        ListView list = alert().getListView();
        for (int position : positions) {
            list.performItemClick(list.getChildAt(position), position,
                                  list.getAdapter().getItemId(position));
        }
    }

    Dialog latestDialog() {
        return ShadowDialog.getLatestDialog();
    }

    /** The fields and buttons of a dialog's view. */
    final class Form {
        final View root;

        Form(View root) {
            assertNotNull("dialog view", root);
            this.root = root;
        }

        View view(int id) {
            View view = root.findViewById(id);
            assertNotNull(context.getResources().getResourceEntryName(id), view);
            return view;
        }

        Form type(int editId, String text) {
            ((EditText) view(editId)).setText(text);
            return this;
        }

        String text(int id) {
            return ((TextView) view(id)).getText().toString();
        }

        CharSequence error(int editId) {
            return ((EditText) view(editId)).getError();
        }

        Form check(int checkBoxId) {
            ((CheckBox) view(checkBoxId)).setChecked(true);
            return this;
        }

        Form uncheck(int checkBoxId) {
            ((CheckBox) view(checkBoxId)).setChecked(false);
            return this;
        }

        Form select(int spinnerId, Object item) {
            Spinner spinner = (Spinner) view(spinnerId);
            for (int i = 0; i < spinner.getCount(); i++) {
                if (item.equals(spinner.getItemAtPosition(i))
                        || item.toString().equals(String.valueOf(spinner.getItemAtPosition(i)))) {
                    spinner.setSelection(i);
                    AdapterView.OnItemSelectedListener listener =
                            spinner.getOnItemSelectedListener();
                    if (listener != null) listener.onItemSelected(spinner, null, i, spinner.getItemIdAtPosition(i));
                    settle();
                    return this;
                }
            }
            fail("no " + item + " in the spinner");
            return this;
        }

        /** Selects the item at this position of the spinner. */
        Form selectPosition(int spinnerId, int position) {
            Spinner spinner = (Spinner) view(spinnerId);
            spinner.setSelection(position);
            AdapterView.OnItemSelectedListener listener = spinner.getOnItemSelectedListener();
            if (listener != null) {
                listener.onItemSelected(spinner, null, position,
                                        spinner.getItemIdAtPosition(position));
            }
            settle();
            return this;
        }

        /** Taps an item of a list or grid, by position. */
        Form tapItem(int listId, int position) {
            AdapterView<?> list = (AdapterView<?>) view(listId);
            ShadowToast.reset();
            list.performItemClick(null, position, list.getAdapter().getItemId(position));
            settle();
            return this;
        }

        /** Checks an item of a list in multiple choice mode. */
        Form checkItem(int listId, int position) {
            ((AbsListView) view(listId)).setItemChecked(position, true);
            return this;
        }

        void ok() {
            tap(view(R.id.button_ok));
        }

        void cancel() {
            tap(view(R.id.button_cancel));
        }
    }

    //============================= The blank ======================================================

    BlankFragment blankFragment() {
        return (BlankFragment) fragment(BlankFragment.TAG);
    }

    ViewGroup blankLayout() {
        return (ViewGroup) view(R.id.blankLayout);
    }

    boolean hasBlank() {
        return blankLayout().getChildCount() > 0;
    }

    /** "Group  |  Subject  |  Type", over the blank. */
    String topic() {
        TextView topic = (TextView) find(blankLayout(),
                                         t -> t.getCeilType() == CeilType.NONE
                                                 && t.getViewId() == R.id.blank_topic);
        assertNotNull("the blank's title", topic);
        return topic.getText().toString();
    }

    /** All cells of this type, in the order they are drawn. */
    List<TextView> cells(CeilType type) {
        List<TextView> cells = new ArrayList<TextView>();
        collect(blankLayout(), t -> t.getCeilType() == type, cells);
        return cells;
    }

    TextView cell(CeilType type) {
        List<TextView> cells = cells(type);
        assertTrue("a " + type + " cell", !cells.isEmpty());
        return cells.get(0);
    }

    /** The cell of a student in a class (or a summary column). */
    TextView markCell(long studentId, long classId) {
        TextView cell = find(blankLayout(), t -> isMarkCell(t.getCeilType())
                && t.getStudentId() != null && t.getStudentId() == studentId
                && t.getClassId() != null && t.getClassId() == classId);
        assertNotNull("cell of student " + studentId + " in " + classId, cell);
        return cell;
    }

    String mark(long studentId, long classId) {
        return markCell(studentId, classId).getText().toString();
    }

    CeilType markType(long studentId, long classId) {
        return ((BlankTagHandler) markCell(studentId, classId).getTag()).getCeilType();
    }

    TextView studentCell(long studentId) {
        TextView cell = find(blankLayout(), t -> t.getCeilType() == CeilType.STUDENT
                && t.getStudentId() != null && t.getStudentId() == studentId);
        assertNotNull("row of student " + studentId, cell);
        return cell;
    }

    /** The names in the blank's rows, top to bottom. */
    List<String> studentNames() {
        List<String> names = new ArrayList<String>();
        for (TextView cell : cells(CeilType.STUDENT)) names.add(cell.getText().toString());
        return names;
    }

    TextView classCell(long classId) {
        TextView cell = find(blankLayout(), t -> (t.getCeilType() == CeilType.CLASS
                || t.getCeilType() == CeilType.SUM_ENTRY)
                && t.getClassId() != null && t.getClassId() == classId);
        assertNotNull("column " + classId, cell);
        return cell;
    }

    /** The number of absent students under a class. */
    String absentCount(long classId) {
        TextView cell = find(blankLayout(), t -> t.getCeilType() == CeilType.ABSENT_ROW_CEIL
                && t.getClassId() != null && t.getClassId() == classId);
        assertNotNull("absences of " + classId, cell);
        return cell.getText().toString();
    }

    /** What a summary row shows after its columns: the sum and the average. */
    List<String> summaryResults(long studentId) {
        TextView first = markCellOrNull(studentId);
        assertNotNull("summary row of " + studentId, first);
        ViewGroup row = (ViewGroup) first.getParent();
        List<String> texts = new ArrayList<String>();
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof BlankTagHandler
                    && ((BlankTagHandler) tag).getCeilType() == CeilType.NONE
                    && ((BlankTagHandler) tag).getViewId() == -1) {
                texts.add(((TextView) child).getText().toString());
            }
        }
        return texts;
    }

    private TextView markCellOrNull(long studentId) {
        return find(blankLayout(), t -> isMarkCell(t.getCeilType())
                && t.getStudentId() != null && t.getStudentId() == studentId);
    }

    private static boolean isMarkCell(CeilType type) {
        return type == CeilType.NO_MARK || type == CeilType.MARK || type == CeilType.SYMBOL
                || type == CeilType.ABSENT;
    }

    private interface TagMatch {
        boolean matches(BlankTagHandler tag);
    }

    private static TextView find(View view, TagMatch match) {
        List<TextView> found = new ArrayList<TextView>();
        collect(view, match, found);
        return found.isEmpty() ? null : found.get(0);
    }

    private static void collect(View view, TagMatch match, List<TextView> found) {
        if (view instanceof TextView && view.getTag() instanceof BlankTagHandler
                && match.matches((BlankTagHandler) view.getTag())) {
            found.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), match, found);
            }
        }
    }

    static void assertListEquals(List<?> expected, List<?> actual) {
        assertEquals(expected.toString(), actual.toString());
    }

    boolean isDialogShowing(DialogFragment dialog) {
        return dialog.getDialog() != null && dialog.getDialog().isShowing();
    }
}
