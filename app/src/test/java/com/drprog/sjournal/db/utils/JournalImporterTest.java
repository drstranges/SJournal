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

        assertEquals(Long.valueOf(12), student.getId());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("Григорович", student.getMiddleName());
        assertEquals("taras@example.com", student.getEmail());
        assertEquals("phones keep digits only", "380501234567", student.getMobilePhone());
        assertEquals("0441234567", student.getPhone());
        assertEquals("Поет", student.getNote());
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

        assertEquals(Long.valueOf(7), student.getId());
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
        assertEquals(Long.valueOf(12), withId.getId());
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

        assertEquals(Long.valueOf(12), student.getId());
        assertEquals("Шевченко", student.getLastName());
        assertEquals("Тарас", student.getFirstName());
        assertEquals("taras@example.com", student.getEmail());

        Student commaSeparated = parseOne("Шевченко, Тарас");
        assertEquals("Тарас", commaSeparated.getFirstName());
    }

    @Test
    public void idTooBigForLong_isShownAsInvalidId() {
        Student student = parseOne("123456789012345678901;Шевченко;Тарас");

        assertEquals("the column is still the ID", "Шевченко", student.getLastName());
        assertEquals(Student.CODE_ERROR_ID, student.isValid());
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

    private static Student parseOne(String line) {
        List<Student> students = JournalImporter.parseStudents(Arrays.asList(line));
        assertEquals(1, students.size());
        return students.get(0);
    }
}
