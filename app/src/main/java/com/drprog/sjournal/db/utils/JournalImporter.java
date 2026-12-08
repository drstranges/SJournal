package com.drprog.sjournal.db.utils;

import android.net.Uri;
import android.text.TextUtils;

import com.drprog.sjournal.App;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.utils.IOFiles;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Created by Romka on 11.08.2014.
 */
public class JournalImporter {
    public static final int FIELD_ID = 0;
    public static final int FIELD_LAST_NAME = 1;
    public static final int FIELD_FIRST_NAME = 2;
    public static final int FIELD_MIDDLE_NAME = 3;
    // Notes 1-3 and Note in the student dialog; the e-mail and phones they were once
    public static final int FIELD_EMAIL = 4;
    public static final int FIELD_MOB_PHONE = 5;
    public static final int FIELD_PHONE = 6;
    public static final int FIELD_NOTE = 7;

    /** "1. " or "12) " at the start of a line of a numbered list. */
    private static final Pattern LIST_NUMBER = Pattern.compile("^\\s*\\d+[.)]\\s+");

    /** The lines of a text file, joined with line breaks. */
    public static String readText(Uri fileUri, String charsetName) throws IOException {
        return TextUtils.join("\n", IOFiles.readFileEx(App.sInstance, fileUri, charsetName));
    }

    public static List<Student> importStudentsFromFile(Uri fileUri, String charsetName) {
        List<String> stringList;
        try {
            stringList = IOFiles.readFileEx(App.sInstance, fileUri, charsetName);
        } catch (IOException e) {
            return new ArrayList<Student>();
        }
        return parseStudents(stringList);
    }

    /** {@link #parseStudents(List)} of a text, e.g. one pasted from the clipboard. */
    public static List<Student> parseStudents(String text) {
        return parseStudents(Arrays.asList(text.split("\\r?\\n|\\r", -1)));
    }

    /**
     * One student per line: [Student ID;]last name;first name;middle name;email;mobile;phone;
     * note,
     * separated by ';', ',' or tabs (rows copied from a spreadsheet). Leading empty columns are
     * skipped. A field can be quoted as in CSV ("a;b", "a ""b"""), and a quoted field can go on
     * over several lines. A line with no separator, e.g. "Potter Harry James" from a document,
     * is split at spaces: [Student ID] last name, first name, and the rest is the middle name.
     * Numbering as in a list, "1." or "1)", is dropped. A Student ID has a digit, e.g. "1024" or
     * "A-1024", which a name never has.
     */
    public static List<Student> parseStudents(List<String> stringList) {
        List<Student> studentList = new ArrayList<Student>();
        String[] splitStrings;
        String pending = null;
        for (int line = 0; line < stringList.size(); line++) {
            // Tabs separate the columns of a spreadsheet; other control characters are noise
            String string = stringList.get(line).replaceAll("[\\p{C}&&[^\\t]]", "");
            if (pending != null) {
                string = pending + " " + string;
            } else {
                string = LIST_NUMBER.matcher(string).replaceFirst("");
            }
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
            Student student = new Student();
            if (splitStrings.length > initPos + 1 && isStudentId(splitStrings[initPos])) {
                student.setNumber(splitStrings[initPos]);
                initPos++;
            }
            // The fields after the Student ID: the last name at FIELD_LAST_NAME
            initPos -= FIELD_LAST_NAME;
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
            // Any text, as typed in the student dialog
            if (length > FIELD_EMAIL) {
                student.setEmail(textOrNull(splitStrings[initPos + FIELD_EMAIL]));
            }
            if (length > FIELD_MOB_PHONE) {
                student.setMobilePhone(textOrNull(splitStrings[initPos + FIELD_MOB_PHONE]));
            }
            if (length > FIELD_PHONE) {
                student.setPhone(textOrNull(splitStrings[initPos + FIELD_PHONE]));
            }
            if (length > FIELD_NOTE) {
                student.setNote(textOrNull(splitStrings[initPos + FIELD_NOTE]));
            }
            studentList.add(student);
        }


        return studentList;
    }

    /**
     * The trimmed fields of a line, separated by ';' if there is one outside quoted fields, else
     * by tabs, else by ','; with none of them, by spaces (see {@link #parseStudents(List)}).
     * Trailing empty fields are dropped. Null if a quoted field is not closed at the end of
     * the line, unless it is the last line: then the field takes the rest of it.
     */
    static String[] splitFields(String line, boolean isLastLine) {
        List<String> fields = new ArrayList<String>();
        StringBuilder unquoted = new StringBuilder();
        boolean closed = splitFields(line, ',', fields, unquoted);
        if (unquoted.indexOf(";") >= 0) {
            fields.clear();
            closed = splitFields(line, ';', fields, null);
        } else if (unquoted.toString().trim().indexOf('\t') >= 0) {
            // Between columns, not only trailing: a spreadsheet row, where a ',' is text
            fields.clear();
            closed = splitFields(line, '\t', fields, null);
        } else if (closed && fields.size() == 1 && unquoted.toString().equals(line)) {
            fields = splitWords(fields.get(0));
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

    /** [Student ID] last name, first name, then the rest as the middle name. */
    private static List<String> splitWords(String text) {
        List<String> fields = new ArrayList<String>();
        if (text.isEmpty()) return fields;
        int max = 3;
        String rest = text;
        while (true) {
            int space = indexOfSpace(rest);
            if (space < 0 || fields.size() == max - 1) break;
            String word = rest.substring(0, space);
            // A Student ID before the names
            if (fields.isEmpty() && isStudentId(word)) max = 4;
            fields.add(word);
            rest = rest.substring(space).trim();
        }
        fields.add(rest);
        return fields;
    }

    private static int indexOfSpace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) return i;
        }
        return -1;
    }

    /** A word with a digit, e.g. "1024" or "A-1024": no name looks like that. */
    static boolean isStudentId(String str) {
        return str.matches("\\S*\\d\\S*");
    }

    private static String textOrNull(String field) {
        return field.isEmpty() ? null : field;
    }

}
