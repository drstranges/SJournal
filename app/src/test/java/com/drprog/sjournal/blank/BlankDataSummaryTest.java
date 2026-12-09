package com.drprog.sjournal.blank;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/** A summary column whose class or class type was deleted says so. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankDataSummaryTest {

    // Group 1, subject 1 is in semester 2 in the sample DB: entry 6 counts absences of class
    // type 1, entry 7 shows class 43
    private static final long ABSENCES_ENTRY_ID = 6;
    private static final long CLASS_ENTRY_ID = 7;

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
    public void deletedClass() {
        // SummaryEntries.ClassId has no foreign key, so the entry stays after the class is deleted
        execSQL("UPDATE SummaryEntries SET ClassId = 99999 WHERE _id = " + CLASS_ENTRY_ID);

        assertEquals(context.getString(R.string.summary_entry_deleted),
                     loadEntry(CLASS_ENTRY_ID).getText());
    }

    @Test
    public void deletedClassType() {
        execSQL("UPDATE SummaryEntries SET ClassTypeId = 99999 WHERE _id = " + ABSENCES_ENTRY_ID);

        assertEquals(context.getString(R.string.summary_entry_deleted) + "\n"
                             + context.getString(R.string.absent_num),
                     loadEntry(ABSENCES_ENTRY_ID).getText());
    }

    @Test
    public void columnsOfAnOlderDb_getOtherwiseZero() {
        // The sample DB is version 3: before "otherwise", no match was 0 points
        SQLiteJournalHelper helper = SQLiteJournalHelper.getWritableInstance(context);
        assertEquals(SQLiteJournalHelper.DB_VERSION, helper.getWritableDatabase().getVersion());
        List<SummaryEntry> entries = helper.summaryEntries.getAll(null);
        assertFalse(entries.isEmpty());
        for (SummaryEntry entry : entries) {
            assertEquals(Integer.valueOf(0), entry.getOtherwise());
        }
    }

    @Test
    public void rulesOfAnOlderDb_areAllShownInThePicker() {
        // Version 3 had no hidden rules
        SQLiteJournalHelper helper = SQLiteJournalHelper.getWritableInstance(context);
        assertFalse(helper.rules.getAll(null).isEmpty());
        assertEquals(helper.rules.getAll(null), helper.rules.getShown(null));
    }

    private void execSQL(String sql) {
        SQLiteDatabase db = SQLiteJournalHelper.getWritableInstance(context).getWritableDatabase();
        db.execSQL(sql);
    }

    private SummaryEntry loadEntry(long entryId) {
        BlankData data = BlankData.load(context, 1L, 1L, null, true);
        assertNotNull(data);
        for (SummaryEntry entry : data.summaryEntryList) {
            if (entry.getId() == entryId) return entry;
        }
        throw new AssertionError("no summary entry " + entryId);
    }
}
