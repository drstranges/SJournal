package com.drprog.sjournal.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class RegionalDefaultsTest {
    private static final String SCALE = PrefsManager.PREFS_MARK_SCALE_USER_SET;
    private static final String ABSENT = PrefsManager.PREFS_BLANK_ABSENT_SYMBOL;
    private static final String SCALE_12 = "1,2,3,4,5,6,7,8,9,10,11,12";

    private Context context;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        prefs = PrefsManager.getInstance(context).getPrefs();
        // As before the first start of this version
        prefs.edit().clear().commit();
    }

    @After
    public void tearDown() {
        prefs.edit().clear().commit();
        TestDb.resetHelpers();
    }

    @Test
    @Config(qualifiers = "pl")
    public void newUser_getsTheScaleAndTheSymbolOfTheCountry() {
        RegionalDefaults.keepForExistingUser(context);
        assertFalse(prefs.contains(SCALE));
        assertEquals("1,2,3,4,5,6", context.getString(R.string.mark_scale_set_default));
        assertEquals("nb", AbsenceSymbols.of(context).first());
    }

    @Test
    @Config(qualifiers = "pl")
    public void existingUser_keepsTheEnglishOnes() {
        createDatabase();
        RegionalDefaults.keepForExistingUser(context);
        assertEquals(SCALE_12, prefs.getString(SCALE, null));
        assertEquals("a", AbsenceSymbols.of(context).first());
    }

    @Test
    @Config(qualifiers = "pl")
    public void existingUser_keepsTheirOwnSetting() {
        createDatabase();
        prefs.edit().putString(SCALE, "2,3,4,5").putString(ABSENT, "x").commit();
        RegionalDefaults.keepForExistingUser(context);
        assertEquals("2,3,4,5", prefs.getString(SCALE, null));
        assertEquals("x", prefs.getString(ABSENT, null));
    }

    @Test
    @Config(qualifiers = "uk")
    public void existingUser_ofALanguageThereBefore_nothingIsStored() {
        createDatabase();
        RegionalDefaults.keepForExistingUser(context);
        assertFalse(prefs.contains(SCALE));
        assertFalse(prefs.contains(ABSENT));
    }

    @Test
    @Config(qualifiers = "pl")
    public void checkedOnce_aDatabaseMadeLaterChangesNothing() {
        RegionalDefaults.keepForExistingUser(context);
        createDatabase();
        RegionalDefaults.keepForExistingUser(context);
        assertFalse(prefs.contains(SCALE));
    }

    @Test
    @Config(qualifiers = "es-rPE")
    public void aCountryWithItsOwnScale() {
        assertTrue(context.getString(R.string.mark_scale_set_default).endsWith(",20"));
        // The rest is in the language's own file
        assertEquals("F", context.getString(R.string.symbol_absent));
    }

    /** What the dialogs read from these strings is there in every language. */
    @Test
    public void everyLanguage_defaultsAreValid() {
        for (String language : new String[]{"en", "ru", "uk", "es", "es-rES", "es-rCL", "es-rCO",
                "es-rPE", "es-rVE", "pt", "pt-rPT", "pl", "tr", "in", "kk", "uz"}) {
            RuntimeEnvironment.setQualifiers(language);
            String symbol = context.getString(R.string.symbol_absent);
            assertTrue(language, !symbol.isEmpty() && symbol.length() <= AbsenceSymbols.MAX_LENGTH);
            for (String mark : context.getString(R.string.mark_scale_set_default).split(",", -1)) {
                assertTrue(language + " " + mark, mark.matches("\\d+"));
            }
            assertTrue(language, Arrays.asList(context.getResources()
                    .getStringArray(R.array.encoding))
                    .contains(context.getString(R.string.import_encoding_default)));
            for (int scale : new int[]{R.string.final_scale_100, R.string.final_scale_credit}) {
                String[] lines = context.getString(scale).split("\n");
                assertTrue(language, lines.length > 1);
                for (int i = 0; i < lines.length; i++) {
                    // The last line is for anything lower
                    assertTrue(language + " " + lines[i],
                               lines[i].matches(i < lines.length - 1 ? "\\d+\\|.+" : "\\|.+"));
                }
            }
        }
    }

    private void createDatabase() {
        SQLiteJournalHelper.getWritableInstance(context).getWritableDatabase();
        assertTrue(context.getDatabasePath(SQLiteJournalHelper.DB_NAME).exists());
    }
}
