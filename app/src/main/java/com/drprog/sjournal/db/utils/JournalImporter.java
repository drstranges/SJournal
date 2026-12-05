package com.drprog.sjournal.db.utils;

import android.net.Uri;

import com.drprog.sjournal.App;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.utils.IOFiles;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Created by Romka on 11.08.2014.
 */
public class JournalImporter {
    public static final int FIELD_ID = 0;
    public static final int FIELD_LAST_NAME = 1;
    public static final int FIELD_FIRST_NAME = 2;
    public static final int FIELD_MIDDLE_NAME = 3;
    public static final int FIELD_EMAIL = 4;
    public static final int FIELD_MOB_PHONE = 5;
    public static final int FIELD_PHONE = 6;
    public static final int FIELD_NOTE = 7;

    public static List<Student> importStudentsFromFile(Uri fileUri, String charsetName) {
        List<String> stringList;
        try {
            stringList = IOFiles.readFileEx(App.sInstance, fileUri, charsetName);
        } catch (IOException e) {
            return new ArrayList<Student>();
        }
        return parseStudents(stringList);
    }

    /**
     * One student per line: [id;]last name;first name;middle name;email;mobile;phone;note,
     * separated by ';' or ','. Leading empty columns are skipped. A field can be quoted as in
     * CSV ("a;b", "a ""b"""), and a quoted field can go on over several lines.
     */
    public static List<Student> parseStudents(List<String> stringList) {
        List<Student> studentList = new ArrayList<Student>();
        String[] splitStrings;
        boolean isWithId;
        String numStr;
        String pending = null;
        for (int line = 0; line < stringList.size(); line++) {
            String string = stringList.get(line).replaceAll("\\p{C}", "");
            if (pending != null) string = pending + " " + string;
            splitStrings = splitFields(string, line == stringList.size() - 1);
            if (splitStrings == null) {
                // A quoted field goes on in the next line
                pending = string;
                continue;
            }
            pending = null;
            // A blank line or empty columns only
            if (splitStrings.length == 0) continue;
            int initPos = 0;
            while (splitStrings.length > initPos + 1 && splitStrings[initPos].equals("")) {
                initPos++;
            }
            if (splitStrings.length < initPos + FIELD_ID + 1) continue;
            isWithId = isNumeric(splitStrings[initPos + FIELD_ID]);
            Student student = new Student();
            if (isWithId) {
                try {
                    student.setId(Long.parseLong(splitStrings[initPos + FIELD_ID]));
                } catch (NumberFormatException e) {
                    // Too long: shown as an invalid ID in the preview and not imported
                    student.setId(-1L);
                }
            } else { initPos--; }
            int length = splitStrings.length - initPos;
            if (length > FIELD_LAST_NAME) {
                student.setLastName(splitStrings[initPos + FIELD_LAST_NAME]);
            }
            if (length > FIELD_FIRST_NAME) {
                student.setFirstName(splitStrings[initPos + FIELD_FIRST_NAME]);
            }
            if (length > FIELD_MIDDLE_NAME) {
                student.setMiddleName(splitStrings[initPos + FIELD_MIDDLE_NAME]);
            }
            if (length > FIELD_EMAIL) { student.setEmail(splitStrings[initPos + FIELD_EMAIL]); }
            if (length > FIELD_MOB_PHONE) {
                numStr = getNumeric(splitStrings[initPos + FIELD_MOB_PHONE]);
                if (!numStr.isEmpty()) { student.setMobilePhone(numStr); }
            }
            if (length > FIELD_PHONE) {
                numStr = getNumeric(splitStrings[initPos + FIELD_PHONE]);
                if (!numStr.isEmpty()) { student.setPhone(numStr); }
            }
            if (length > FIELD_NOTE) { student.setNote(splitStrings[initPos + FIELD_NOTE]); }
            studentList.add(student);
        }


        return studentList;
    }

    /**
     * The trimmed fields of a line, separated by ';' if there is one outside quoted fields, or by
     * ','. Trailing empty fields are dropped. Null if a quoted field is not closed at the end of
     * the line, unless it is the last line: then the field takes the rest of it.
     */
    static String[] splitFields(String line, boolean isLastLine) {
        List<String> fields = new ArrayList<String>();
        StringBuilder unquoted = new StringBuilder();
        boolean closed = splitFields(line, ',', fields, unquoted);
        if (unquoted.indexOf(";") >= 0) {
            fields.clear();
            closed = splitFields(line, ';', fields, null);
        }
        if (!closed && !isLastLine) return null;
        int size = fields.size();
        while (size > 0 && fields.get(size - 1).isEmpty()) size--;
        return fields.subList(0, size).toArray(new String[0]);
    }

    /**
     * Adds the fields of the line to the list, and the text outside quoted fields to
     * {@code unquoted} if not null; false if a quoted field is not closed.
     */
    private static boolean splitFields(String line, char separator, List<String> fields,
                                       StringBuilder unquoted) {
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c != '"') {
                    field.append(c);
                } else if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    inQuotes = false;
                }
                continue;
            }
            if (unquoted != null) unquoted.append(c);
            if (c == separator) {
                fields.add(field.toString().trim());
                field.setLength(0);
            } else if (c == '"' && field.toString().trim().isEmpty()) {
                // Only a quote at the start of a field quotes it
                inQuotes = true;
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        fields.add(field.toString().trim());
        return !inQuotes;
    }

    public static boolean isNumeric(String str) {
        return str.matches("\\d+");  //match a number with optional '-' and decimal.
    }

    public static String getNumeric(String str) {
        return str.replaceAll("[^\\d]", "");
    }

}
