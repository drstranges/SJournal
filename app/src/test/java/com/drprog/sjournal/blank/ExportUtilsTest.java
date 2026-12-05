package com.drprog.sjournal.blank;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Looper;
import android.widget.LinearLayout;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.utils.BackgroundTasks;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ExportUtilsTest {

    private static final long MB = 1024 * 1024;

    private final List<Runnable> tasks = new ArrayList<Runnable>();
    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
        BackgroundTasks.setExecutor(tasks::add);
    }

    @After
    public void tearDown() {
        BackgroundTasks.setExecutor(null);
        TestDb.resetHelpers();
    }

    @Test
    public void exportToBitmap_savesImageInBackground() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);
        LinearLayout blank = TestDb.renderBlank(context, group.getId(), subject.getId(),
                                                classType.getId(), false);
        File image = new File(context.getCacheDir(), "blank.png");

        ExportUtils.exportToBitmap(context, Uri.fromFile(image), blank);

        assertFalse("compressing and writing waits for the background thread", image.exists());
        assertEquals(1, tasks.size());
        tasks.get(0).run();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(image.length() > 0);
        assertEquals(context.getString(R.string.toast_blank_export_success),
                     ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void chooseBitmapConfig_fullColorWhenItFits() {
        // 4000 x 3000 full color is 48 MB
        assertEquals(Bitmap.Config.ARGB_8888,
                     ExportUtils.chooseBitmapConfig(4000, 3000, 200 * MB));
    }

    @Test
    public void chooseBitmapConfig_16BitWhenFullColorDoesNotFit() {
        assertEquals(Bitmap.Config.RGB_565, ExportUtils.chooseBitmapConfig(4000, 3000, 60 * MB));
    }

    @Test
    public void chooseBitmapConfig_nothingWhenTooBig() {
        assertNull(ExportUtils.chooseBitmapConfig(4000, 3000, 40 * MB));
        assertNull("no int overflow", ExportUtils.chooseBitmapConfig(50_000, 50_000, 512 * MB));
        assertNull(ExportUtils.chooseBitmapConfig(0, 100, 512 * MB));
    }
}
