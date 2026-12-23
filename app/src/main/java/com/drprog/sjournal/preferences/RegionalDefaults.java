package com.drprog.sjournal.preferences;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.LocaleList;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The mark scale and the absence symbol start as is usual in the language's country. Someone who
 * used the app before their language was added keeps those they had: rating rules such as
 * "= a" compare a plain absence with the symbol shown for it.
 */
public final class RegionalDefaults {
    static final String PREFS_CHECKED = "PREFS_REGIONAL_DEFAULTS_CHECKED";

    /** The languages added after 0.13.0; "in" is what Java called Indonesian, "id". */
    private static final List<String> ADDED_LANGUAGES =
            Arrays.asList("es", "pt", "pl", "tr", "in", "id", "kk", "uz");

    private RegionalDefaults() {
    }

    /** Once, before the database is opened: with one there already, the app was in use. */
    public static void keepForExistingUser(Context context) {
        SharedPreferences prefs = PrefsManager.getInstance(context).getPrefs();
        if (prefs.contains(PREFS_CHECKED)) return;
        SharedPreferences.Editor editor = prefs.edit().putBoolean(PREFS_CHECKED, true);
        if (context.getDatabasePath(SQLiteJournalHelper.DB_NAME).exists()) {
            Context before = withoutAddedLanguages(context);
            keep(prefs, editor, PrefsManager.PREFS_MARK_SCALE_USER_SET, context, before,
                 R.string.mark_scale_set_default);
            keep(prefs, editor, PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, context, before,
                 R.string.symbol_absent);
        }
        editor.apply();
    }

    private static void keep(SharedPreferences prefs, SharedPreferences.Editor editor, String key,
            Context now, Context before, int defaultRes) {
        String old = before.getString(defaultRes);
        if (!prefs.contains(key) && !old.equals(now.getString(defaultRes))) {
            editor.putString(key, old);
        }
    }

    /** The app in the language it was shown in before: the user's next one, or English. */
    // A bundle installs every language of the user's list, and English is always there
    @SuppressLint("AppBundleLocaleChanges")
    private static Context withoutAddedLanguages(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        LocaleList locales = config.getLocales();
        List<Locale> left = new ArrayList<Locale>();
        for (int i = 0; i < locales.size(); i++) {
            if (!ADDED_LANGUAGES.contains(locales.get(i).getLanguage())) left.add(locales.get(i));
        }
        if (left.isEmpty()) left.add(Locale.ENGLISH);
        config.setLocales(new LocaleList(left.toArray(new Locale[0])));
        return context.createConfigurationContext(config);
    }
}
