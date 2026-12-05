package com.drprog.sjournal.usecase;

import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;

import com.drprog.sjournal.syncscroll.SyncedHorizontalScrollView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A journal with many classes is wider than the screen: scrolling the marks sideways scrolls
 * the class headers with them, and the other way round, so each column stays under its header.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ScrollingUseCaseTest {

    private JournalApp app;

    @Before
    public void setUp() {
        app = new JournalApp();
        JournalApp.Journal journal = app.givenJournal("Adams", "Brown");
        for (int i = 1; i <= 20; i++) {
            journal.addClass("L" + i, String.format("2026-09-%02d", i));
        }
        app.launch();
    }

    @After
    public void tearDown() {
        app.close();
    }

    @Test
    public void headersAndMarks_scrollTogether() {
        List<HorizontalScrollView> rows = new ArrayList<HorizontalScrollView>();
        collect(app.blankLayout(), rows);
        assertEquals("the headers' and the marks'", 2, rows.size());
        HorizontalScrollView headers = rows.get(0);
        HorizontalScrollView marks = rows.get(1);
        assertTrue("wider than the screen", marks.getChildAt(0).getWidth() > marks.getWidth());

        marks.scrollTo(150, 0);
        app.settle();
        assertEquals(150, marks.getScrollX());
        assertEquals(150, headers.getScrollX());

        headers.scrollTo(40, 0);
        app.settle();
        assertEquals(40, marks.getScrollX());
    }

    private static void collect(View view, List<HorizontalScrollView> found) {
        if (view instanceof SyncedHorizontalScrollView) found.add((HorizontalScrollView) view);
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                collect(((ViewGroup) view).getChildAt(i), found);
            }
        }
    }
}
