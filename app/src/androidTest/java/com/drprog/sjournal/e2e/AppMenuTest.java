package com.drprog.sjournal.e2e;

import android.app.Activity;
import android.content.Intent;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.view.View;
import android.widget.Adapter;
import android.widget.AdapterView;

import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.drprog.sjournal.BuildConfig;
import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.preferences.PrefsManager;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasData;
import static androidx.test.espresso.matcher.PreferenceMatchers.withKey;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;

/** The app's own menu: settings, help and about. */
@RunWith(AndroidJUnit4.class)
public class AppMenuTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private Given.Journal journal;

    @Before
    public void setUp() {
        journal = Given.journal("Adams");
        journal.absent(journal.student(0), journal.addClass("L1", "2026-09-01"));
    }

    @Test
    public void everyPageOfTheSettings_opens() {
        teacher.launch();
        teacher.menu(R.id.menu_settings);

        openSettingsPage(R.string.preferences_header_general_title);
        onView(withText(teacher.string(R.string.preference_general_calendar_sync_title)))
                .check(matches(isDisplayed()));
        backToTheSettingsPages();

        openSettingsPage(R.string.preferences_header_blank_title);
        onView(withText(teacher.string(R.string.preference_edit_class_on_click_title)))
                .check(matches(isDisplayed()));
        backToTheSettingsPages();

        openSettingsPage(R.string.preferences_header_blank_summary_title);
        onView(withText(teacher.string(R.string.preference_blank_summary_show_cols_title)))
                .check(matches(isDisplayed()));
        closeSettings();

        assertEquals("back in the journal", "IT-11  |  Math - Math  |  Lab", teacher.topic());
    }

    @Test
    public void absenceSymbol_changedInTheSettings_isShownInTheJournal() {
        teacher.launch();
        assertEquals(teacher.string(R.string.symbol_absent), teacher.mark("Adams", "L1"));

        teacher.menu(R.id.menu_settings);
        openSettingsPage(R.string.preferences_header_blank_title);
        onData(withKey(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL)).inAdapterView(listOfSettings())
                .perform(click());
        onView(withId(android.R.id.edit)).inRoot(isDialog()).perform(replaceText("н"));
        teacher.alertOk();
        closeSettings();

        assertEquals("н", teacher.mark("Adams", "L1"));
    }

    @Test
    public void help_isShown_andClosed() {
        teacher.launch();
        teacher.menu(R.id.menu_help);

        onView(withText(teacher.string(R.string.help_title))).inRoot(isDialog())
                .check(matches(isDisplayed()));
        teacher.alertOk();
        onView(withText(teacher.string(R.string.help_title))).check(doesNotExist());
    }

    @Test
    public void about_showsTheVersion_andLinksToTheStore() {
        teacher.launch();
        teacher.menu(R.id.menu_about);

        onView(withId(R.id.textView1)).inRoot(isDialog())
                .check(matches(withText(containsString(BuildConfig.VERSION_NAME))));
        Intents.init();
        try {
            intending(hasAction(Intent.ACTION_VIEW)).respondWith(
                    new android.app.Instrumentation.ActivityResult(0, null));
            onView(withId(R.id.button1)).inRoot(isDialog()).perform(click());
            intended(allOf(hasAction(Intent.ACTION_VIEW),
                           hasData(BuildConfig.URI_MARKET)));
        } finally {
            Intents.release();
        }
    }

    /** The settings list their pages; on a tablet the page open is shown beside them. */
    private void openSettingsPage(int titleRes) {
        onView(allOf(withText(teacher.string(titleRes)),
                     isDescendantOfA(withId(android.R.id.list)), isDisplayed()))
                .perform(click());
    }

    /** On a phone a page covers the list of pages: Back. On a tablet the list stays. */
    private void backToTheSettingsPages() {
        if (!isTwoPane()) teacher.back();
    }

    private void closeSettings() {
        while (!(resumedActivity() instanceof MainActivity)) teacher.back();
    }

    private boolean isTwoPane() {
        // It reads a resource only: fine off the main thread
        return ((PreferenceActivity) resumedActivity()).onIsMultiPane();
    }

    private static Activity resumedActivity() {
        AtomicReference<Activity> resumed = new AtomicReference<Activity>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)) {
                resumed.set(activity);
            }
        });
        return resumed.get();
    }

    /** The list of a page's settings, not the list of pages beside it on a tablet. */
    private static Matcher<View> listOfSettings() {
        return new TypeSafeMatcher<View>() {
            @Override
            protected boolean matchesSafely(View view) {
                if (!(view instanceof AdapterView)) return false;
                Adapter adapter = ((AdapterView<?>) view).getAdapter();
                for (int i = 0; adapter != null && i < adapter.getCount(); i++) {
                    if (adapter.getItem(i) instanceof Preference) return true;
                }
                return false;
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("the list of a page's settings");
            }
        };
    }
}
