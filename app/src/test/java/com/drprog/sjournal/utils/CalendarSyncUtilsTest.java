package com.drprog.sjournal.utils;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.CalendarContract;

import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CalendarSyncUtilsTest {

    private static final List<String> eventTitles = new ArrayList<String>();

    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        eventTitles.clear();
        Robolectric.setupContentProvider(FakeCalendarProvider.class, CalendarContract.AUTHORITY);
    }

    @Test
    public void containsWord_matchesWholeWordsIgnoringCase() {
        assertTrue(CalendarSyncUtils.containsWord("Лк ВМ КН-21", "кн-21"));
        assertTrue(CalendarSyncUtils.containsWord("КН-21: ВМ (Лк)", "Лк"));
        assertTrue(CalendarSyncUtils.containsWord("ВМ, лк, кн-21", "ЛК"));
        assertTrue(CalendarSyncUtils.containsWord("Лекція\nКН-21", "КН-21"));
        assertFalse(CalendarSyncUtils.containsWord("Лк ВМ КН-211", "КН-21"));
        assertFalse(CalendarSyncUtils.containsWord("Лк ВМ КН-21а", "КН-21"));
        assertFalse(CalendarSyncUtils.containsWord("Лабораторна", "Лаб"));
        assertFalse(CalendarSyncUtils.containsWord("Програмування", "Прог"));
    }

    @Test
    public void containsWord_treatsRegexCharactersLiterally() {
        assertTrue(CalendarSyncUtils.containsWord("C++ Лб ІТ-1(", "C++"));
        assertTrue(CalendarSyncUtils.containsWord("C++ Лб ІТ-1(", "ІТ-1("));
        assertTrue(CalendarSyncUtils.containsWord("Пз [КН-21] ВМ", "[КН-21]"));
        assertFalse(CalendarSyncUtils.containsWord("C Лб", "C++"));
        assertFalse(CalendarSyncUtils.containsWord("Лб КН.21", "КН*21"));
    }

    @Test
    public void containsWord_ignoresMissingWords() {
        assertFalse(CalendarSyncUtils.containsWord("Лк ВМ КН-21", null));
        assertFalse(CalendarSyncUtils.containsWord("Лк ВМ КН-21", ""));
        assertFalse(CalendarSyncUtils.containsWord(null, "Лк"));
    }

    @Test
    public void syncCalendarEvents_findsEventWithRegexCharactersInNames() {
        eventTitles.add("Нарада кафедри");
        eventTitles.add("ІТ-1( C++ Лб");
        List<StudyGroup> groups = Arrays.asList(new StudyGroup(1L, "КН-21"),
                                                new StudyGroup(2L, "ІТ-1("));
        List<StudySubject> subjects = Arrays.asList(new StudySubject(10L, "Вища математика", "ВМ", -1),
                                                    new StudySubject(11L, "Програмування C++", "C++", -1));
        List<StudyClassType> classTypes = Arrays.asList(new StudyClassType(20L, "Лекція", "Лк", -1),
                                                        new StudyClassType(21L, "Лабораторна", "Лб", -1));

        CalendarSyncUtils.GSTHandler found =
                CalendarSyncUtils.syncCalendarEvents(context, 60_000L, groups, subjects, classTypes);

        assertNotNull(found);
        assertEquals(2L, found.groupId);
        assertEquals(11L, found.subjectId);
        assertEquals(21L, found.classTypeId);
    }

    @Test
    public void syncCalendarEvents_returnsNullWhenNothingMatches() {
        eventTitles.add("Нарада кафедри");
        List<StudyGroup> groups = Arrays.asList(new StudyGroup(1L, "КН-21)"));
        List<StudySubject> subjects = Arrays.asList(new StudySubject(10L, "Вища математика", "ВМ", -1));
        List<StudyClassType> classTypes = Arrays.asList(new StudyClassType(20L, "Лекція", "+Лк", -1));

        assertNull(CalendarSyncUtils.syncCalendarEvents(context, 60_000L, groups, subjects, classTypes));
    }

    public static class FakeCalendarProvider extends ContentProvider {
        @Override
        public boolean onCreate() {
            return true;
        }

        @Override
        public Cursor query(Uri uri, String[] projection, String selection,
                String[] selectionArgs, String sortOrder) {
            MatrixCursor cursor = new MatrixCursor(projection);
            for (String title : eventTitles) {
                cursor.addRow(new Object[]{title});
            }
            return cursor;
        }

        @Override
        public String getType(Uri uri) {
            return null;
        }

        @Override
        public Uri insert(Uri uri, ContentValues values) {
            return null;
        }

        @Override
        public int delete(Uri uri, String selection, String[] selectionArgs) {
            return 0;
        }

        @Override
        public int update(Uri uri, ContentValues values, String selection,
                String[] selectionArgs) {
            return 0;
        }
    }
}
