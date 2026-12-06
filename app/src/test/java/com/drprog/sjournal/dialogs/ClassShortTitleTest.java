package com.drprog.sjournal.dialogs;

import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

/** The short title of a class is optional: the start of the theme if left empty (TODO 5.7). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ClassShortTitleTest {

    private Context context;
    private SQLiteJournalHelper db;
    private ActivityController<MainActivity> controller;
    private long groupId;
    private long subjectId;
    private long classTypeId;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        db = SQLiteJournalHelper.getWritableInstance(context);
        groupId = db.groups.insert(new StudyGroup(null, "Нова група"));
        subjectId = db.subjects.insert(new StudySubject(null, "Algebra", "Alg", -1));
        classTypeId = db.classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1));
        BackgroundTasks.setExecutor(Runnable::run);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void shortTitle_isTheTypedOne_orTheStartOfTheTheme() {
        assertEquals("КР1", StudyClass.shortTitle(" КР1 ", "Контрольна робота"));
        assertEquals("Lab 3", StudyClass.shortTitle("", "  Lab   3 "));
        assertEquals("Quadratic…", StudyClass.shortTitle(null, "Quadratic equations"));
        assertEquals("Тригонометр…", StudyClass.shortTitle(" ", "Тригонометрія"));
        assertEquals("", StudyClass.shortTitle("", null));
        assertEquals("", StudyClass.shortTitle(null, "  "));
    }

    @Test
    public void add_withNoShortTitle_takesItFromTheTheme() {
        show(ClassAUDDialog.newInstance(null, null, BaseAUDDialog.DIALOG_ADD, null, groupId,
                                        subjectId, classTypeId));
        type(R.id.editTheme, "Quadratic equations");

        view(R.id.button_ok).performClick();
        idle();

        assertNull("closed", dialog());
        StudyClass added = db.classes.getClasses(groupId, subjectId, classTypeId,
                db.groups.get(groupId).getSemester()).get(0);
        assertEquals("Quadratic…", added.getAbbr());
    }

    @Test
    public void update_withNoShortTitle_saves() {
        int semester = db.groups.get(groupId).getSemester();
        long classId = db.classes.insert(new StudyClass(null, semester, groupId, subjectId,
                                                        classTypeId, "2026-09-01", "Вступ", "В",
                                                        null, null, null));
        show(ClassAUDDialog.newInstance(null, null, BaseAUDDialog.DIALOG_UPDATE, classId, null,
                                        null, null));
        type(R.id.editAbbr, "");
        type(R.id.editTheme, "Вступна лекція");

        view(R.id.button_ok).performClick();
        idle();

        assertNull("closed, no 'not specified' error", dialog());
        StudyClass updated = db.classes.get(classId);
        assertEquals("Вступна лекція", updated.getTheme());
        assertEquals("Вступна…", updated.getAbbr());
    }

    private void show(ClassAUDDialog dialog) {
        dialog.show(controller.get().getFragmentManager(), "class");
        idle();
    }

    private void type(int id, String text) {
        ((EditText) view(id)).setText(text);
    }

    private View view(int id) {
        return dialog().getView().findViewById(id);
    }

    private ClassAUDDialog dialog() {
        controller.get().getFragmentManager().executePendingTransactions();
        return (ClassAUDDialog) controller.get().getFragmentManager().findFragmentByTag("class");
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }
}
