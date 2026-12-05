package com.drprog.sjournal.sample;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.widget.LinearLayout;

import com.drprog.sjournal.blank.BlankLoader;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Opens the sample DB (similar to the DBs of production users) with the current code and
 * renders every journal view, to catch regressions in the schema handling and loading code.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SampleDbTest {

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
    public void sampleDbOpensWithExpectedContent() {
        SQLiteDatabase db = SQLiteJournalHelper.getWritableInstance(context).getWritableDatabase();
        assertEquals(SQLiteJournalHelper.DB_VERSION, db.getVersion());
        assertEquals(4, count(db, "Groups"));
        assertEquals(137, count(db, "Students"));
        assertEquals(143, count(db, "GroupManagement"));
        assertEquals(10, count(db, "Subjects"));
        assertEquals(4, count(db, "ClassTypes"));
        assertEquals(988, count(db, "Classes"));
        assertEquals(17933, count(db, "Marks"));
        assertEquals(160, count(db, "SummaryEntries"));
        assertEquals(6, count(db, "Rules"));
        assertEquals(400, count(db, "RuleManagement"));
    }

    @Test
    public void everyClassAndSummaryBlankRenders() {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        List<StudyGroup> groups = dbHelper.groups.getAll(null);
        int rendered = 0;
        for (StudyGroup group : groups) {
            List<StudySubject> subjects = dbHelper.subjects.getAllByFilter(group.getId(), null);
            assertEquals(group.getCode(), 5, subjects.size());
            for (StudySubject subject : subjects) {
                List<StudyClassType> classTypes =
                        dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId());
                assertTrue(classTypes.size() >= 3);
                for (StudyClassType classType : classTypes) {
                    BlankLoader loader = new BlankLoader(context, group.getId(), subject.getId(),
                                                         classType.getId(), false, null, false);
                    LinearLayout blank = loader.loadInBackground();
                    assertNotNull(group.getCode() + "/" + subject + "/" + classType, blank);
                    assertTrue(blank.getChildCount() > 0);
                    rendered++;
                }
                BlankLoader summaryLoader = new BlankLoader(context, group.getId(),
                                                            subject.getId(), null, false, null,
                                                            true);
                LinearLayout summary = summaryLoader.loadInBackground();
                assertNotNull(group.getCode() + "/" + subject + "/summary", summary);
                assertTrue(summary.getChildCount() > 0);
                rendered++;
            }
        }
        // 20 group/subject pairs x 3 class types + 9 pairs with labs + 20 summaries
        assertEquals(89, rendered);
    }

    @Test
    public void blankWithClassesWithoutAbbreviation_renders() {
        // DBs migrated from v2 can have NULL abbreviations
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        long groupId, subjectId, classTypeId;
        try (Cursor cur = db.rawQuery("select GroupId, SubjectId, ClassTypeId from Classes limit 1",
                                      null)) {
            cur.moveToFirst();
            groupId = cur.getLong(0);
            subjectId = cur.getLong(1);
            classTypeId = cur.getLong(2);
        }
        db.execSQL("update Classes set Abbr = null where GroupId = ? and SubjectId = ?",
                   new Object[]{groupId, subjectId});

        for (int classStyle = 0; classStyle <= 2; classStyle++) {
            PrefsManager.getInstance(context).getPrefs().edit()
                    .putString(PrefsManager.PREFS_BLANK_CLASS_STYLE, String.valueOf(classStyle))
                    .commit();
            BlankLoader loader = new BlankLoader(context, groupId, subjectId, classTypeId, false,
                                                 null, false);
            LinearLayout blank = loader.loadInBackground();
            assertNotNull("class style " + classStyle, blank);
        }
        List<StudyClass> classes = new ArrayList<StudyClass>();
        classes.addAll(dbHelper.classes.getClasses(groupId, subjectId, classTypeId, 1));
        classes.addAll(dbHelper.classes.getClasses(groupId, subjectId, classTypeId, 2));
        assertFalse(classes.isEmpty());
        for (StudyClass studyClass : classes) {
            assertEquals("", studyClass.getAbbr());
        }
    }

    private static int count(SQLiteDatabase db, String table) {
        try (Cursor cur = db.rawQuery("select count(*) from " + table, null)) {
            cur.moveToFirst();
            return cur.getInt(0);
        }
    }
}
