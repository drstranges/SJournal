package com.drprog.sjournal.blank;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

/** The date in a class's header is short enough for the column in every language. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ClassDateTest {

    @Test
    public void yearHasTwoDigits_theRestIsAsUsualThere() {
        assertDate("en-rUS", "9/1/26");
        assertDate("uk-rUA", "01.09.26");
        assertDate("pl-rPL", "1.09.26");
        assertDate("tr-rTR", "1.09.26");
        assertDate("pt-rBR", "01/09/26");
    }

    private static void assertDate(String locale, String expected) {
        RuntimeEnvironment.setQualifiers(locale);
        assertEquals(locale, expected, ClassColumns.formatDate(
                RuntimeEnvironment.getApplication(), "2026-09-01"));
    }
}
