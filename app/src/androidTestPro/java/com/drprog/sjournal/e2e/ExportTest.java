package com.drprog.sjournal.e2e;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.drprog.sjournal.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasType;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The pro version saves the journal shown as a picture or a CSV file for a spreadsheet, to a
 * file the teacher picks. The system's file picker is answered with a file of the test.
 */
@RunWith(AndroidJUnit4.class)
public class ExportTest {

    private final Teacher teacher = new Teacher();

    @Rule
    public final TestRule rules = teacher.rules();

    private File file;

    @Before
    public void setUp() {
        Given.Journal journal = Given.journal("Adams", "Brown");
        long lab1 = journal.addClass("L1", "2026-09-01");
        journal.mark(journal.student(0), lab1, 5);
        // The rating: Adams 5 points, so the grade of the semester is 5
        journal.ratingColumn(lab1);
        Intents.init();
    }

    @After
    public void tearDown() {
        Intents.release();
    }

    @Test
    public void journal_savedAsAPicture() throws IOException {
        file = new File(teacher.context.getCacheDir(), "journal.png");
        teacher.launch();

        pickFile("image/png");
        teacher.menu(R.id.menu_export, R.id.menu_export_img);

        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT),
                       hasExtra(Intent.EXTRA_TITLE, "IT-11_Math_Lab")));
        Bitmap picture = BitmapFactory.decodeFile(file.getPath());
        assertNotNull("a picture is saved", picture);
        assertTrue("of the whole journal", picture.getWidth() > 100 && picture.getHeight() > 50);
    }

    @Test
    public void rating_savedAsAPicture_underTheGroupAndSubject() throws IOException {
        file = new File(teacher.context.getCacheDir(), "rating.png");
        teacher.launch();
        teacher.menu(R.id.menu_blank_type_select);

        pickFile("image/png");
        teacher.menu(R.id.menu_export, R.id.menu_export_img);

        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT),
                       hasExtra(Intent.EXTRA_TITLE, "IT-11_Math")));
        assertNotNull("a picture is saved", BitmapFactory.decodeFile(file.getPath()));
    }

    @Test
    public void journal_savedAsCsv_forASpreadsheet() throws IOException {
        file = new File(teacher.context.getCacheDir(), "journal.csv");
        teacher.launch();

        pickFile("text/csv");
        teacher.menu(R.id.menu_export, R.id.menu_export_csv);
        androidx.test.espresso.Espresso.onIdle();

        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertTrue("with a BOM, for Excel", text.startsWith("﻿"));
        assertTrue(text, text.contains("\r\n1;;Adams;Ann;;5;0\r\n"));
    }

    @Test
    public void rating_savedAsCsv_withTheFinalGradeOfTheSemester() throws IOException {
        file = new File(teacher.context.getCacheDir(), "rating.csv");
        teacher.launch();
        teacher.menu(R.id.menu_blank_type_select);

        pickFile("text/csv");
        teacher.menu(R.id.menu_export, R.id.menu_export_csv);
        androidx.test.espresso.Espresso.onIdle();

        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertTrue(text, text.contains(";" + teacher.string(R.string.final_grade) + "\r\n"));
        assertTrue("L1, results, average, final", text.contains("\r\n1;;Adams;Ann;;5;5;5.0;5\r\n"));
    }

    @Test
    public void finalGrades_savedAsAPicture_andAsCsv() throws IOException {
        String finalGrades = teacher.string(R.string.final_grades);
        file = new File(teacher.context.getCacheDir(), "final.png");
        teacher.launch();
        teacher.menu(R.id.menu_blank_final);

        pickFile("image/png");
        teacher.menu(R.id.menu_export, R.id.menu_export_img);

        intended(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT),
                       hasExtra(Intent.EXTRA_TITLE,
                                "IT-11_Math_" + finalGrades.replace(' ', '-'))));
        Bitmap picture = BitmapFactory.decodeFile(file.getPath());
        assertNotNull("a picture is saved", picture);
        assertTrue("of the whole table", picture.getWidth() > 100 && picture.getHeight() > 50);

        // The same table for a spreadsheet: a column per semester
        file = new File(teacher.context.getCacheDir(), "final.csv");
        pickFile("text/csv");
        teacher.menu(R.id.menu_export, R.id.menu_export_csv);
        androidx.test.espresso.Espresso.onIdle();

        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertTrue(text, text.contains(";" + finalGrades + ";"));
        assertTrue(text, text.contains(
                ";" + teacher.string(R.string.menu_semester_format, 1) + "\r\n"));
        assertTrue(text, text.contains("\r\n1;;Adams;Ann;;5\r\n"));
    }

    /** The system's file picker answers with the test's file. */
    private void pickFile(String type) {
        file.delete();
        intending(allOf(hasAction(Intent.ACTION_CREATE_DOCUMENT), hasType(type))).respondWith(
                new Instrumentation.ActivityResult(Activity.RESULT_OK,
                                                   new Intent().setData(Uri.fromFile(file))));
    }
}
