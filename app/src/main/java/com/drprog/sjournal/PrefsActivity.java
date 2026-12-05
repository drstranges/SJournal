package com.drprog.sjournal;

import android.os.Bundle;
import android.preference.PreferenceActivity;
import android.preference.PreferenceFragment;

import com.drprog.sjournal.R;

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
        }
    }

    public static class PrefsFragmentGeneral extends PreferenceFragment {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.preferences_general);

        }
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
