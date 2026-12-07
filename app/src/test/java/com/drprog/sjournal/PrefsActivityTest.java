package com.drprog.sjournal;

import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.preference.CheckBoxPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceFragment;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The fragment extra of the intent can open only the app's own settings screens; calendar sync
 * explains how an event is matched to a journal.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class PrefsActivityTest {

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void calendarSync_turnedOn_explainsHowEventsAreMatched_withTheJournalOpen() {
        Context context = RuntimeEnvironment.getApplication();
        SQLiteJournalHelper db = SQLiteJournalHelper.getWritableInstance(context);
        PrefsManager.getInstance(context).getPrefs().edit()
                .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID,
                         db.groups.insert(new StudyGroup(null, "IT-21")))
                .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID,
                         db.subjects.insert(new StudySubject(null, "Algebra", "Alg", -1)))
                .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID,
                         db.classTypes.insert(new StudyClassType(null, "Lecture", "Lec", -1)))
                .commit();
        CheckBoxPreference sync = calendarSync();

        assertEquals(context.getString(R.string.preference_general_calendar_sync_summary_on,
                                       "IT-21 Alg Lec"), sync.getSummaryOn());
        assertTrue(sync.getOnPreferenceChangeListener().onPreferenceChange(sync, true));
        assertEquals(context.getString(R.string.calendar_sync_help_message, "IT-21 Alg Lec"),
                     org.robolectric.Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog())
                             .getMessage().toString());
    }

    @Test
    public void calendarSync_withoutAJournal_explainedWithAnExample() {
        Context context = RuntimeEnvironment.getApplication();
        CheckBoxPreference sync = calendarSync();

        assertEquals(context.getString(R.string.preference_general_calendar_sync_summary_on,
                                       "IT-11 Math Lab"), sync.getSummaryOn());
    }

    @Test
    public void calendarSync_turnedOff_explainsNothing() {
        CheckBoxPreference sync = calendarSync();

        assertTrue(sync.getOnPreferenceChangeListener().onPreferenceChange(sync, false));
        assertNull(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void absenceSymbol_longerThanThree_isNotSaved() {
        Context context = RuntimeEnvironment.getApplication();
        Preference symbols = blankPreference(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL);

        assertFalse(symbols.getOnPreferenceChangeListener()
                            .onPreferenceChange(symbols, "н, abcd"));
        assertEquals(context.getString(R.string.error_absence_symbol_too_long, "abcd", 3),
                     ShadowToast.getTextOfLatestToast());
        assertTrue(symbols.getOnPreferenceChangeListener()
                           .onPreferenceChange(symbols, " н , нп, abc "));
    }

    private static Preference blankPreference(String key) {
        PrefsActivity activity = start(PrefsActivity.PrefsFragmentBlank.class.getName());
        for (Fragment fragment : activity.getFragmentManager().getFragments()) {
            if (fragment instanceof PreferenceFragment) {
                return ((PreferenceFragment) fragment).findPreference(key);
            }
        }
        throw new AssertionError("no settings screen");
    }

    private static CheckBoxPreference calendarSync() {
        PrefsActivity activity = start(PrefsActivity.PrefsFragmentGeneral.class.getName());
        for (Fragment fragment : activity.getFragmentManager().getFragments()) {
            if (fragment instanceof PreferenceFragment) {
                return (CheckBoxPreference) ((PreferenceFragment) fragment)
                        .findPreference(PrefsManager.PREFS_CALENDAR_SYNC);
            }
        }
        throw new AssertionError("no settings screen");
    }

    @Test
    public void opensOwnSettingsScreens() {
        for (Class<?> screen : new Class<?>[]{PrefsActivity.PrefsFragmentGeneral.class,
                PrefsActivity.PrefsFragmentBlank.class,
                PrefsActivity.PrefsFragmentBlankSummary.class}) {
            PrefsActivity activity = start(screen.getName());
            boolean shown = false;
            for (Fragment fragment : activity.getFragmentManager().getFragments()) {
                shown |= screen.isInstance(fragment);
            }
            assertTrue(screen.getSimpleName(), shown);
        }
    }

    @Test
    public void refusesOtherFragments() {
        try {
            start(Fragment.class.getName());
            fail("any fragment of the app could be opened with its arguments");
        } catch (IllegalArgumentException expected) {
        }
    }

    private static PrefsActivity start(String fragmentName) {
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), PrefsActivity.class)
                .putExtra(PreferenceActivity.EXTRA_SHOW_FRAGMENT, fragmentName);
        return Robolectric.buildActivity(PrefsActivity.class, intent).setup().get();
    }
}
