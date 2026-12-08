package com.drprog.sjournal.blank;

import com.drprog.sjournal.db.entity.Student;

import org.junit.Test;

import static com.drprog.sjournal.blank.StudentNameFormat.LAST_F;
import static com.drprog.sjournal.blank.StudentNameFormat.LAST_FIRST;
import static com.drprog.sjournal.blank.StudentNameFormat.LAST_FIRST_M;
import static com.drprog.sjournal.blank.StudentNameFormat.LAST_FIRST_MIDDLE;
import static com.drprog.sjournal.blank.StudentNameFormat.LAST_F_M;
import static org.junit.Assert.assertEquals;

public class StudentNameFormatTest {

    private static final Student TARAS =
            new Student(1L, "Шевченко", "Тарас", "Григорович", null, null, null, null);
    private static final Student LESIA =
            new Student(2L, "Українка", "Леся", "", null, null, null, null);

    @Test
    public void withMiddleName() {
        assertEquals("Шевченко Т.Г.", StudentNameFormat.format(TARAS, LAST_F_M));
        assertEquals("Шевченко Тарас Григорович",
                     StudentNameFormat.format(TARAS, LAST_FIRST_MIDDLE));
        assertEquals("Шевченко Тарас Г.", StudentNameFormat.format(TARAS, LAST_FIRST_M));
        assertEquals("Шевченко Тарас", StudentNameFormat.format(TARAS, LAST_FIRST));
        assertEquals("Шевченко Т.", StudentNameFormat.format(TARAS, LAST_F));
    }

    @Test
    public void withoutMiddleName_sameFormatWithoutIt() {
        assertEquals("Українка Л.", StudentNameFormat.format(LESIA, LAST_F_M));
        assertEquals("Українка Леся", StudentNameFormat.format(LESIA, LAST_FIRST_MIDDLE));
        assertEquals("Українка Леся", StudentNameFormat.format(LESIA, LAST_FIRST_M));
        assertEquals("Українка Леся", StudentNameFormat.format(LESIA, LAST_FIRST));
        assertEquals("Українка Л.", StudentNameFormat.format(LESIA, LAST_F));
    }

    @Test
    public void theLeader_isMarkedAfterTheName_beforeTheStudentId() {
        Student student = new Student(3L, "Potter", "Harry", null, null, null, null, null);
        student.setNumber("A-1024");
        assertEquals("Potter H. ★ · A-1024", StudentNameFormat.format(student, LAST_F, true, true));
        assertEquals("Potter H. ★", StudentNameFormat.format(student, LAST_F, false, true));
        assertEquals("Potter H. · A-1024", StudentNameFormat.format(student, LAST_F, true, false));
    }
}
