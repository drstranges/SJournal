package com.drprog.sjournal.blank;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.app.FragmentManager;
import android.app.FragmentTransaction;
import android.content.DialogInterface;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.dialogs.AddClassWithAbsentDialog;
import com.drprog.sjournal.dialogs.ClassAUDDialog;
import com.drprog.sjournal.dialogs.ClassTypeAUDDialog;
import com.drprog.sjournal.dialogs.ClassTypeChoiceFragment;
import com.drprog.sjournal.dialogs.GroupAUDDialog;
import com.drprog.sjournal.dialogs.GroupChoiceFragment;
import com.drprog.sjournal.dialogs.ImportDialog;
import com.drprog.sjournal.dialogs.MarkAUDDialog;
import com.drprog.sjournal.dialogs.StudentAUDDialog;
import com.drprog.sjournal.dialogs.SubjectAUDDialog;
import com.drprog.sjournal.dialogs.SubjectChoiceFragment;
import com.drprog.sjournal.dialogs.SumEntryAUDDialog;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.RunUtils;

import java.util.List;

import static com.drprog.sjournal.blank.BlankFragment.CODE_ADD_CLASS_WITH_ABSENT;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_CHOICE_CLASS_TYPE;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_CHOICE_GROUP;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_CHOICE_SUBJECT;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_CLASS_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_CLASS_TYPE_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_GROUP_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_IMPORT;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_MARK_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_STUDENT_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_SUBJECT_AUD;
import static com.drprog.sjournal.blank.BlankFragment.CODE_DIALOG_SUM_ENTRY_AUD;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_AUD;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CHOICE;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CHOICE_CLASS_TYPE;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CHOICE_GROUP;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CHOICE_SUBJECT;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_CLASS_AUD;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_IMPORT;
import static com.drprog.sjournal.blank.BlankFragment.KEY_DIALOG_MARK_AUD;
import static com.drprog.sjournal.blank.BlankFragment.KEY_FRAGMENT_BLANK_STYLE;

/**
 * The dialogs, choice panels and context menus of the blank. Their results go to
 * {@link BlankFragment#onDialogResult}.
 */
class BlankDialogs {
    private final BlankFragment fragment;

    BlankDialogs(BlankFragment fragment) {
        this.fragment = fragment;
    }

    private FragmentManager fm() {
        return fragment.getFragmentManager();
    }

    private Activity activity() {
        return fragment.getActivity();
    }

    private BlankSelection selection() {
        return fragment.selection;
    }

    /** Runs {@code action}, which closes the style editor, once its changes are settled. */
    private void leavingStyle(Runnable action) {
        BlankStyleFragment.whenLeaving(fm(), action);
    }

    //============================= Menu ===========================================================

    void showGroupAUDDialog(int dialogType) {
        if (dialogType == BaseAUDDialog.DIALOG_ADD) {
            GroupAUDDialog.newInstance(null, null, dialogType, null).show(fm(), KEY_DIALOG_AUD);
        } else {
            GroupAUDDialog.newInstance(fragment, CODE_DIALOG_GROUP_AUD, dialogType,
                                       selection().groupId)
                    .show(fm(), KEY_DIALOG_AUD);
        }
    }

    void showSubjectAUDDialog(int dialogType) {
        if (dialogType == BaseAUDDialog.DIALOG_ADD) {
            SubjectAUDDialog.newInstance(null, null, dialogType, null).show(fm(), KEY_DIALOG_AUD);
        } else {
            SubjectAUDDialog.newInstance(fragment, CODE_DIALOG_SUBJECT_AUD, dialogType,
                                         selection().subjectId)
                    .show(fm(), KEY_DIALOG_AUD);
        }
    }

    void showClassTypeAUDDialog(int dialogType) {
        if (dialogType == BaseAUDDialog.DIALOG_ADD) {
            ClassTypeAUDDialog.newInstance(null, null, dialogType, null)
                    .show(fm(), KEY_DIALOG_AUD);
        } else {
            ClassTypeAUDDialog.newInstance(fragment, CODE_DIALOG_CLASS_TYPE_AUD, dialogType,
                                           selection().classTypeId)
                    .show(fm(), KEY_DIALOG_AUD);
        }
    }

    void showImportDialog() {
        ImportDialog.newInstance(fragment, CODE_DIALOG_IMPORT, selection().groupId)
                .show(fm(), KEY_DIALOG_IMPORT);
    }

    void showAbsentsSelectDialog() {
        leavingStyle(() -> {
            fm().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            BlankSelection selection = selection();
            if (!selection.isComplete()) {
                RunUtils.showToast(activity(), R.string.toast_blank_not_selected);
                return;
            }
            AddClassWithAbsentDialog
                    .newInstance(fragment, CODE_ADD_CLASS_WITH_ABSENT, selection.groupId,
                                 selection.subjectId, selection.classTypeId)
                    .show(fm(), AddClassWithAbsentDialog.TAG);
        });
    }

    void showBlankStyleFragment() {
        leavingStyle(this::openBlankStyleFragment);
    }

    private void openBlankStyleFragment() {
        fm().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);

        FragmentTransaction transaction = activity().getFragmentManager().beginTransaction();
        transaction.setCustomAnimations(R.animator.slide_in_left, R.animator.slide_off_right,
                                        R.animator.slide_in_left, R.animator.slide_off_right);
        transaction.replace(R.id.rightContainer, new BlankStyleFragment(), BlankStyleFragment.TAG);
        transaction.addToBackStack(KEY_FRAGMENT_BLANK_STYLE);
        transaction.commit();
    }

    //============================= Choice panels ==================================================

    /** Asks for the first of the group, subject and class type that is not chosen yet. */
    void showChoiceDialog(Long subjectId, Long groupId, Long classTypeId) {
        if (groupId == null) {
            showGroupChoiceDialog(subjectId, classTypeId);
        } else if (subjectId == null) {
            showSubjectChoiceDialog(groupId, classTypeId);
        } else if (classTypeId == null) {
            showClassTypeChoiceDialog(subjectId, groupId);
        }
    }

    void showGroupChoiceDialog(Long subjectId, Long classType) {
        showChoicePanel(KEY_DIALOG_CHOICE_GROUP, () -> GroupChoiceFragment
                .newInstance(fragment, CODE_DIALOG_CHOICE_GROUP, subjectId, classType));
    }

    void showSubjectChoiceDialog(Long groupId, Long classType) {
        showChoicePanel(KEY_DIALOG_CHOICE_SUBJECT, () -> SubjectChoiceFragment
                .newInstance(fragment, CODE_DIALOG_CHOICE_SUBJECT, groupId, classType));
    }

    void showClassTypeChoiceDialog(Long subjectId, Long groupId) {
        showChoicePanel(KEY_DIALOG_CHOICE_CLASS_TYPE, () -> ClassTypeChoiceFragment
                .newInstance(fragment, CODE_DIALOG_CHOICE_CLASS_TYPE, subjectId, groupId));
    }

    private interface PanelFactory {
        Fragment create();
    }

    /** Shows the choice panel, or closes it if it's shown. */
    private void showChoicePanel(String tag, PanelFactory panel) {
        leavingStyle(() -> toggleChoicePanel(tag, panel));
    }

    private void toggleChoicePanel(String tag, PanelFactory panel) {
        FragmentManager fm = fm();
        fm.popBackStackImmediate(KEY_DIALOG_AUD, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fm.popBackStackImmediate(KEY_FRAGMENT_BLANK_STYLE,
                                 FragmentManager.POP_BACK_STACK_INCLUSIVE);
        if (fm.findFragmentByTag(tag) != null) {
            fm.popBackStackImmediate(KEY_DIALOG_CHOICE, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        } else {
            fm.beginTransaction()
                    .replace(R.id.dialogContainer, panel.create(), tag)
                    .addToBackStack(KEY_DIALOG_CHOICE)
                    .commit();
        }
    }

    //============================= Cells ==========================================================

    /** @return true if the prefs say a click on a class opens it, and it was opened */
    boolean showClassUpdateDialogIfPrefs(Long classId) {
        boolean iPref = PrefsManager.getInstance(activity()).getPrefs()
                .getBoolean(PrefsManager.PREFS_BLANK_EDIT_CLASS_ON_CLICK,
                            false);
        if (iPref){
            showClassAUDDialog(BaseAUDDialog.DIALOG_UPDATE, classId, null,null,null);
        }
        return iPref;
    }

    /** A class of the selected blank. */
    void showClassAUDDialog(int dialogType, Long classId) {
        BlankSelection selection = selection();
        showClassAUDDialog(dialogType, classId, selection.subjectId, selection.groupId,
                           selection.classTypeId);
    }

    private void showClassAUDDialog(int dialogType, Long classId, Long subjectId, Long groupId,
            Long classTypeId) {
        leavingStyle(() -> openClassAUDDialog(dialogType, classId, subjectId, groupId,
                                              classTypeId));
    }

    private void openClassAUDDialog(int dialogType, Long classId, Long subjectId, Long groupId,
            Long classTypeId) {
        //TODO: popBackStack (null)
        FragmentManager fm = fm();
        fm.popBackStackImmediate(KEY_DIALOG_CHOICE, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fm.popBackStackImmediate(KEY_FRAGMENT_BLANK_STYLE,
                                 FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fm.popBackStackImmediate(KEY_DIALOG_AUD, FragmentManager.POP_BACK_STACK_INCLUSIVE);

        Fragment frag = ClassAUDDialog
                .newInstance(fragment, CODE_DIALOG_CLASS_AUD, dialogType, classId, groupId,
                             subjectId, classTypeId);
        fm.beginTransaction()
                .replace(R.id.dialogContainer, frag, KEY_DIALOG_CLASS_AUD)
                .addToBackStack(KEY_DIALOG_AUD)
                .commit();
    }

    void showSumEntryAUDDialog(int dialogType, Long entryId) {
        leavingStyle(() -> {
            fm().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            SumEntryAUDDialog
                    .newInstance(fragment, CODE_DIALOG_SUM_ENTRY_AUD, dialogType, entryId,
                                 selection().groupId, selection().subjectId)
                    .show(fm(), SumEntryAUDDialog.TAG);
        });
    }

    void showMarkAUDDialog(int dialogType, BlankTagHandler tagHandler) {
        leavingStyle(() -> {
            fm().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            MarkAUDDialog
                    .newInstance(fragment, CODE_DIALOG_MARK_AUD, dialogType, tagHandler)
                    .show(fm(), KEY_DIALOG_MARK_AUD);
        });
    }

    void showStudentAUDDialog(int dialogType, Long studentId, Long groupId) {
        leavingStyle(() -> {
            fm().popBackStackImmediate(KEY_FRAGMENT_BLANK_STYLE,
                                       FragmentManager.POP_BACK_STACK_INCLUSIVE);
            StudentAUDDialog.newInstance(fragment, CODE_DIALOG_STUDENT_AUD, dialogType,
                                         studentId, groupId)
                    .show(fm(), KEY_DIALOG_AUD);
        });
    }

    //============================= Context menus ==================================================

    void showStudentContextMenu(final long studentId) {
        final int MENU_ADD = 0;
        final int MENU_UPDATE = 1;
        final int MENU_LEADER = 2;
        final int MENU_HIDE = 3;
        final int MENU_DELETE_IN_GROUP = 4;
        final int MENU_DELETE = 5;
        final Long groupId = selection().groupId;
        StudyGroup group = groupId != null
                ? SQLiteJournalHelper.getWritableInstance(activity()).groups.get(groupId) : null;
        final boolean isLeader = group != null && group.getLeaderId() != null
                && group.getLeaderId() == studentId;
        final String[] itemList = new String[6];
        itemList[MENU_ADD] = activity().getResources().getString(R.string.menu_add);
        itemList[MENU_UPDATE] = activity().getResources().getString(R.string.menu_update);
        itemList[MENU_LEADER] = activity().getResources().getString(
                isLeader ? R.string.menu_leader_off : R.string.menu_leader_on);
        itemList[MENU_HIDE] = activity().getString(R.string.menu_hide_from_semester,
                                                   group != null ? group.getSemester() : 1);
        itemList[MENU_DELETE_IN_GROUP] =
                activity().getResources().getString(R.string.menu_delete_in_group);
        itemList[MENU_DELETE] = activity().getResources().getString(R.string.menu_delete_full);
        AlertDialog.Builder adb = new AlertDialog.Builder(activity());
        adb.setItems(itemList, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                switch (which) {
                    case MENU_ADD:
                        showStudentAUDDialog(BaseAUDDialog.DIALOG_ADD, null, groupId);
                        break;
                    case MENU_UPDATE:
                        showStudentAUDDialog(BaseAUDDialog.DIALOG_UPDATE, studentId, null);
                        break;
                    case MENU_LEADER:
                        if (groupId != null) setLeader(groupId, studentId, !isLeader);
                        break;
                    case MENU_HIDE:
                        if (groupId != null) askToHideStudent(groupId, studentId);
                        break;
                    case MENU_DELETE:
                        showStudentAUDDialog(BaseAUDDialog.DIALOG_DELETE, studentId, null);
                        break;
                    case MENU_DELETE_IN_GROUP:
                        deleteStudentFromGroup(studentId);
                        break;
                }
            }
        });
        adb.show();
    }

    /**
     * Makes the student the group leader, in place of the one before, or takes them off; says
     * who the leader was if it was someone else.
     */
    private void setLeader(long groupId, long studentId, boolean isLeader) {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(activity());
        StudyGroup group = dbHelper.groups.get(groupId);
        if (group == null) return;
        Long before = group.getLeaderId();
        dbHelper.groups.setLeader(groupId, isLeader ? studentId : null);
        fragment.refreshBlank();
        if (!isLeader) return;
        Student student = dbHelper.students.get(studentId);
        Student previous = before != null && before != studentId
                ? dbHelper.students.get(before) : null;
        if (student == null) return;
        String name = StudentNameFormat.format(student, StudentNameFormat.LAST_FIRST);
        RunUtils.showToast(activity(), previous == null
                ? activity().getString(R.string.leader_set, name)
                : activity().getString(R.string.leader_replaced, name, StudentNameFormat
                        .format(previous, StudentNameFormat.LAST_FIRST)));
    }

    /**
     * Asks to hide the student from the group's current semester on: a student who left stays
     * in the journals of the semesters before.
     */
    private void askToHideStudent(final long groupId, final long studentId) {
        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(activity());
        final StudyGroup group = dbHelper.groups.get(groupId);
        Student student = dbHelper.students.get(studentId);
        if (group == null || student == null) return;
        final int semester = group.getSemester();
        final String name = StudentNameFormat.format(student, StudentNameFormat.LAST_FIRST);
        String message = activity().getString(R.string.hide_student_message, name,
                                              group.getCode(), semester);
        if (dbHelper.marks.hasMarksFromSemester(groupId, studentId, semester)) {
            message += "\n\n" + activity().getString(R.string.hide_student_marks, semester);
        }
        new AlertDialog.Builder(activity())
                .setTitle(activity().getString(R.string.menu_hide_from_semester, semester))
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dbHelper.students.hideStudentInGroup(studentId, groupId, semester);
                        fragment.refreshBlank();
                        RunUtils.showToast(activity(),
                                           activity().getString(R.string.hide_student_done, name));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * The students hidden in the group, each with its semester: a tap asks to return one, see
     * {@link #askToReturnStudent}.
     */
    void showHiddenStudentsDialog() {
        final Long groupId = selection().groupId;
        if (groupId == null) return;
        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(activity());
        final List<Student> hidden = dbHelper.students.getHiddenStudents(groupId);
        // The menu item is always there, so that it's known where the hidden are
        if (hidden.isEmpty()) {
            RunUtils.showToast(activity(), R.string.hidden_students_none);
            return;
        }
        final String[] items = new String[hidden.size()];
        for (int i = 0; i < items.length; i++) {
            Integer semester = dbHelper.students.getLeftSemester(hidden.get(i).getId(), groupId);
            items[i] = activity().getString(
                    R.string.hidden_student_item,
                    StudentNameFormat.format(hidden.get(i), StudentNameFormat.LAST_FIRST),
                    semester != null ? semester : 1);
        }
        new AlertDialog.Builder(activity())
                .setTitle(R.string.hidden_students_title)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        askToReturnStudent(groupId, hidden.get(which));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Asks to list a hidden student in the group again. Not confirmed, it goes back to the list
     * of the hidden: a tap on the wrong one doesn't close it.
     */
    private void askToReturnStudent(final long groupId, final Student student) {
        final SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(activity());
        StudyGroup group = dbHelper.groups.get(groupId);
        Integer semester = dbHelper.students.getLeftSemester(student.getId(), groupId);
        if (group == null || semester == null) return;
        final String name = StudentNameFormat.format(student, StudentNameFormat.LAST_FIRST);
        final DialogInterface.OnClickListener backToList = new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                showHiddenStudentsDialog();
            }
        };
        new AlertDialog.Builder(activity())
                .setTitle(R.string.return_student_title)
                .setMessage(activity().getString(R.string.return_student_message, name,
                                                 group.getCode(), semester))
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dbHelper.students.returnStudentToGroup(student.getId(), groupId);
                        fragment.refreshBlank();
                        RunUtils.showToast(activity(), activity().getString(
                                R.string.hidden_student_returned, name));
                    }
                })
                .setNegativeButton(android.R.string.cancel, backToList)
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        showHiddenStudentsDialog();
                    }
                })
                .show();
    }

    private void deleteStudentFromGroup(long studentId) {
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(activity());
        List<StudyGroup> groupList = dbHelper.groups.getGroupsByStudentId(studentId);
        if (groupList != null && groupList.size() > 1) {
            dbHelper.students.deleteStudentFromGroup(studentId, selection().groupId);
            fragment.refreshBlank();
        } else {
            RunUtils.showToast(activity(), R.string.delete_student_only_one_group);
        }
    }

    void showClassContextMenu(final long classId) {
        showAUDContextMenu(new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                showClassAUDDialog(AUD_MENU_DIALOG_TYPES[which],
                                   which == MENU_ADD ? null : classId);
            }
        });
    }

    void showSumEntryContextMenu(final Long entryId) {
        showAUDContextMenu(new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                showSumEntryAUDDialog(AUD_MENU_DIALOG_TYPES[which],
                                      which == MENU_ADD ? null : entryId);
            }
        });
    }

    private static final int MENU_ADD = 0;
    /** The dialog of each item of the add / update / delete menu. */
    private static final int[] AUD_MENU_DIALOG_TYPES = {BaseAUDDialog.DIALOG_ADD,
            BaseAUDDialog.DIALOG_UPDATE, BaseAUDDialog.DIALOG_DELETE};

    private void showAUDContextMenu(DialogInterface.OnClickListener listener) {
        final String[] itemList = {activity().getResources().getString(R.string.menu_add),
                activity().getResources().getString(R.string.menu_update),
                activity().getResources().getString(R.string.menu_delete)};
        AlertDialog.Builder adb = new AlertDialog.Builder(activity());
        adb.setItems(itemList, listener);
        adb.show();
    }
}
