package com.drprog.sjournal.db.utils;

import android.content.Context;
import android.net.Uri;

import com.drprog.sjournal.db.entity.Student;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class JournalImporterTest {

    @Test
    public void allColumns() {
        Student student = parseOne("12;Шевченко;Тарас;Григорович;taras@example.com;"
                                           + "+38 (050) 123-45-67;044 123 45 67;Поет");

        assertNull("the key is the app's own", student.getId());
        assertEquals("12", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Григорович", student.getMiddleName());
        assertEquals("taras@example.com", student.getEmail());
        assertEquals("notes are kept as typed", "+38 (050) 123-45-67", student.getMobilePhone());
        assertEquals("044 123 45 67", student.getPhone());
        assertEquals("Поет", student.getNote());
    }

    @Test
    public void notes_areAnyText_andEmptyOnesAreLeftOut() {
        Student student = parseOne("Шевченко\tТарас\t\tКобзар\t\tАкадемік, 1860\tСтароста");

        assertEquals("Notes 1", "Кобзар", student.getEmail());
        assertNull("Notes 2", student.getMobilePhone());
        assertEquals("Notes 3", "Академік, 1860", student.getPhone());
        assertEquals("Note", "Староста", student.getNote());
    }

    @Test
    public void studentId_isAFirstColumnWithADigit() {
        Student withLetters = parseOne("A-1024;Шевченко;Тарас;Григорович");
        assertNull(withLetters.getId());
        assertEquals("A-1024", withLetters.getNumber());
        assertEquals("Шевченко", withLetters.getLastName());
        assertEquals("Григорович", withLetters.getMiddleName());

        Student tabs = parseOne("КН-7/24\tШевченко\tТарас");
        assertEquals("КН-7/24", tabs.getNumber());
        assertEquals("Тарас", tabs.getFirstName());

        Student bySpaces = parseOne("A-1024 Шевченко Тарас Григорович");
        assertEquals("A-1024", bySpaces.getNumber());
        assertEquals("Шевченко", bySpaces.getLastName());
        assertEquals("Григорович", bySpaces.getMiddleName());

        Student none = parseOne("Шевченко;Тарас");
        assertNull(none.getNumber());
        assertEquals("Шевченко", none.getLastName());
    }

    @Test
    public void withoutId() {
        Student student = parseOne("Шевченко;Тарас;;;;;Поет");

        assertNull(student.getId());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("", student.getMiddleName());
        assertNull("empty phone", student.getMobilePhone());
        assertEquals("Поет", student.getNote());
    }

    @Test
    public void commaSeparated() {
        Student student = parseOne("7,Шевченко,Тарас");

        assertEquals("7", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
    }

    @Test
    public void semicolonWinsOverCommaInText() {
        Student student = parseOne("Шевченко;Тарас;;;;;Поет, художник");

        assertEquals("Шевченко", student.getLastName());
        assertEquals("Поет, художник", student.getNote());
    }

    @Test
    public void leadingEmptyColumnsAreSkipped() {
        Student withId = parseOne(";;12;Шевченко;Тарас");
        assertEquals("12", withId.getNumber());
        assertEquals("Шевченко", withId.getLastName());
        assertEquals("Тарас", withId.getFirstName());

        Student withoutId = parseOne(";Шевченко;Тарас");
        assertNull(withoutId.getId());
        assertEquals("Шевченко", withoutId.getLastName());
    }

    @Test
    public void lastNameOnly() {
        Student student = parseOne("Шевченко");

        assertEquals("Шевченко", student.getLastName());
        assertNull(student.getFirstName());
        assertTrue("shown as an error in the preview", student.isValid() != Student.CODE_VALID);
    }

    @Test
    public void controlAndFormatCharactersAreRemoved() {
        // A BOM at the start of the file, a tab pasted from a spreadsheet
        Student student = parseOne("﻿Шевченко;Тарас\t");

        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
    }

    @Test
    public void studentPerLine() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "1;Шевченко;Тарас", "2;Українка;Леся", "3;Франко;Іван"));

        assertEquals(3, students.size());
        assertEquals("Франко", students.get(2).getLastName());
    }

    @Test
    public void blankLinesAreSkipped() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "", "1;Шевченко;Тарас", "   ", ";;;", ",,", "﻿", "2;Українка;Леся", ""));

        assertEquals(2, students.size());
        assertEquals("Шевченко", students.get(0).getLastName());
        assertEquals("Українка", students.get(1).getLastName());
    }

    @Test
    public void spacesAroundFieldsAreTrimmed() {
        Student student = parseOne(" 12 ; Шевченко ; Тарас ;; taras@example.com ");

        assertEquals("12", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("taras@example.com", student.getEmail());

        Student commaSeparated = parseOne("Шевченко, Тарас");
        assertEquals("Тарас", commaSeparated.getFirstName());
    }

    @Test
    public void longStudentId_isText_asItIs() {
        Student student = parseOne("123456789012345678901;Шевченко;Тарас");

        assertEquals("123456789012345678901", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals(Student.CODE_VALID, student.isValid());
    }

    @Test
    public void quotedFields() {
        // As saved by Excel or LibreOffice when a field has the separator or a quote in it
        Student student = parseOne("\"12\";\"Шевченко\";\"Тарас\";;;;;"
                                           + "\"Поет; художник, \"\"Кобзар\"\"\"");

        assertEquals("12", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Поет; художник, \"Кобзар\"", student.getNote());
    }

    @Test
    public void quotedFields_commaSeparated() {
        Student student = parseOne("7,\"Шевченко\",Тарас,,,,,\"Поет; художник, маляр\"");

        assertEquals("7", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Поет; художник, маляр", student.getNote());
    }

    @Test
    public void semicolonWinsOverManyCommasInText() {
        Student student = parseOne("Шевченко;Тарас;;;;;Поет, художник, маляр, гравер, етнограф, "
                                           + "фольклорист, мислитель, громадський діяч");

        assertEquals("Тарас", student.getFirstName());
        assertTrue(student.getNote().startsWith("Поет, художник"));
    }

    @Test
    public void quotedFieldOverSeveralLines() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "1;Шевченко;Тарас;;;;;\"Поет,", "художник\"", "2;Українка;Леся"));

        assertEquals(2, students.size());
        assertEquals("Поет, художник", students.get(0).getNote());
        assertEquals("Українка", students.get(1).getLastName());
    }

    @Test
    public void quoteInsideUnquotedField_isKept() {
        Student student = parseOne("Шевченко;Тарас \"Кобзар\";Григорович");

        assertEquals("Тарас \"Кобзар\"", student.getFirstName());
        assertEquals("Григорович", student.getMiddleName());
    }

    @Test
    public void unclosedQuote_takesRestOfFile() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "1;Шевченко;\"Тарас", "2;Українка;Леся"));

        assertEquals("shown in the preview, nothing is lost silently", 1, students.size());
        assertEquals("Тарас 2;Українка;Леся", students.get(0).getFirstName());
    }

    @Test
    public void emptyQuotedFieldsOnly_isSkipped() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "\"\";\"\";\"\"", "1;Шевченко;Тарас"));

        assertEquals(1, students.size());
    }

    @Test
    public void importStudentsFromFile_readsCharset() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        File file = new File(context.getCacheDir(), "students-1251.csv");
        try (Writer out = new OutputStreamWriter(new FileOutputStream(file), "windows-1251")) {
            out.write("1;Шевченко;Тарас\r\n2;Українка;Леся\r\n");
        }

        List<Student> students =
                JournalImporter.importStudentsFromFile(Uri.fromFile(file), "windows-1251");

        assertEquals(2, students.size());
        assertEquals("Українка", students.get(1).getLastName());
        assertEquals("Леся", students.get(1).getFirstName());
    }

    @Test
    public void importStudentsFromFile_missingFileGivesNoStudents() {
        Context context = RuntimeEnvironment.getApplication();
        Uri missing = Uri.fromFile(new File(context.getCacheDir(), "missing.csv"));

        assertTrue(JournalImporter.importStudentsFromFile(missing, "UTF-8").isEmpty());
    }

    @Test
    public void tabSeparated_asCopiedFromASpreadsheet() {
        Student student = parseOne("12\tШевченко\tТарас\tГригорович\t\t\t\tПоет, художник");

        assertEquals("12", student.getNumber());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Григорович", student.getMiddleName());
        assertEquals("a ',' in a cell is text", "Поет, художник", student.getNote());
    }

    @Test
    public void namesSeparatedBySpaces_asInADocument() {
        Student student = parseOne("  Шевченко  Тарас Григорович ");
        assertNull(student.getId());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Григорович", student.getMiddleName());

        Student twoNames = parseOne("Українка Леся");
        assertEquals("Леся", twoNames.getFirstName());
        assertNull(twoNames.getMiddleName());

        Student longMiddleName = parseOne("Garcia Gabriel Jose de la Concordia");
        assertEquals("Jose de la Concordia", longMiddleName.getMiddleName());

        Student withId = parseOne("12 Шевченко Тарас Григорович");
        assertEquals("12", withId.getNumber());
        assertEquals("Шевченко", withId.getLastName());
        assertEquals("Григорович", withId.getMiddleName());
    }

    @Test
    public void listNumbersAreDropped() {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(
                "1. Шевченко Тарас", "2) Українка Леся", "10.\tФранко\tІван"));

        assertEquals(3, students.size());
        assertNull(students.get(0).getId());
        assertEquals("Шевченко", students.get(0).getLastName());
        assertEquals("Українка", students.get(1).getLastName());
        assertEquals("Франко", students.get(2).getLastName());
        assertEquals("Іван", students.get(2).getFirstName());
    }

    @Test
    public void quotedNameWithSpaces_staysOneField() {
        Student student = parseOne("\"Шевченко Тарас\"");

        assertEquals("Шевченко Тарас", student.getLastName());
        assertNull(student.getFirstName());
    }

    @Test
    public void text_isSplitIntoLines() {
        List<Student> students =
                JournalImporter.parseStudents("Шевченко Тарас\r\nУкраїнка Леся\n\nФранко Іван\r");

        assertEquals(3, students.size());
        assertEquals("Франко", students.get(2).getLastName());
    }

    private static Student parseOne(String line) {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(line));
        assertEquals(1, students.size());
        return students.get(0);
    }
}
