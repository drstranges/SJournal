package com.drprog.sjournal.blank;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.PopupMenu;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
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

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/** The blank type and a pending export survive a rotation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankFragmentStateTest {

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;
    private ActivityController<MainActivity> controller;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        TestDb.selectFirstBlank(context);
        BackgroundTasks.setExecutor(tasks::add);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        runAllTasks();
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void summaryBlank_staysSummaryAfterRotation() {
        shadowOf(controller.get()).clickMenuItem(R.id.menu_blank_type_select);
        runAllTasks();
        assertTrue(fragment().isBlankSummary);

        controller.recreate();
        runAllTasks();

        assertTrue("the summary blank is shown", fragment().isBlankSummary);
        assertEquals(context.getString(R.string.menu_blank_type_classes),
                     blankTypeMenuItem().getTitle().toString());
    }

    @Test
    public void classesBlank_menuOffersSummary() {
        controller.recreate();
        runAllTasks();

        assertFalse(fragment().isBlankSummary);
        assertEquals(context.getString(R.string.menu_blank_type_summary),
                     blankTypeMenuItem().getTitle().toString());
    }

    @Test
    public void exportPickedBeforeRotation_isSavedAfterIt() {
        File image = new File(context.getCacheDir(), "export.png");
        image.delete();
        fragment().onActivityResult(BlankFragment.REQUEST_CODE_PICK_EXPORT_LOCATION,
                                    Activity.RESULT_OK, new Intent().setData(Uri.fromFile(image)));
        // The blank to export is still loading when the screen is rotated
        controller.recreate();
        runAllTasks();

        assertTrue("the image is saved", image.length() > 0);
    }

    private BlankFragment fragment() {
        return (BlankFragment) controller.get().getFragmentManager()
                .findFragmentByTag(BlankFragment.TAG);
    }

    /** The menu as the fragment creates it now. */
    private MenuItem blankTypeMenuItem() {
        Activity activity = controller.get();
        Menu menu = new PopupMenu(activity, activity.findViewById(R.id.blankLayout)).getMenu();
        fragment().onCreateOptionsMenu(menu, activity.getMenuInflater());
        return menu.findItem(R.id.menu_blank_type_select);
    }

    private void runAllTasks() {
        shadowOf(Looper.getMainLooper()).idle();
        while (!tasks.isEmpty()) {
            tasks.remove(0).run();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
