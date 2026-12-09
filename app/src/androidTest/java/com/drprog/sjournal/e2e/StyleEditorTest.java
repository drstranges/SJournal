package com.drprog.sjournal.e2e;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankStyleFragment;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The editor of the journal's style opens over the journal, turns, and closes. */
@RunWith(AndroidJUnit4.class)
public class StyleEditorTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams", "Brown");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 5);
    }

    @Test
    public void editorOpened_turned_andClosedWithoutChanges() {
        teacher.launch();

        teacher.menu(R.id.menu_blank_style);
        assertTrue(teacher.isShown(BlankStyleFragment.TAG));

        teacher.rotate();
        assertTrue("still editing", teacher.isShown(BlankStyleFragment.TAG));

        teacher.back();
        assertFalse("no changes: no question", teacher.isShown(BlankStyleFragment.TAG));
        assertEquals("5", teacher.mark("Adams", "L1"));
    }
}
