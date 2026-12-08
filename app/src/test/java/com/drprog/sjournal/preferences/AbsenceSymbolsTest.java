package com.drprog.sjournal.preferences;

import com.drprog.sjournal.db.entity.StudyMark;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AbsenceSymbolsTest {

    @Test
    public void symbols_separatedByCommas_trimmed_cut_andNotRepeated() {
        AbsenceSymbols symbols = AbsenceSymbols.parse(" н , нп,, н, abcdef ", "a");
        assertEquals(List.of("н", "нп", "abc"), symbols.all());
        assertEquals("н", symbols.first());
        assertTrue(symbols.hasKinds());
    }

    @Test
    public void tooLong_theFirstSymbolOverThree() {
        assertEquals("abcd", AbsenceSymbols.tooLong("н, abcd, efghi"));
        assertNull(AbsenceSymbols.tooLong(" н , нп, abc "));
        assertNull(AbsenceSymbols.tooLong(null));
    }

    @Test
    public void noSymbols_theDefaultOne() {
        assertEquals(List.of("a"), AbsenceSymbols.parse(" , ", "a").all());
        assertEquals(List.of("a"), AbsenceSymbols.parse(null, "a").all());
        assertFalse(AbsenceSymbols.parse("Н", "a").hasKinds());
    }

    @Test
    public void plainAbsence_storedWithoutASymbol_andShownWithTheFirst() {
        AbsenceSymbols symbols = AbsenceSymbols.parse("н, нп", "a");
        StudyMark plain = symbols.absence(1, 2, "н");
        assertEquals(StudyMark.TYPE_ABSENT, plain.getType());
        assertNull(plain.getSymbol());
        assertEquals("н", symbols.shownFor(plain));

        StudyMark excused = symbols.absence(1, 2, "нп");
        assertEquals("нп", excused.getSymbol());
        assertEquals("нп", symbols.shownFor(excused));
    }

    @Test
    public void after_goesThroughTheKinds_thenBackToNone() {
        AbsenceSymbols symbols = AbsenceSymbols.parse("н, нп", "a");
        assertEquals("н", symbols.after(null));
        assertEquals("нп", symbols.after("н"));
        assertNull(symbols.after("нп"));

        AbsenceSymbols single = AbsenceSymbols.parse("Н", "a");
        assertEquals("Н", single.after(null));
        assertNull(single.after("Н"));
    }
}
