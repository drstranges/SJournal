package com.drprog.sjournal.sample;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Rule;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudyMark;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.entity.SummaryEntry;
import com.drprog.sjournal.db.utils.CompareSign;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertTrue;

/**
 * Generates the sample journal DB ({@code src/test/resources/sample/SJournalDB-sample.db}) through
 * the app's own table classes, so its schema is exactly what the production app creates.
 * <p>
 * The data is deterministic (fixed seed). Regenerate only when the schema or the sample itself
 * has to change, then update the expected numbers in {@code SampleDbTest}:
 * <pre>
 * ./gradlew :app:testFreeDebugUnitTest --tests '*SampleDbGenerator' -PgenerateSampleDb
 * </pre>
 * The same file can be restored into a release candidate with "Restore DB" to check it manually.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SampleDbGenerator {

    private static final long SEED = 20261204L;

    private static final String[][] GROUPS = {
            // code, current semester, number of students
            {"КН-21", "2", "34"},
            {"КН-22", "2", "38"},
            {"ІПЗ-31", "2", "31"},
            {"ПМ-23", "1", "40"},
    };

    private static final String[][] SUBJECTS = {
            {"Вища математика", "ВМ"},
            {"Програмування", "Прог"},
            {"Бази даних", "БД"},
            {"Комп'ютерні мережі", "КМ"},
            {"Операційні системи", "ОС"},
            {"Алгоритми та структури даних", "АСД"},
            {"Англійська мова", "Англ"},
            {"Фізика", "Фіз"},
            {"Дискретна математика", "ДМ"},
            {"Економіка", "Ек"},
    };

    /** Subject indexes taught to each group. */
    private static final int[][] GROUP_SUBJECTS = {
            {0, 1, 2, 5, 6},
            {0, 1, 3, 4, 8},
            {2, 3, 4, 5, 9},
            {0, 6, 7, 8, 9},
    };

    private static final String[] LAST_NAMES = {
            "Шевченко", "Коваленко", "Бондаренко", "Ткаченко", "Кравченко", "Олійник",
            "Шевчук", "Поліщук", "Бойко", "Мельник", "Лисенко", "Мороз", "Руденко", "Савченко",
            "Петренко", "Клименко", "Павленко", "Марченко", "Кузьменко", "Гончаренко",
            "Левченко", "Харченко", "Карпенко", "Литвиненко", "Сидоренко", "Остапенко",
            "Вовк", "Гуменюк", "Захарченко", "Пономаренко", "Дем'яненко", "Прокопенко",
            "Тимошенко", "Головко", "Семенко", "Костенко", "Зінченко", "Чорновол",
            "Іваницька-Мельничук", "Ярошенко",
    };

    private static final String[] FIRST_NAMES = {
            "Олександр", "Андрій", "Дмитро", "Максим", "Іван", "Богдан", "Тарас", "Юрій",
            "Назар", "Артем", "Олена", "Марія", "Анна", "Ірина", "Катерина", "Софія",
            "Наталія", "Тетяна", "Мар'яна", "Ольга", "Дарина", "Вікторія",
    };

    private static final String[] MIDDLE_NAMES = {
            "Олександрович", "Іванович", "Петрович", "Миколайович", "Сергіївна", "Андріївна",
            "Володимирівна", "Юріївна", null,
    };

    private static final String[] THEMES = {
            "Вступ", "Основні поняття", "Множини та відношення", "Функції", "Масиви",
            "Рекурсія", "Структури даних", "Пошук і сортування", "Графи", "Нормальні форми",
            "SQL-запити", "Транзакції", "Протоколи TCP/IP", "Процеси та потоки",
            "Пам'ять", "Файлові системи", "Підсумкове заняття",
    };

    private static final int COLOR_EXAM_ROW = 0xFFFFE0B2;
    private static final int COLOR_EXAM_TEXT = 0xFFB71C1C;

    private Context context;
    private Random random;

    @Before
    public void setUp() {
        Assume.assumeTrue("Run with -PgenerateSampleDb to regenerate the sample DB",
                          System.getProperty("sampleDb.out") != null);
        context = RuntimeEnvironment.getApplication();
        random = new Random(SEED);
        TestDb.resetHelpers();
        context.deleteDatabase(SQLiteJournalHelper.DB_NAME);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void generate() throws Exception {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            fill(dbHelper);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        TestDb.resetHelpers();

        File out = new File(System.getProperty("sampleDb.out"));
        out.getParentFile().mkdirs();
        try (InputStream in = new FileInputStream(context.getDatabasePath(SQLiteJournalHelper.DB_NAME));
             OutputStream os = new FileOutputStream(out)) {
            TestDb.copy(in, os);
        }
        assertTrue(out.length() > 0);
        System.out.println("Sample DB written to " + out + " (" + out.length() + " bytes)");
    }

    private void fill(SQLiteJournalHelper dbHelper) {
        long lectureId = dbHelper.classTypes.insert(new StudyClassType(null, "Лекція", "Лк", -1));
        long practiceId = dbHelper.classTypes.insert(
                new StudyClassType(null, "Практичне заняття", "Пз", -1));
        long labId = dbHelper.classTypes.insert(
                new StudyClassType(null, "Лабораторна робота", "Лб", -1));
        long moduleId = dbHelper.classTypes.insert(
                new StudyClassType(null, "Модульний контроль", "МК", -1));

        long[] subjectIds = new long[SUBJECTS.length];
        for (int i = 0; i < SUBJECTS.length; i++) {
            subjectIds[i] = dbHelper.subjects.insert(
                    new StudySubject(null, SUBJECTS[i][0], SUBJECTS[i][1], -1));
        }

        // 100-point scale -> 5-point scale, shared by all module summary entries
        List<Rule> moduleRules = new ArrayList<Rule>();
        moduleRules.add(insertRule(dbHelper, CompareSign.GREATER_EQUAL, "90", 5));
        moduleRules.add(insertRule(dbHelper, CompareSign.GREATER_EQUAL, "75", 4));
        moduleRules.add(insertRule(dbHelper, CompareSign.GREATER_EQUAL, "60", 3));
        moduleRules.add(insertRule(dbHelper, CompareSign.LESS, "60", 2));
        Rule tooManyAbsences = insertRule(dbHelper, CompareSign.GREATER, "3", 1);
        Rule fewAbsences = insertRule(dbHelper, CompareSign.LESS_EQUAL, "3", 0);

        List<Long> previousGroupStudents = new ArrayList<Long>();
        for (int g = 0; g < GROUPS.length; g++) {
            StudyGroup group = new StudyGroup(null, GROUPS[g][0]);
            group.setSemester(Integer.parseInt(GROUPS[g][1]));
            long groupId = dbHelper.groups.insert(group);

            int studentCount = Integer.parseInt(GROUPS[g][2]);
            List<Long> studentIds = new ArrayList<Long>();
            // A couple of students moved from the previous group and are members of both
            for (int i = 0; i < 2 && i < previousGroupStudents.size(); i++) {
                long studentId = previousGroupStudents.get(i);
                dbHelper.students.insertStudentInGroup(studentId, groupId);
                studentIds.add(studentId);
            }
            while (studentIds.size() < studentCount) {
                long studentId = dbHelper.students.insert(newStudent(studentIds.size()));
                dbHelper.students.insertStudentInGroup(studentId, groupId);
                studentIds.add(studentId);
            }
            previousGroupStudents = studentIds.subList(studentIds.size() - 2, studentIds.size());

            // Per-student tendencies keep the marks believable
            double[] skill = new double[studentIds.size()];
            double[] absenceRate = new double[studentIds.size()];
            for (int i = 0; i < skill.length; i++) {
                skill[i] = random.nextDouble();
                absenceRate[i] = 0.02 + random.nextDouble() * random.nextDouble() * 0.3;
            }

            for (int subjectIndex : GROUP_SUBJECTS[g]) {
                long subjectId = subjectIds[subjectIndex];
                boolean hasLabs = subjectIndex == 1 || subjectIndex == 2 || subjectIndex == 3
                        || subjectIndex == 4 || subjectIndex == 7;
                for (int semester = 1; semester <= 2; semester++) {
                    Calendar start = semester == 1
                            ? new GregorianCalendar(2025, Calendar.SEPTEMBER, 1)
                            : new GregorianCalendar(2026, Calendar.FEBRUARY, 2);
                    start.add(Calendar.DAY_OF_MONTH, g + subjectIndex % 5);

                    addClasses(dbHelper, groupId, subjectId, lectureId, semester, start, 8,
                               studentIds, skill, absenceRate, ClassKind.LECTURE);
                    addClasses(dbHelper, groupId, subjectId, practiceId, semester, start, 12,
                               studentIds, skill, absenceRate, ClassKind.PRACTICE);
                    if (hasLabs) {
                        addClasses(dbHelper, groupId, subjectId, labId, semester, start, 6,
                                   studentIds, skill, absenceRate, ClassKind.LAB);
                    }
                    List<Long> modules = addClasses(dbHelper, groupId, subjectId, moduleId,
                                                    semester, start, 2, studentIds, skill,
                                                    absenceRate, ClassKind.MODULE);

                    // Resulting table: total absences, lecture absences, one column per module
                    insertEntry(dbHelper, new SummaryEntry(semester, groupId, subjectId, null, null),
                                null, null, true);
                    SummaryEntry lectureAbsences =
                            new SummaryEntry(semester, groupId, subjectId, lectureId, null);
                    List<Rule> absenceRules = new ArrayList<Rule>();
                    absenceRules.add(tooManyAbsences);
                    absenceRules.add(fewAbsences);
                    insertEntry(dbHelper, lectureAbsences, absenceRules, null, false);
                    for (long moduleClassId : modules) {
                        insertEntry(dbHelper,
                                    new SummaryEntry(semester, groupId, subjectId, moduleId,
                                                     moduleClassId),
                                    moduleRules, COLOR_EXAM_ROW, true);
                    }
                }
            }
        }
    }

    private enum ClassKind {LECTURE, PRACTICE, LAB, MODULE}

    private List<Long> addClasses(SQLiteJournalHelper dbHelper, long groupId, long subjectId,
            long classTypeId, int semester, Calendar semesterStart, int count,
            List<Long> studentIds, double[] skill, double[] absenceRate, ClassKind kind) {
        List<Long> classIds = new ArrayList<Long>();
        int weekStep = kind == ClassKind.MODULE ? 7 : 1;
        int dayOffset = kind.ordinal();
        for (int i = 0; i < count; i++) {
            Calendar date = (Calendar) semesterStart.clone();
            date.add(Calendar.DAY_OF_MONTH, (i + 1) * 7 * weekStep + dayOffset);
            String theme;
            String abbr;
            Integer rowColor = null;
            Integer textColor = null;
            String note = null;
            if (kind == ClassKind.MODULE) {
                theme = "Модульна контрольна робота " + (i + 1);
                abbr = "МК" + (i + 1);
                rowColor = COLOR_EXAM_ROW;
                textColor = COLOR_EXAM_TEXT;
            } else {
                theme = "Тема " + (i + 1) + ". " + THEMES[(i + kind.ordinal()) % THEMES.length];
                // Many users leave the abbreviation empty; the class dialog saves it as ""
                abbr = random.nextInt(4) == 0 ? "" : "Т" + (i + 1);
                if (random.nextInt(10) == 0) note = "Перенесено з " + (date.get(Calendar.DAY_OF_MONTH)) + " числа";
            }
            long classId = dbHelper.classes.insert(
                    new StudyClass(null, semester, groupId, subjectId, classTypeId,
                                   formatDate(date), theme, abbr, rowColor, textColor,
                                   note));
            classIds.add(classId);

            for (int s = 0; s < studentIds.size(); s++) {
                StudyMark mark = newMark(kind, skill[s], absenceRate[s]);
                if (mark == null) continue;
                mark.setStudentId(studentIds.get(s));
                mark.setClassId(classId);
                dbHelper.marks.insert(mark);
            }
        }
        return classIds;
    }

    private StudyMark newMark(ClassKind kind, double skill, double absenceRate) {
        if (random.nextDouble() < absenceRate) {
            StudyMark absent = new StudyMark(0, 0, StudyMark.TYPE_ABSENT);
            if (random.nextInt(8) == 0) absent.setNote("Довідка");
            return absent;
        }
        switch (kind) {
            case LECTURE:
                return null;
            case PRACTICE:
                if (random.nextDouble() < 0.45) return null;
                if (random.nextInt(25) == 0) {
                    StudyMark symbol = new StudyMark(0, 0, StudyMark.TYPE_SYMBOL);
                    symbol.setSymbol(random.nextBoolean() ? "+" : "н/з");
                    return symbol;
                }
                return markOf(clamp(2 + (int) Math.round(skill * 3 + random.nextGaussian() * 0.7), 2, 5));
            case LAB:
                StudyMark lab = new StudyMark(0, 0, StudyMark.TYPE_SYMBOL);
                lab.setSymbol(random.nextDouble() < 0.3 + skill * 0.65 ? "зар" : "н/з");
                if (random.nextInt(15) == 0) lab.setNote("Здати звіт");
                return lab;
            case MODULE:
                if (random.nextInt(30) == 0) {
                    StudyMark noMark = new StudyMark(0, 0, StudyMark.TYPE_NO_MARK);
                    noMark.setNote("Перескладання");
                    return noMark;
                }
                return markOf(clamp((int) Math.round(45 + skill * 50 + random.nextGaussian() * 8), 0, 100));
        }
        return null;
    }

    private static StudyMark markOf(int value) {
        StudyMark mark = new StudyMark(0, 0, StudyMark.TYPE_MARK);
        mark.setMark(value);
        return mark;
    }

    private Student newStudent(int index) {
        String last = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
        String first = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
        String middle = MIDDLE_NAMES[random.nextInt(MIDDLE_NAMES.length)];
        String note = index % 11 == 0 ? "Староста" : (random.nextInt(20) == 0 ? "Академвідпустка у минулому році" : null);
        // Email and phone fields were removed from the UI in 0.10.4, but old DBs still have them
        String email = random.nextInt(3) == 0 ? "student" + index + "@example.com" : null;
        String phone = random.nextInt(3) == 0 ? "+38050" + (1000000 + random.nextInt(8999999)) : null;
        return new Student(null, last, first, middle, email, phone, null, note);
    }

    private static Rule insertRule(SQLiteJournalHelper dbHelper, CompareSign sign, String arg,
            int result) {
        Rule rule = new Rule(sign, arg, result);
        rule.setId(dbHelper.rules.insert(rule));
        return rule;
    }

    private static void insertEntry(SQLiteJournalHelper dbHelper, SummaryEntry entry,
            List<Rule> rules, Integer rowColor, boolean counted) {
        entry.setRowColor(rowColor);
        entry.setCounted(counted);
        entry.setOtherwise(0);
        long entryId = dbHelper.summaryEntries.insert(entry);
        if (rules == null) return;
        for (Rule rule : rules) {
            dbHelper.rules.addRuleToEntry(entryId, rule.getId());
        }
    }

    private static String formatDate(Calendar date) {
        return String.format(Locale.US, "%04d-%02d-%02d", date.get(Calendar.YEAR),
                             date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
