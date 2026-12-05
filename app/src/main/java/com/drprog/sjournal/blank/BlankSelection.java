package com.drprog.sjournal.blank;

import android.content.SharedPreferences;
import android.os.Bundle;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableClasses;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.Constants;

/** The group, subject and class type of the blank shown, each null if not chosen. */
class BlankSelection {
    Long groupId;
    Long subjectId;
    Long classTypeId;

    boolean isComplete() {
        return groupId != null && subjectId != null && classTypeId != null;
    }

    boolean isEmpty() {
        return groupId == null && subjectId == null && classTypeId == null;
    }

    void set(Long groupId, Long subjectId, Long classTypeId) {
        this.groupId = groupId;
        this.subjectId = subjectId;
        this.classTypeId = classTypeId;
    }

    boolean is(Long groupId, Long subjectId, Long classTypeId) {
        return isComplete() && this.groupId.equals(groupId) && this.subjectId.equals(subjectId)
                && this.classTypeId.equals(classTypeId);
    }

    void saveTo(Bundle outState) {
        if (!isComplete()) return;
        outState.putLong(Constants.KEY_GROUP_ID, groupId);
        outState.putLong(Constants.KEY_SUBJECT_ID, subjectId);
        outState.putLong(Constants.KEY_CLASS_TYPE_ID, classTypeId);
    }

    void restoreFrom(Bundle savedInstanceState) {
        if (savedInstanceState.containsKey(Constants.KEY_GROUP_ID)) {
            groupId = savedInstanceState.getLong(Constants.KEY_GROUP_ID);
        }
        if (savedInstanceState.containsKey(Constants.KEY_SUBJECT_ID)) {
            subjectId = savedInstanceState.getLong(Constants.KEY_SUBJECT_ID);
        }
        if (savedInstanceState.containsKey(Constants.KEY_CLASS_TYPE_ID)) {
            classTypeId = savedInstanceState.getLong(Constants.KEY_CLASS_TYPE_ID);
        }
    }

    /** Saves the blank to show the next time the app starts. */
    void saveTo(SharedPreferences prefs) {
        if (!isComplete()) return;
        prefs.edit()
                .putLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, groupId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, subjectId)
                .putLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, classTypeId)
                .apply();
    }

    /**
     * The journal to show after a restore: the one shown if the restored data has it, else the
     * one of the latest class, so that a backup restored on a new phone opens a journal at once.
     *
     * @return null to keep the selection as it is
     */
    static BlankSelection afterRestore(SQLiteJournalHelper db, BlankSelection shown) {
        if (shown.isComplete() && exists(db, shown.groupId, shown.subjectId, shown.classTypeId)) {
            return null;
        }
        for (StudyClass studyClass : db.classes.getAll(TableClasses.KEY_DATE + " DESC")) {
            if (exists(db, studyClass.getGroupId(), studyClass.getSubjectId(),
                       studyClass.getClassTypeId())) {
                BlankSelection latest = new BlankSelection();
                latest.set(studyClass.getGroupId(), studyClass.getSubjectId(),
                           studyClass.getClassTypeId());
                return latest;
            }
        }
        return null;
    }

    private static boolean exists(SQLiteJournalHelper db, long groupId, long subjectId,
            long classTypeId) {
        return db.groups.get(groupId) != null && db.subjects.get(subjectId) != null
                && db.classTypes.get(classTypeId) != null;
    }

    void restoreFrom(SharedPreferences prefs) {
        long lastGroupId = prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_GROUP_ID, -1L);
        long lastSubjectId = prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_SUBJECT_ID, -1L);
        long lastClassTypeId = prefs.getLong(PrefsManager.PREFS_LAST_SELECTED_CLASS_TYPE_ID, -1L);
        if (lastGroupId >= 0 && lastSubjectId >= 0 && lastClassTypeId >= 0) {
            set(lastGroupId, lastSubjectId, lastClassTypeId);
        }
    }
}
