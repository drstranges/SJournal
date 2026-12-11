package com.drprog.sjournal.e2e;


import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;
import com.drprog.sjournal.blank.BlankTagHandler.CeilType;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** A new semester starts an empty journal for the same students; the past one stays. */
@RunWith(AndroidJUnit4.class)
public class SemesterTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams", "Brown");
        journal.mark(journal.student(0), journal.addClass("L1", "2026-09-01"), 9);
    }

    @Test
    public void nextSemester_startsAnEmptyJournal_andThePastOneStays() {
        teacher.launch();

        teacher.chooseSemester(2);
        assertEquals(0, teacher.classHeaders().size());
        assertEquals("the same students", 2, teacher.studentNames().size());

        // A class now is in the 2nd semester
        teacher.tapCell(teacher.firstCell(CeilType.ADD_COL_CEIL));
        teacher.type(R.id.editAbbr, "S2").ok();
        assertEquals(1, teacher.classHeaders().size());

        // Back to the 1st: its class and marks
        teacher.chooseSemester(1);
        List<String> headers = teacher.classHeaders();
        assertEquals(headers.toString(), 1, headers.size());
        assertTrue(headers.toString(), headers.get(0).startsWith("L1\n"));
        assertEquals("9", teacher.mark("Adams", "L1"));

        teacher.relaunch();
        assertEquals("9", teacher.mark("Adams", "L1"));
    }
}
