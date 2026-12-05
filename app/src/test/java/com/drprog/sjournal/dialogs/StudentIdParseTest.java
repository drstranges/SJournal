package com.drprog.sjournal.dialogs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** The student ID typed in StudentAUDDialog: invalid text used to crash the dialog on OK. */
public class StudentIdParseTest {

    @Test
    public void wholeNumbersAreAccepted() {
        assertEquals(Long.valueOf(1), StudentAUDDialog.parseStudentId("1"));
        assertEquals(Long.valueOf(7), StudentAUDDialog.parseStudentId("007"));
        assertEquals(Long.valueOf(Long.MAX_VALUE),
                StudentAUDDialog.parseStudentId(String.valueOf(Long.MAX_VALUE)));
    }

    @Test
    public void otherTextIsRejected() {
        assertNull(StudentAUDDialog.parseStudentId(null));
        assertNull(StudentAUDDialog.parseStudentId(""));
        assertNull(StudentAUDDialog.parseStudentId("."));
        assertNull(StudentAUDDialog.parseStudentId("12.5"));
        assertNull(StudentAUDDialog.parseStudentId("12,5"));
        assertNull(StudentAUDDialog.parseStudentId("-3"));
        assertNull(StudentAUDDialog.parseStudentId(" 3"));
        assertNull(StudentAUDDialog.parseStudentId("A12"));
        assertNull(StudentAUDDialog.parseStudentId("٣"));
    }

    @Test
    public void zeroAndOverflowAreRejected() {
        assertNull(StudentAUDDialog.parseStudentId("0"));
        assertNull(StudentAUDDialog.parseStudentId("000"));
        assertNull(StudentAUDDialog.parseStudentId("9223372036854775808"));
        assertNull(StudentAUDDialog.parseStudentId("12345678901234567890123"));
    }
}
