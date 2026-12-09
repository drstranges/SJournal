package com.drprog.sjournal.e2e;

import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

/** The free version offers the pro version instead of saving the journal to a file. */
@RunWith(AndroidJUnit4.class)
public class FreeVersionTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 5);
    }

    @Test
    public void picture_offersTheProVersion_insteadOfAskingForAFile() {
        assertOffersTheProVersion(R.id.menu_export_img);
    }

    @Test
    public void csv_offersTheProVersion_insteadOfAskingForAFile() {
        assertOffersTheProVersion(R.id.menu_export_csv);
    }

    private void assertOffersTheProVersion(int exportItem) {
        teacher.launch();
        Intents.init();
        try {
            teacher.menu(R.id.menu_export, exportItem);

            onView(withId(R.id.button1)).inRoot(isDialog()).check(matches(isDisplayed()));
            Intents.assertNoUnverifiedIntents();
        } finally {
            Intents.release();
        }
    }
}
