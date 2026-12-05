package com.drprog.sjournal.blank;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.LinearLayout;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.db.prefs.DimensionsContainer;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.testutil.TestDb;
import com.drprog.sjournal.testutil.ViewDump;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

/**
 * Every blank of the sample DB is drawn as it was when the snapshot was taken: same views, texts,
 * styles and click handlers. Guards refactorings of {@link Blank}.
 * <p>
 * The dumps of this run are in {@code build/blank-snapshots/}. To take a new snapshot after an
 * intended change, delete {@code src/test/resources/blank/snapshots.txt} and run the test twice.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankSnapshotTest {

    private static final File SNAPSHOTS = new File("src/test/resources/blank/snapshots.txt");
    private static final File DUMPS = new File("build/blank-snapshots");

    private Context context;
    private final Map<String, String> actual = new LinkedHashMap<String, String>();

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        TestDb.resetHelpers();
        TestDb.installSampleDb(context);
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void blanksAreDrawnAsInSnapshot() throws Exception {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        Long firstGroup = null, firstSubject = null, firstClassType = null;
        for (StudyGroup group : dbHelper.groups.getAll(null)) {
            for (StudySubject subject : dbHelper.subjects.getAllByFilter(group.getId(), null)) {
                String pair = "g" + group.getId() + "/s" + subject.getId();
                for (StudyClassType classType :
                        dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId())) {
                    if (firstGroup == null) {
                        firstGroup = group.getId();
                        firstSubject = subject.getId();
                        firstClassType = classType.getId();
                    }
                    render(pair + "/t" + classType.getId(), group.getId(), subject.getId(),
                           classType.getId(), false, null);
                }
                render(pair + "/summary", group.getId(), subject.getId(), null, true, null);
            }
        }
        assertNotNull(firstGroup);

        // The settings that change how a blank is drawn
        for (int classStyle = 0; classStyle <= 3; classStyle++) {
            setPref(PrefsManager.PREFS_BLANK_CLASS_STYLE, String.valueOf(classStyle));
            render("classStyle=" + classStyle, firstGroup, firstSubject, firstClassType, false,
                   null);
        }
        setPref(PrefsManager.PREFS_BLANK_CLASS_STYLE, "0");
        for (int nameFormat = 0; nameFormat <= 5; nameFormat++) {
            setPref(PrefsManager.PREFS_BLANK_NAME_FORMAT, String.valueOf(nameFormat));
            render("nameFormat=" + nameFormat, firstGroup, firstSubject, firstClassType, false,
                   null);
            render("nameFormat=" + nameFormat + "/summary", firstGroup, firstSubject, null, true,
                   null);
        }
        setPref(PrefsManager.PREFS_BLANK_NAME_FORMAT, "0");
        for (int symbolFormat = 0; symbolFormat <= 3; symbolFormat++) {
            setPref(PrefsManager.PREFS_BLANK_SYMBOL_FORMAT, String.valueOf(symbolFormat));
            render("symbolFormat=" + symbolFormat, firstGroup, firstSubject, firstClassType, false,
                   null);
        }
        setPref(PrefsManager.PREFS_BLANK_SYMBOL_FORMAT, "0");
        setPref(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, "Н");
        render("absentSymbol", firstGroup, firstSubject, firstClassType, false, null);
        PrefsManager.getInstance(context).getPrefs().edit()
                .putBoolean(PrefsManager.PREFS_BLANK_SUMMARY_SHOW_COLS_AVG, false).commit();
        render("noAverage/summary", firstGroup, firstSubject, null, true, null);

        // A style being edited
        render("style", firstGroup, firstSubject, firstClassType, false, editedStyle());
        render("style/summary", firstGroup, firstSubject, null, true, editedStyle());

        compareWithSnapshots();
    }

    private List<Dimensions> editedStyle() {
        List<Dimensions> style = new DimensionsContainer(context).loadCurrentDimensionProfile();
        int i = 0;
        for (Dimensions dims : style) {
            i++;
            dims.setBgColor(0xff102030 + i);
            dims.setTextColor(0xff405060 + i);
            dims.setTextSize(10 + i);
            dims.setTextStyle(Typeface.BOLD);
            dims.setViewWidth(60 + i);
        }
        return style;
    }

    private void render(String key, Long groupId, Long subjectId, Long classTypeId,
            boolean isSummary, List<Dimensions> style) {
        LinearLayout blank = TestDb.renderBlank(context, groupId, subjectId, classTypeId,
                                                isSummary, style);
        assertNotNull(key, blank);
        actual.put(key, ViewDump.dump(blank));
    }

    private void setPref(String key, String value) {
        PrefsManager.getInstance(context).getPrefs().edit().putString(key, value).commit();
    }

    private void compareWithSnapshots() throws IOException {
        DUMPS.mkdirs();
        StringBuilder hashes = new StringBuilder();
        for (Map.Entry<String, String> entry : actual.entrySet()) {
            write(new File(DUMPS, entry.getKey().replace('/', '_') + ".txt"), entry.getValue());
            hashes.append(entry.getKey()).append(' ').append(sha256(entry.getValue()))
                    .append('\n');
        }
        if (!SNAPSHOTS.exists()) {
            write(SNAPSHOTS, hashes.toString());
            fail("No snapshots, took them now: run the test again");
        }
        Map<String, String> expected = new LinkedHashMap<String, String>();
        try (InputStream in = new FileInputStream(SNAPSHOTS);
             Scanner scanner = new Scanner(in, "UTF-8")) {
            while (scanner.hasNextLine()) {
                String[] line = scanner.nextLine().split(" ");
                if (line.length == 2) expected.put(line[0], line[1]);
            }
        }
        List<String> changed = new ArrayList<String>();
        for (Map.Entry<String, String> entry : actual.entrySet()) {
            if (!sha256(entry.getValue()).equals(expected.get(entry.getKey()))) {
                changed.add(entry.getKey());
            }
        }
        assertEquals("blanks drawn differently, see " + DUMPS.getAbsolutePath() + ": " + changed,
                     expected.keySet().toString() + " []",
                     actual.keySet().toString() + " " + changed);
    }

    private static void write(File file, String text) throws IOException {
        file.getParentFile().mkdirs();
        try (Writer out = new OutputStreamWriter(new FileOutputStream(file),
                                                 StandardCharsets.UTF_8)) {
            out.write(text);
        }
    }

    private static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : hash) out.append(String.format("%02x", b));
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
