package com.drprog.sjournal.blank;

import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.AddClassWithAbsentDialog;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.GroupAUDDialog;
import com.drprog.sjournal.dialogs.GroupChoiceFragment;
import com.drprog.sjournal.dialogs.ImportDialog;
import com.drprog.sjournal.dialogs.StudentAUDDialog;
import com.drprog.sjournal.dialogs.SubjectChoiceFragment;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.dialogs.utils.DialogClickListener.DialogResultCode;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.Constants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * What the blank screen shows to get a journal going: the setup checklist until a blank is
 * chosen, the card of a blank with nothing in it yet, and what the choice bar says.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentSetupTest {

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private SQLiteJournalHelper dbHelper;
    private ActivityController<MainActivity> controller;
    private MainActivity activity;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        BackgroundTasks.setExecutor(tasks::add);
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    //============================= Checklist ======================================================

    @Test
    public void noJournalChosen_showsChecklistWithChoiceBar() {
        // The user hid the choice bar, which the checklist goes with
        PrefsManager.getInstance(context).getPrefs().edit()
                .putInt(PrefsManager.PREFS_TOP_CHOICE_PANEL_VISIBILITY, View.GONE).commit();
        start();

        assertEquals(View.VISIBLE, view(R.id.blankSetup).getVisibility());
        assertEquals(View.VISIBLE, view(R.id.topChoiceBar).getVisibility());
        assertEquals(View.GONE, view(R.id.blankPlaceholder).getVisibility());
        assertEquals(context.getString(R.string.blank_setup_progress, 0),
                     text(R.id.blankSetupProgressText));
        assertTrue("the group is next", stepButton(R.id.blankSetupGroup).isEnabled());
        assertFalse(stepButton(R.id.blankSetupSubject).isEnabled());
        assertFalse(stepButton(R.id.blankSetupClassType).isEnabled());
        assertTrue(view(R.id.btn_group_choice).isSelected());
        assertFalse(view(R.id.btn_subject_choice).isSelected());
        assertEquals(context.getString(R.string.group), text(R.id.btn_group_choice));

        stepButton(R.id.blankSetupGroup).performClick();
        assertShown(GroupChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_GROUP);
    }

    @Test
    public void stepsAddUp_untilTheJournalIsShown() {
        start();
        StudyGroup group = dbHelper.groups.getAll(null).get(1);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);

        choose(BlankFragment.CODE_DIALOG_CHOICE_GROUP, group.getId(), null, null);
        assertShown(SubjectChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_SUBJECT);
        assertEquals(context.getString(R.string.blank_setup_progress, 1),
                     text(R.id.blankSetupProgressText));
        assertEquals(group.getCode(), text(R.id.btn_group_choice));
        assertTrue("the subject is next", view(R.id.btn_subject_choice).isSelected());
        assertTrue(stepButton(R.id.blankSetupSubject).isEnabled());
        assertEquals(context.getString(R.string.blank_setup_change),
                     stepButton(R.id.blankSetupGroup).getText().toString());
        String groupStatus = ((TextView) view(R.id.blankSetupGroup)
                .findViewById(R.id.stepStatus)).getText().toString();
        assertTrue(groupStatus, groupStatus.startsWith(group.getCode() + " · "));

        // The subject comes from the choice bar, which knows nothing of the group
        choose(BlankFragment.CODE_DIALOG_CHOICE_SUBJECT, null, subject.getId(), null);
        assertShown(ClassTypeChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE);
        assertEquals("on a phone the short name", subject.getAbbr(),
                     text(R.id.btn_subject_choice));

        choose(BlankFragment.CODE_DIALOG_CHOICE_CLASS_TYPE, group.getId(), subject.getId(),
               classType.getId());
        assertEquals(View.GONE, view(R.id.blankSetup).getVisibility());
        assertFalse(view(R.id.btn_class_type_choice).isSelected());
        assertEquals(classType.getAbbr(), text(R.id.btn_class_type_choice));
        assertTrue(((android.view.ViewGroup) view(R.id.blankLayout)).getChildCount() > 0);
    }

    @Test
    public void groupAddedFromItsPanel_isChosen() {
        start();
        GroupAUDDialog.newInstance(fragment(), BlankFragment.CODE_DIALOG_CHOICE_GROUP,
                                   BaseAUDDialog.DIALOG_ADD, null)
                .show(fm(), "dialog");
        idle();
        GroupAUDDialog dialog = (GroupAUDDialog) fm().findFragmentByTag("dialog");
        ((EditText) dialog.getView().findViewById(R.id.edit)).setText("NEW-1");
        dialog.getView().findViewById(R.id.button_ok).performClick();
        runAllTasks();

        assertShown(SubjectChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_SUBJECT);
        assertEquals("NEW-1", text(R.id.btn_group_choice));
        assertEquals(context.getString(R.string.blank_setup_progress, 1),
                     text(R.id.blankSetupProgressText));
    }

    @Test
    public void stepsDone_surviveRotation() {
        start();
        StudyGroup group = dbHelper.groups.getAll(null).get(1);
        choose(BlankFragment.CODE_DIALOG_CHOICE_GROUP, group.getId(), null, null);

        controller.recreate();
        activity = controller.get();
        runAllTasks();

        assertEquals(context.getString(R.string.blank_setup_progress, 1),
                     text(R.id.blankSetupProgressText));
        assertEquals(group.getCode(), text(R.id.btn_group_choice));
    }

    @Test
    @Config(qualifiers = "sw600dp")
    public void tablet_choiceBarHasFullNames() {
        TestDb.selectFirstBlank(context);
        start();
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);

        assertEquals(subject.toString(), text(R.id.btn_subject_choice));
    }

    //============================= Card of an empty blank =========================================

    @Test
    public void journalChosen_hidesChecklistAndCard() {
        TestDb.selectFirstBlank(context);
        PrefsManager.getInstance(context).getPrefs().edit()
                .putInt(PrefsManager.PREFS_TOP_CHOICE_PANEL_VISIBILITY, View.GONE).commit();
        start();

        assertEquals(View.GONE, view(R.id.blankSetup).getVisibility());
        assertEquals(View.GONE, view(R.id.blankPlaceholder).getVisibility());
        assertEquals("the choice bar is hidden as the user chose",
                     View.GONE, view(R.id.topChoiceBar).getVisibility());
        assertEquals(0, view(R.id.blankLayout).getPaddingBottom());
    }

    @Test
    public void groupWithoutStudents_offersToAddThem() {
        long groupId = dbHelper.groups.insert(new StudyGroup(null, "NEW-1"));
        StudySubject subject = dbHelper.subjects.getAll(null).get(0);
        StudyClassType classType = dbHelper.classTypes.getAll(null).get(0);
        select(groupId, subject.getId(), classType.getId());
        start();

        assertEquals(View.VISIBLE, view(R.id.blankPlaceholder).getVisibility());
        assertEquals(context.getString(R.string.blank_no_students_title, "NEW-1"),
                     text(R.id.blankPlaceholderTitle));
        assertEquals(Gravity.CENTER, placeholderGravity());

        view(R.id.blankPlaceholderButton).performClick();
        assertShown(ImportDialog.class, BlankFragment.KEY_DIALOG_IMPORT);
        ((ImportDialog) fm().findFragmentByTag(BlankFragment.KEY_DIALOG_IMPORT)).dismiss();
        idle();

        view(R.id.blankPlaceholderSecondButton).performClick();
        assertShown(StudentAUDDialog.class, BlankFragment.KEY_DIALOG_AUD);
    }

    @Test
    public void journalWithoutClasses_offersNewClassBelowTheStudents() {
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        long classTypeId = dbHelper.classTypes.insert(
                new StudyClassType(null, "Brand new type", "BNT", null));
        select(group.getId(), subject.getId(), classTypeId);
        start();

        assertEquals(View.VISIBLE, view(R.id.blankPlaceholder).getVisibility());
        assertEquals(context.getString(R.string.blank_no_classes_title),
                     text(R.id.blankPlaceholderTitle));
        assertEquals(View.GONE, view(R.id.blankPlaceholderSecondButton).getVisibility());
        assertEquals(Gravity.BOTTOM, placeholderGravity() & Gravity.VERTICAL_GRAVITY_MASK);
        assertTrue("the students are not hidden under the card",
                   view(R.id.blankLayout).getPaddingBottom() > 0);

        view(R.id.blankPlaceholderButton).performClick();
        assertShown(AddClassWithAbsentDialog.class, AddClassWithAbsentDialog.TAG);
    }

    //============================= Phone action bar ===============================================

    @Test
    public void phone_hasChoiceMenuItemsOnlyWhileChoiceBarIsHidden() throws Exception {
        TestDb.selectFirstBlank(context);
        start();
        Menu menu = optionsMenu();
        assertFalse(menu.findItem(R.id.menu_blank_group_select).isVisible());
        assertFalse(menu.findItem(R.id.menu_blank_class_type_select).isVisible());

        fragment().onOptionsItemSelected(menu.findItem(R.id.menu_blank_panel_show));
        idle();

        assertEquals(View.GONE, view(R.id.topChoiceBar).getVisibility());
        assertTrue(menu.findItem(R.id.menu_blank_group_select).isVisible());
        assertTrue(menu.findItem(R.id.menu_blank_subject_select).isVisible());
        assertTrue(menu.findItem(R.id.menu_blank_class_type_select).isVisible());
    }

    @Test
    @Config(qualifiers = "sw600dp")
    public void tablet_alwaysHasChoiceMenuItems() throws Exception {
        TestDb.selectFirstBlank(context);
        start();

        Menu menu = optionsMenu();
        assertTrue(menu.findItem(R.id.menu_blank_group_select).isVisible());
    }

    //============================= Helpers ========================================================

    private void choose(int requestCode, Long groupId, Long subjectId, Long classTypeId) {
        Bundle bundle = new Bundle();
        if (groupId != null) bundle.putLong(Constants.KEY_GROUP_ID, groupId);
        if (subjectId != null) bundle.putLong(Constants.KEY_SUBJECT_ID, subjectId);
        if (classTypeId != null) bundle.putLong(Constants.KEY_CLASS_TYPE_ID, classTypeId);
        fragment().onDialogResult(requestCode, DialogResultCode.RESULT_OK, bundle);
        runAllTasks();
    }

    private static void select(long groupId, long subjectId, long classTypeId) {
        PrefsManager.getInstance(RuntimeEnvironment.getApplication()).getPrefs().edit()
                .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, groupId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subjectId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classTypeId)
                .commit();
    }

    private void start() {
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
        runAllTasks();
    }

    private void runAllTasks() {
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }

    /** The blank's menu, made the way the action bar makes it (with its sub-menus). */
    private Menu optionsMenu() throws Exception {
        Menu menu = (Menu) Class.forName("com.android.internal.view.menu.MenuBuilder")
                .getConstructor(Context.class).newInstance(activity);
        fragment().onCreateOptionsMenu(menu, activity.getMenuInflater());
        return menu;
    }

    private int placeholderGravity() {
        return ((FrameLayout.LayoutParams) view(R.id.blankPlaceholder).getLayoutParams()).gravity;
    }

    private Button stepButton(int stepId) {
        return (Button) view(stepId).findViewById(R.id.stepButton);
    }

    private String text(int id) {
        return ((TextView) view(id)).getText().toString();
    }

    private BlankFragment fragment() {
        return (BlankFragment) fm().findFragmentByTag(BlankFragment.TAG);
    }

    private View view(int id) {
        View view = activity.findViewById(id);
        assertNotNull(view);
        return view;
    }

    private void assertShown(Class<? extends Fragment> type, String tag) {
        idle();
        Fragment fragment = fm().findFragmentByTag(tag);
        assertNotNull(tag, fragment);
        assertTrue(fragment.getClass().getSimpleName(), type.isInstance(fragment));
    }

    private FragmentManager fm() {
        return activity.getFragmentManager();
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        fm().executePendingTransactions();
        shadowOf(Looper.getMainLooper()).idle();
    }
}
