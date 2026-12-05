package com.drprog.sjournal;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.prefs.SQLiteProfileHelper;
import com.drprog.sjournal.testutil.TestDb;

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
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class MainActivityDbLifecycleTest {

    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void recreatingActivity_keepsDbOpenForRunningLoaders() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        // The connection a blank load may be using on its background thread during a rotation
        SQLiteDatabase journalDb = SQLiteJournalHelper.getInstance(context).getWritableDatabase();
        SQLiteDatabase profileDb = SQLiteProfileHelper.getInstance(context).getWritableDatabase();

        controller.recreate();

        assertTrue(journalDb.isOpen());
        assertTrue(profileDb.isOpen());
        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
    }

    @Test
    public void destroyingActivity_keepsDbOpen() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        SQLiteDatabase journalDb = SQLiteJournalHelper.getInstance(context).getWritableDatabase();

        controller.pause().stop().destroy();

        assertTrue(journalDb.isOpen());
        assertEquals(4, SQLiteJournalHelper.getInstance(context).groups.getAll(null).size());
    }
}
