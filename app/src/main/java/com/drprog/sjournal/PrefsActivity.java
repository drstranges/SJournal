package com.drprog.sjournal;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceFragment;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.AbsenceSymbols;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.RunUtils;

import java.util.List;

/**
 * Created by Romka on 16.07.2014.
 */
public class PrefsActivity extends PreferenceActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.preferences_title);
    }

    @Override
    public void onBuildHeaders(List<Header> target) {
        loadHeadersFromResource(R.xml.prefs_headers, target);
    }


    public static class PrefsFragmentBlank extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.preferences_blank);
            // A longer symbol doesn't fit a cell: not saved, and the old symbols stay
            findPreference(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL)
                    .setOnPreferenceChangeListener((preference, value) -> {
                        String tooLong = AbsenceSymbols.tooLong((String) value);
                        if (tooLong == null) return true;
                        RunUtils.showToast(getActivity(), getString(
                                R.string.error_absence_symbol_too_long, tooLong,
                                AbsenceSymbols.MAX_LENGTH));
                        return false;
                    });
        }
    }

    public static class PrefsFragmentGeneral extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.preferences_general);
            CheckBoxPreference calendarSync =
                    (CheckBoxPreference) findPreference(PrefsManager.PREFS_CALENDAR_SYNC);
            String example = calendarEventExample(getActivity());
            calendarSync.setSummaryOn(
                    getString(R.string.preference_general_calendar_sync_summary_on, example));
            // Turning it on explains how an event is matched to a journal
            calendarSync.setOnPreferenceChangeListener((preference, on) -> {
                if (Boolean.TRUE.equals(on)) showCalendarSyncHelp(example);
                return true;
            });
        }

        private void showCalendarSyncHelp(String example) {
            new AlertDialog.Builder(getActivity())
                    .setTitle(R.string.calendar_sync_help_title)
                    .setMessage(getString(R.string.calendar_sync_help_message, example))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    /**
     * The title of a calendar event that opens the journal selected now, such as "IT-11 Math
     * Lab"; a made-up one if no journal is selected.
     */
    static String calendarEventExample(Context context) {
        SharedPreferences prefs = PrefsManager.getInstance(context).getPrefs();
        SQLiteJournalHelper db = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = db.groups.get(prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, -1L));
        StudySubject subject =
                db.subjects.get(prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, -1L));
        StudyClassType classType = db.classTypes.get(
                prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, -1L));
        if (group == null || subject == null || classType == null) {
            return context.getString(R.string.calendar_sync_example_default);
        }
        return group.getCode() + " " + subject.getAbbr() + " " + classType.getAbbr();
    }

    public static class PrefsFragmentBlankSummary extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.preferences_blank_results);

        }
    }

    /** Only the screens from {@code prefs_headers} can be opened by an intent extra. */
    @Override
    protected boolean isValidFragment(String fragmentName) {
        return PrefsFragmentGeneral.class.getName().equals(fragmentName)
                || PrefsFragmentBlank.class.getName().equals(fragmentName)
                || PrefsFragmentBlankSummary.class.getName().equals(fragmentName);
    }
}
