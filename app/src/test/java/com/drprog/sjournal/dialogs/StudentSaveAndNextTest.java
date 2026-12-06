package com.drprog.sjournal.dialogs;

import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class StudentSaveAndNextTest {

    private Context context;
    private ActivityController<MainActivity> controller;
    private long groupId;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        groupId = SQLiteJournalHelper.getWritableInstance(context).groups
                .insert(new StudyGroup(null, "Нова група"));
        BackgroundTasks.setExecutor(Runnable::run);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        StudentAUDDialog.newInstance(null, null, BaseAUDDialog.DIALOG_ADD, null, groupId)
                .show(controller.get().getFragmentManager(), "student");
        idle();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void saveAndNext_addsTheStudent_andKeepsTheDialogOpenAndEmpty() {
        type(R.id.editLastName, "Шевченко");
        type(R.id.editFirstName, "Тарас");
        type(R.id.editMiddleName, "Григорович");
        type(R.id.editNote, "Поет");

        view(R.id.button_save_next).performClick();
        idle();

        List<Student> students = studentsInGroup();
        assertEquals(1, students.size());
        assertEquals("Григорович", students.get(0).getMiddleName());
        assertNotNull("still open", dialog());
        for (int id : new int[]{R.id.editLastName, R.id.editFirstName, R.id.editMiddleName,
                R.id.editNote}) {
            assertEquals("", ((EditText) view(id)).getText().toString());
        }
        assertTrue(view(R.id.editLastName).hasFocus());
        assertEquals(context.getString(R.string.student_added, "Шевченко Тарас"),
                     ShadowToast.getTextOfLatestToast());

        type(R.id.editLastName, "Українка");
        type(R.id.editFirstName, "Леся");
        view(R.id.button_ok).performClick();
        idle();

        assertEquals(2, studentsInGroup().size());
        assertNull("OK closes it", dialog());
    }

    @Test
    public void saveAndNext_withAnError_addsNobody_andKeepsTheText() {
        type(R.id.editLastName, "Шевченко");

        view(R.id.button_save_next).performClick();
        idle();

        assertEquals(0, studentsInGroup().size());
        assertEquals("Шевченко", ((EditText) view(R.id.editLastName)).getText().toString());
    }

    @Test
    public void saveAndNext_isOnlyForANewStudent() {
        assertEquals(View.VISIBLE, view(R.id.button_save_next).getVisibility());

        long id = SQLiteJournalHelper.getWritableInstance(context).students
                .insert(new Student(null, "Шевченко", "Тарас", null, null, null, null, null));
        dialog().dismiss();
        StudentAUDDialog.newInstance(null, null, BaseAUDDialog.DIALOG_UPDATE, id)
                .show(controller.get().getFragmentManager(), "student");
        idle();

        assertEquals(View.GONE, view(R.id.button_save_next).getVisibility());
    }

    private void type(int id, String text) {
        ((EditText) view(id)).setText(text);
    }

    private View view(int id) {
        return dialog().getView().findViewById(id);
    }

    private StudentAUDDialog dialog() {
        controller.get().getFragmentManager().executePendingTransactions();
        return (StudentAUDDialog) controller.get().getFragmentManager()
                .findFragmentByTag("student");
    }

    private List<Student> studentsInGroup() {
        return SQLiteJournalHelper.getInstance(context).students.getStudentsByGroupId(groupId);
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }
}
