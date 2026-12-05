package com.drprog.sjournal.db.utils;

import com.drprog.sjournal.db.entity.Rule;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * How a summary rule turns a mark, a note or a number of absences into points: "sign argument
 * ⇒ points", or no match, and then the next rule is tried.
 */
public class RulesTest {

    private static final int POINTS = 10;

    @Test
    public void numbers_everySign_bothWays() {
        assertMatches(CompareSign.GREATER, 6, 5, true);
        assertMatches(CompareSign.GREATER, 5, 5, false);
        assertMatches(CompareSign.GREATER_EQUAL, 5, 5, true);
        assertMatches(CompareSign.GREATER_EQUAL, 4, 5, false);
        assertMatches(CompareSign.LESS, 4, 5, true);
        assertMatches(CompareSign.LESS, 5, 5, false);
        assertMatches(CompareSign.LESS_EQUAL, 5, 5, true);
        assertMatches(CompareSign.LESS_EQUAL, 6, 5, false);
        assertMatches(CompareSign.EQUAL, 5, 5, true);
        assertMatches(CompareSign.EQUAL, 4, 5, false);
        assertMatches(CompareSign.NOT_EQUAL, 4, 5, true);
        assertMatches(CompareSign.NOT_EQUAL, 5, 5, false);
    }

    @Test
    public void texts_onlyEqualAndNotEqualCompare() {
        assertEquals(Integer.valueOf(POINTS), CompareSign.EQUAL.applyTo("+", "+", POINTS));
        assertNull(CompareSign.EQUAL.applyTo("-", "+", POINTS));
        assertNull(CompareSign.EQUAL.applyTo(null, "+", POINTS));
        assertEquals(Integer.valueOf(POINTS), CompareSign.EQUAL.applyTo(null, null, POINTS));
        assertEquals(Integer.valueOf(POINTS), CompareSign.NOT_EQUAL.applyTo("-", "+", POINTS));
        assertNull(CompareSign.NOT_EQUAL.applyTo("+", "+", POINTS));
        assertEquals(Integer.valueOf(POINTS), CompareSign.NOT_EQUAL.applyTo(null, "+", POINTS));
        assertNull(CompareSign.NOT_EQUAL.applyTo(null, null, POINTS));
        for (CompareSign sign : new CompareSign[]{CompareSign.GREATER, CompareSign.GREATER_EQUAL,
                CompareSign.LESS, CompareSign.LESS_EQUAL}) {
            assertNull(sign + " on texts", sign.applyTo("b", "a", POINTS));
        }
    }

    @Test
    public void signs_storedByTheirIds_andCycledInTheRuleDialog() {
        for (CompareSign sign : CompareSign.values()) {
            assertEquals(sign, CompareSign.getById(sign.getId()));
            assertEquals(sign.toString(), sign.getSign());
        }
        assertNull(CompareSign.getById(99));
        assertEquals(CompareSign.GREATER_EQUAL, CompareSign.GREATER.getNext(false));
        assertNull("the last one, not looping", CompareSign.NOT_EQUAL.getNext(false));
        assertEquals("the last one, looping", CompareSign.GREATER, CompareSign.NOT_EQUAL.getNext(true));
    }

    @Test
    public void numberRule_comparesMarksAsNumbers() {
        Rule rule = new Rule(CompareSign.GREATER_EQUAL, "10", POINTS);

        assertEquals("not as texts: \"9\" > \"10\"", null, rule.applyTo("9"));
        assertEquals(Integer.valueOf(POINTS), rule.applyTo("12"));
        assertEquals(Integer.valueOf(POINTS), rule.applyTo(10));
        assertNull("a note is not a number", rule.applyTo("+"));
        assertNull(rule.applyTo((String) null));
    }

    @Test
    public void textRule_matchesNotesOnly() {
        Rule rule = new Rule(CompareSign.EQUAL, "+", POINTS);

        assertEquals(Integer.valueOf(POINTS), rule.applyTo("+"));
        assertNull(rule.applyTo("5"));
        assertNull("absences are numbers", rule.applyTo(1));
    }

    @Test
    public void ruleWithANumberArgument_matchesANoteWithTheSameText() {
        Rule rule = new Rule(CompareSign.NOT_EQUAL, "0", POINTS);

        assertEquals(Integer.valueOf(POINTS), rule.applyTo("+"));
        assertNull(rule.applyTo("0"));
    }

    private static void assertMatches(CompareSign sign, int x, int y, boolean matches) {
        String what = x + " " + sign + " " + y;
        assertEquals(what, matches ? Integer.valueOf(POINTS) : null, sign.applyTo(x, y, POINTS));
        assertEquals(what + " as a rule", matches ? Integer.valueOf(POINTS) : null,
                     new Rule(sign, String.valueOf(y), POINTS).applyTo(String.valueOf(x)));
    }
}
