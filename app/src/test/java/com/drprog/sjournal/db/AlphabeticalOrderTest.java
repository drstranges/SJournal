package com.drprog.sjournal.db;

import android.content.Context;

import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** Students are listed by the alphabet of the phone's language, not by the characters' codes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AlphabeticalOrderTest {

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    @Config(qualifiers = "uk-rUA")
    public void ukrainian() {
        assertListed("Андрієнко", "Гнатюк", "Ґудзь", "Дяк", "Єременко", "Зуб", "Іваненко", "Їжак",
                     "Коваль");
    }

    @Test
    @Config(qualifiers = "tr-rTR")
    public void turkish() {
        assertListed("Can", "Çelik", "Demir", "Onur", "Öztürk", "Solak", "Şahin", "Yılmaz");
    }

    @Test
    @Config(qualifiers = "pl-rPL")
    public void polish() {
        assertListed("Lis", "Łuczak", "Mazur", "Sowa", "Śliwa", "Zając", "Żak");
    }

    @Test
    @Config(qualifiers = "kk-rKZ")
    public void kazakh() {
        assertListed("Абаев", "Әлиева", "Бекова", "Қасымов", "Мұратова");
    }

    @Test
    @Config(qualifiers = "en-rUS")
    public void sameLastName_byTheFirstName() {
        Context context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        SQLiteJournalHelper db = SQLiteJournalHelper.getWritableInstance(context);
        long group = db.groups.insert(new StudyGroup(null, "G-1"));
        add(db, group, "Smith", "Zoe");
        add(db, group, "Smith", "Adam");
        assertEquals("Adam", db.students.getStudentsByGroupId(group).get(0).getFirstName());
    }

    private static void assertListed(String... inOrder) {
        Context context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        SQLiteJournalHelper db = SQLiteJournalHelper.getWritableInstance(context);
        long group = db.groups.insert(new StudyGroup(null, "G-1"));
        for (int i = inOrder.length - 1; i >= 0; i--) add(db, group, inOrder[i], "A");
        List<String> listed = new ArrayList<String>();
        for (Student s : db.students.getStudentsByGroupId(group)) listed.add(s.getLastName());
        assertEquals(Arrays.asList(inOrder), listed);
    }

    private static void add(SQLiteJournalHelper db, long group, String last, String first) {
        Student student = new Student();
        student.setLastName(last);
        student.setFirstName(first);
        db.students.insertStudentInGroup(db.students.insert(student), group);
    }
}
