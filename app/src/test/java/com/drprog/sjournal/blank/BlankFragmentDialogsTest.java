package com.drprog.sjournal.blank;

import android.app.AlertDialog;
import android.app.Fragment;
import android.app.FragmentManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.drprog.sjournal.BuildConfig;
import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.AddClassWithAbsentDialog;
import com.drprog.sjournal.dialogs.ClassAUDDialog;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.GroupAUDDialog;
import com.drprog.sjournal.dialogs.GroupChoiceFragment;
import com.drprog.sjournal.dialogs.ImportDialog;
import com.drprog.sjournal.dialogs.MarkAUDDialog;
import com.drprog.sjournal.dialogs.StudentAUDDialog;
import com.drprog.sjournal.dialogs.SubjectChoiceFragment;
import com.drprog.sjournal.dialogs.SumEntryAUDDialog;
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
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/** Clicks on the blank's cells and the blank menu open the right dialogs. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentDialogsTest {

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private MainActivity activity;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        TestDb.selectFirstBlank(context);
        BackgroundTasks.setExecutor(tasks::add);
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        runAllTasks();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void addColumnCell_opensNewClassDialog() {
        click(cell(BlankTagHandler.CeilType.ADD_COL_CEIL));

        assertShown(ClassAUDDialog.class, BlankFragment.KEY_DIALOG_CLASS_AUD);
    }

    @Test
    public void classCell_opensMenu_orClassDialogIfSetInPrefs() {
        click(cell(BlankTagHandler.CeilType.CLASS));
        assertNull(fm().findFragmentByTag(BlankFragment.KEY_DIALOG_CLASS_AUD));
        clickMenuItem(3, 1);
        assertShown(ClassAUDDialog.class, BlankFragment.KEY_DIALOG_CLASS_AUD);
        fm().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        ShadowAlertDialog.reset();

        PrefsManager.getInstance(context).getPrefs().edit()
                .putBoolean(PrefsManager.PREFS_BLANK_EDIT_CLASS_ON_CLICK, true).commit();
        click(cell(BlankTagHandler.CeilType.CLASS));
        assertShown(ClassAUDDialog.class, BlankFragment.KEY_DIALOG_CLASS_AUD);
        assertNull("no menu", ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void studentCell_opensMenuOnClick() {
        click(cell(BlankTagHandler.CeilType.STUDENT));

        clickMenuItem(4, 1);
        assertShown(StudentAUDDialog.class, BlankFragment.KEY_DIALOG_AUD);
    }

    @Test
    public void classCellLongClick_menuOpensClassDialog() {
        longClick(cell(BlankTagHandler.CeilType.CLASS));

        clickMenuItem(3, 1);
        assertShown(ClassAUDDialog.class, BlankFragment.KEY_DIALOG_CLASS_AUD);
    }

    @Test
    public void studentCellLongClick_menuOpensStudentDialog() {
        longClick(cell(BlankTagHandler.CeilType.STUDENT));

        clickMenuItem(4, 1);
        assertShown(StudentAUDDialog.class, BlankFragment.KEY_DIALOG_AUD);
    }

    @Test
    public void studentCellLongClick_deleteFromOnlyGroupIsRefused() {
        longClick(cell(BlankTagHandler.CeilType.STUDENT));

        clickMenuItem(4, 2);
        assertEquals(context.getString(R.string.delete_student_only_one_group),
                     ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void markCells_openMarkDialogOnClick() {
        // The first blank is of lectures: absences, no marks
        click(cell(BlankTagHandler.CeilType.ABSENT));
        assertShown(MarkAUDDialog.class, BlankFragment.KEY_DIALOG_MARK_AUD);
        ((MarkAUDDialog) fm().findFragmentByTag(BlankFragment.KEY_DIALOG_MARK_AUD)).dismiss();
        idle();

        click(cell(BlankTagHandler.CeilType.NO_MARK));
        assertShown(MarkAUDDialog.class, BlankFragment.KEY_DIALOG_MARK_AUD);
    }

    @Test
    public void markCells_openMarkDialogOnLongClick() {
        longClick(cell(BlankTagHandler.CeilType.ABSENT));
        assertShown(MarkAUDDialog.class, BlankFragment.KEY_DIALOG_MARK_AUD);
        ((MarkAUDDialog) fm().findFragmentByTag(BlankFragment.KEY_DIALOG_MARK_AUD)).dismiss();
        idle();

        longClick(cell(BlankTagHandler.CeilType.NO_MARK));
        assertShown(MarkAUDDialog.class, BlankFragment.KEY_DIALOG_MARK_AUD);
    }

    @Test
    public void markDialogResult_updatesCell() {
        BlankTagHandler handler =
                (BlankTagHandler) cell(BlankTagHandler.CeilType.NO_MARK).getTag();
        BlankTagHandler result = new BlankTagHandler(BlankTagHandler.CeilType.MARK,
                                                     handler.getClassId(),
                                                     handler.getStudentId(), "9");
        Bundle bundle = new Bundle();
        bundle.putSerializable(BlankFragment.KEY_CALLBACK_BUNDLE_TAG, result);

        fragment().onDialogResult(BlankFragment.CODE_DIALOG_MARK_AUD, DialogResultCode.RESULT_OK,
                                  bundle);

        TextView updated = (TextView) blankLayout().findViewWithTag(result);
        assertEquals("9", updated.getText().toString());
    }

    @Test
    public void markSavedAfterTappingItsCell_updatesCell() {
        View cell = cell(BlankTagHandler.CeilType.NO_MARK);
        BlankTagHandler handler = (BlankTagHandler) cell.getTag();
        // The tap leaves the cell's tag on the blank layout too
        click(cell);
        assertShown(MarkAUDDialog.class, BlankFragment.KEY_DIALOG_MARK_AUD);
        BlankTagHandler result = new BlankTagHandler(BlankTagHandler.CeilType.MARK,
                                                     handler.getClassId(),
                                                     handler.getStudentId(), "9");
        Bundle bundle = new Bundle();
        bundle.putSerializable(BlankFragment.KEY_CALLBACK_BUNDLE_TAG, result);

        fragment().onDialogResult(BlankFragment.CODE_DIALOG_MARK_AUD, DialogResultCode.RESULT_OK,
                                  bundle);

        assertEquals("9", ((TextView) cell).getText().toString());
    }

    @Test
    public void summaryCells_openEntryDialogs() {
        shadowOf(activity).clickMenuItem(R.id.menu_blank_type_select);
        runAllTasks();

        click(cell(BlankTagHandler.CeilType.MARK));
        idle();
        assertNull("a result is not edited", fm().findFragmentByTag(BlankFragment.KEY_DIALOG_MARK_AUD));
        assertNull("no menu either", ShadowAlertDialog.getLatestAlertDialog());

        click(cell(BlankTagHandler.CeilType.ADD_COL_CEIL_SUM));
        assertShown(SumEntryAUDDialog.class, SumEntryAUDDialog.TAG);
        ((SumEntryAUDDialog) fm().findFragmentByTag(SumEntryAUDDialog.TAG)).dismiss();
        idle();

        longClick(cell(BlankTagHandler.CeilType.SUM_ENTRY));
        clickMenuItem(3, 2);
        assertShown(SumEntryAUDDialog.class, SumEntryAUDDialog.TAG);
    }

    @Test
    public void choiceButtons_openChoicePanels() {
        activity.findViewById(R.id.btn_group_choice).performClick();
        assertShown(GroupChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_GROUP);
        activity.findViewById(R.id.btn_subject_choice).performClick();
        assertShown(SubjectChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_SUBJECT);
        activity.findViewById(R.id.btn_class_type_choice).performClick();
        assertShown(ClassTypeChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE);
        // A second click closes it
        activity.findViewById(R.id.btn_class_type_choice).performClick();
        assertNull(fm().findFragmentByTag(BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE));
    }

    @Test
    public void choiceResult_showsChosenBlank() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(1);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);

        Bundle groupOnly = new Bundle();
        groupOnly.putLong(Constants.KEY_GROUP_ID, group.getId());
        fragment().onDialogResult(BlankFragment.CODE_DIALOG_CHOICE_GROUP,
                                  DialogResultCode.RESULT_OK, groupOnly);
        idle();
        assertShown(SubjectChoiceFragment.class, BlankFragment.KEY_DIALOG_CHOICE_SUBJECT);

        Bundle all = new Bundle();
        all.putLong(Constants.KEY_GROUP_ID, group.getId());
        all.putLong(Constants.KEY_SUBJECT_ID, subject.getId());
        all.putLong(Constants.KEY_CLASS_TYPE_ID, classType.getId());
        fragment().onDialogResult(BlankFragment.CODE_DIALOG_CHOICE_CLASS_TYPE,
                                  DialogResultCode.RESULT_OK, all);
        runAllTasks();

        assertNull(fm().findFragmentByTag(BlankFragment.KEY_DIALOG_CHOICE_SUBJECT));
        String topic = ((TextView) blankLayout().findViewWithTag(
                new BlankTagHandler(BlankTagHandler.CeilType.NONE, R.id.blank_topic)))
                .getText().toString();
        assertTrue(topic, topic.startsWith(group.getCode() + "  |  "));
        assertTrue(topic, topic.endsWith("  |  " + classType.getAbbr()));
    }

    @Test
    public void menuItems_openDialogs() {
        shadowOf(activity).clickMenuItem(R.id.menu_group_update);
        assertShown(GroupAUDDialog.class, BlankFragment.KEY_DIALOG_AUD);
        shadowOf(activity).clickMenuItem(R.id.menu_student_add);
        assertShown(StudentAUDDialog.class, BlankFragment.KEY_DIALOG_AUD);
        shadowOf(activity).clickMenuItem(R.id.menu_student_import);
        assertShown(ImportDialog.class, BlankFragment.KEY_DIALOG_IMPORT);
        shadowOf(activity).clickMenuItem(R.id.menu_blank_add_class_absents_select);
        assertShown(AddClassWithAbsentDialog.class, AddClassWithAbsentDialog.TAG);
        shadowOf(activity).clickMenuItem(R.id.menu_blank_style);
        assertShown(BlankStyleFragment.class, BlankStyleFragment.TAG);
    }

    @Test
    public void semesterMenuItem_asksForSemester() {
        shadowOf(activity).clickMenuItem(R.id.menu_semester_select);

        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dialog);
        assertEquals(context.getString(R.string.dialog_semester_choice_title),
                     shadowOf(dialog).getTitle().toString());
    }

    @Test
    public void exportMenuItem_asksWhereToSave() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(0);

        shadowOf(activity).clickMenuItem(R.id.menu_export_img);
        idle();

        Intent intent = shadowOf(activity).getNextStartedActivity();
        if (BuildConfig.IS_VERSION_FREE) {
            assertNull(intent);
            assertNotNull("the pro version is offered", fm().findFragmentByTag("dialog"));
        } else {
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.getAction());
            String title = intent.getStringExtra(Intent.EXTRA_TITLE);
            assertTrue(title, title.startsWith(group.getCode() + "_"));
            assertEquals(title, 2, title.split("_").length - 1);
        }
    }

    private void assertShown(Class<? extends Fragment> type, String tag) {
        idle();
        Fragment fragment = fm().findFragmentByTag(tag);
        assertNotNull(tag, fragment);
        assertTrue(fragment.getClass().getSimpleName(), type.isInstance(fragment));
    }

    private void clickMenuItem(int itemCount, int item) {
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("context menu", dialog);
        assertEquals(itemCount, shadowOf(dialog).getItems().length);
        shadowOf(dialog).clickOnItem(item);
        idle();
    }

    private void click(View cell) {
        ShadowToast.reset();
        cell.performClick();
        idle();
    }

    private void longClick(View cell) {
        cell.performLongClick();
        idle();
    }

    private View cell(BlankTagHandler.CeilType type) {
        View cell = find(blankLayout(), type);
        assertNotNull(type.name(), cell);
        return cell;
    }

    private static View find(View view, BlankTagHandler.CeilType type) {
        if (view.getTag() instanceof BlankTagHandler
                && ((BlankTagHandler) view.getTag()).getCeilType() == type
                && view instanceof TextView) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private ViewGroup blankLayout() {
        return (ViewGroup) activity.findViewById(R.id.blankLayout);
    }

    private BlankFragment fragment() {
        return (BlankFragment) fm().findFragmentByTag(BlankFragment.TAG);
    }

    private FragmentManager fm() {
        return activity.getFragmentManager();
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        fm().executePendingTransactions();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void runAllTasks() {
        idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            idle();
        }
    }
}
