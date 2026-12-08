package com.drprog.sjournal.blank;

import com.drprog.sjournal.db.entity.Student;

/** A student's name as set in the blank settings (PREFS_BLANK_NAME_FORMAT). */
final class StudentNameFormat {
    static final int LAST_F_M = 0;
    static final int LAST_FIRST_MIDDLE = 1;
    static final int LAST_FIRST_M = 2;
    static final int LAST_FIRST = 3;
    static final int LAST_F = 4;

    private StudentNameFormat() {
    }

    /** Marks the group leader, after the name. */
    static final String LEADER_MARK = "★";

    /**
     * The name, the leader's mark, then the Student ID if it has one, e.g.
     * "Potter H. ★ · A-1024".
     */
    static String format(Student student, int format, boolean withNumber, boolean isLeader) {
        String name = format(student, format);
        if (isLeader) name = name + " " + LEADER_MARK;
        String number = student.getNumber();
        return withNumber && number != null && !number.isEmpty() ? name + " · " + number : name;
    }

    static String format(Student student, int format) {
        String middleName = student.getMiddleName();
        if (middleName == null || middleName.equals("")) {
            // The same format without the middle name
            if (format == LAST_F_M) {
                format = LAST_F;
            } else if (format != LAST_F) {
                format = LAST_FIRST;
            }
        }
        switch (format) {
            case LAST_F_M:
                return String.format("%s %c.%c.", student.getLastName(),
                                     student.getFirstName().charAt(0), middleName.charAt(0));
            case LAST_FIRST_MIDDLE:
                return String.format("%s %s %s", student.getLastName(), student.getFirstName(),
                                     middleName);
            case LAST_FIRST_M:
                return String.format("%s %s %c.", student.getLastName(), student.getFirstName(),
                                     middleName.charAt(0));
            case LAST_FIRST:
                return String.format("%s %s", student.getLastName(), student.getFirstName());
            case LAST_F:
                return String.format("%s %c.", student.getLastName(),
                                     student.getFirstName().charAt(0));
            default:
                return "err";
        }
    }
}
