package com.drprog.sjournal;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;

/**
 * Checks the Android Auto Backup rules: the journal (student personal data) never goes to the
 * cloud, but moves to a new phone in a device-to-device transfer where the platform can tell
 * the two apart (Android 9+).
 * <p>
 * Evaluates the rule files the way the backup agent does: with any {@code <include>}, only the
 * included files are backed up; {@code <exclude>} then removes files.
 */
public class BackupRulesTest {

    private static final String RES = "src/main/res/";
    private static final String D2D = "deviceToDeviceTransfer";

    private static final String[] JOURNAL = {
            "database/SJournalDB.db", "database/SJournalDB.db-wal",
            "database/SJournalDB.db-journal"};
    private static final String[] SETTINGS = {
            "sharedpref/com.drprog.sjournal_preferences.xml", "database/profile.db"};
    private static final String[] COPIES = {
            "file/SJournalDB-backup1733350000000.dbk", "file/old_SJournalDB.db",
            "database/SJournalDB-tmp.db", "database/SJournalDB-export.db"};

    @Test
    public void android6to8_neverBacksUpJournal() throws Exception {
        // Can't tell cloud backup from device transfer: requireFlags is not supported
        Rules rules = Rules.fullBackupContent(RES + "xml/backup_rules.xml", false);

        assertBackedUp(rules, null, false, JOURNAL);
        assertBackedUp(rules, null, true, SETTINGS);
        assertBackedUp(rules, null, false, COPIES);
    }

    @Test
    public void android9to11_journalOnlyInDeviceTransfer() throws Exception {
        Rules rules = Rules.fullBackupContent(RES + "xml-v28/backup_rules.xml", true);

        assertBackedUp(rules, null, false, JOURNAL);
        assertBackedUp(rules, D2D, true, JOURNAL);
        assertBackedUp(rules, null, true, SETTINGS);
        assertBackedUp(rules, D2D, true, SETTINGS);
        assertBackedUp(rules, null, false, COPIES);
        assertBackedUp(rules, D2D, false, COPIES);
    }

    @Test
    public void android12plus_journalOnlyInDeviceTransfer() throws Exception {
        Rules cloud = Rules.dataExtraction(RES + "xml/data_extraction_rules.xml", "cloud-backup");
        Rules transfer = Rules.dataExtraction(RES + "xml/data_extraction_rules.xml",
                                              "device-transfer");

        assertBackedUp(cloud, null, false, JOURNAL);
        assertBackedUp(transfer, null, true, JOURNAL);
        assertBackedUp(cloud, null, true, SETTINGS);
        assertBackedUp(transfer, null, true, SETTINGS);
        assertBackedUp(cloud, null, false, COPIES);
        assertBackedUp(transfer, null, false, COPIES);
    }

    private static void assertBackedUp(Rules rules, String flag, boolean expected,
            String... files) {
        for (String file : files) {
            assertEquals(file + " with flag " + flag, expected, rules.isBackedUp(file, flag));
        }
    }

    private static class Rule {
        final String domain;
        final String path;
        final String requireFlags;

        Rule(Element element) {
            domain = element.getAttribute("domain");
            path = element.getAttribute("path");
            requireFlags = element.getAttribute("requireFlags");
        }

        boolean matches(String file) {
            String fileDomain = file.substring(0, file.indexOf('/'));
            String filePath = file.substring(file.indexOf('/') + 1);
            return domain.equals(fileDomain) && (path.equals(".") || path.equals(filePath)
                    || filePath.startsWith(path + "/"));
        }
    }

    private static class Rules {
        final List<Rule> includes = new ArrayList<Rule>();
        final List<Rule> excludes = new ArrayList<Rule>();
        boolean supportsFlags;

        static Rules fullBackupContent(String path, boolean supportsFlags) throws Exception {
            Element root = parse(path);
            assertEquals("full-backup-content", root.getTagName());
            Rules rules = read(root);
            rules.supportsFlags = supportsFlags;
            return rules;
        }

        static Rules dataExtraction(String path, String section) throws Exception {
            Element root = parse(path);
            assertEquals("data-extraction-rules", root.getTagName());
            NodeList sections = root.getElementsByTagName(section);
            assertEquals(section, 1, sections.getLength());
            return read((Element) sections.item(0));
        }

        private static Element parse(String path) throws Exception {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new File(path)).getDocumentElement();
        }

        private static Rules read(Element parent) {
            Rules rules = new Rules();
            NodeList include = parent.getElementsByTagName("include");
            for (int i = 0; i < include.getLength(); i++) {
                rules.includes.add(new Rule((Element) include.item(i)));
            }
            NodeList exclude = parent.getElementsByTagName("exclude");
            for (int i = 0; i < exclude.getLength(); i++) {
                rules.excludes.add(new Rule((Element) exclude.item(i)));
            }
            return rules;
        }

        boolean isBackedUp(String file, String flag) {
            boolean included = includes.isEmpty();
            for (Rule rule : includes) {
                boolean flagsMet = !supportsFlags || rule.requireFlags.isEmpty()
                        || Arrays.asList(rule.requireFlags.split("\\|")).contains(flag);
                if (flagsMet && rule.matches(file)) included = true;
            }
            for (Rule rule : excludes) {
                if (rule.matches(file)) return false;
            }
            return included;
        }
    }
}
