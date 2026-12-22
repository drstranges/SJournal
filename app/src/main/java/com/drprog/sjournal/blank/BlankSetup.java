package com.drprog.sjournal.blank;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.drprog.sjournal.MainActivity;
import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.utils.BaseAUDDialog;
import com.drprog.sjournal.utils.BackgroundTasks;

/**
 * Helps to get a journal going: the setup checklist shown until a blank is chosen, the card on
 * a blank with no students or no classes, and what the choice bar says.
 * <p>
 * A blank is chosen in three steps (group, subject, class type); {@link #pending} keeps the ones
 * done so far, so the checklist can show them and go on from them.
 */
class BlankSetup {
    private static final String KEY_PENDING_GROUP_ID = "KEY_PENDING_GROUP_ID";
    private static final String KEY_PENDING_SUBJECT_ID = "KEY_PENDING_SUBJECT_ID";
    private static final String KEY_PENDING_CLASS_TYPE_ID = "KEY_PENDING_CLASS_TYPE_ID";

    private static final int COLOR_DONE = 0xFF2E7D32;
    private static final int COLOR_NEXT = 0xFF3F51B5;
    private static final int COLOR_LATER = 0xFFBDBDBD;
    private static final int TEXT_LATER = 0xFF757575;
    private static final int TEXT_NORMAL = 0xFF212121;

    /** What the steps show: loaded in the background for the ids they're for. */
    static class Names {
        Long groupId, subjectId, classTypeId;
        String group, subject, subjectShort, classType, classTypeShort;
        int studentCount;

        boolean isFor(Long groupId, Long subjectId, Long classTypeId) {
            return same(this.groupId, groupId) && same(this.subjectId, subjectId)
                    && same(this.classTypeId, classTypeId);
        }

        private static boolean same(Long a, Long b) {
            return a == null ? b == null : a.equals(b);
        }

        /** Call it off the main thread. */
        static Names load(Context context, Long groupId, Long subjectId, Long classTypeId) {
            SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
            StudyGroup group = groupId != null ? dbHelper.groups.get(groupId) : null;
            int studentCount =
                    group != null ? dbHelper.students
                            .getStudentsByGroupId(groupId, group.getSemester()).size() : 0;
            return of(groupId, subjectId, classTypeId, group, studentCount,
                      subjectId != null ? dbHelper.subjects.get(subjectId) : null,
                      classTypeId != null ? dbHelper.classTypes.get(classTypeId) : null);
        }

        /** The names of what was loaded for these ids; null for what doesn't exist. */
        static Names of(Long groupId, Long subjectId, Long classTypeId, StudyGroup group,
                int studentCount, StudySubject subject, StudyClassType classType) {
            Names names = new Names();
            names.groupId = groupId;
            names.subjectId = subjectId;
            names.classTypeId = classTypeId;
            if (group != null) {
                names.group = group.getCode();
                names.studentCount = studentCount;
            }
            if (subject != null) {
                names.subject = subject.toString();
                names.subjectShort = subject.getAbbr();
            }
            if (classType != null) {
                names.classType = classType.getTitle();
                names.classTypeShort = classType.getAbbr();
            }
            return names;
        }
    }

    private final BlankFragment fragment;
    private final BlankDialogs dialogs;
    /** The steps done so far while no blank is chosen; null ids for the others. */
    final BlankSelection pending = new BlankSelection();

    private Names names = new Names();
    private BlankData shownData;
    private boolean isSetupShown;

    private View root;
    private View setup;
    private TextView progressText;
    private ProgressBar progress;
    private View placeholder;
    private View blankLayout;

    BlankSetup(BlankFragment fragment, BlankDialogs dialogs) {
        this.fragment = fragment;
        this.dialogs = dialogs;
    }

    void bind(View rootView) {
        root = rootView;
        setup = rootView.findViewById(R.id.blankSetup);
        progressText = (TextView) rootView.findViewById(R.id.blankSetupProgressText);
        progress = (ProgressBar) rootView.findViewById(R.id.blankSetupProgress);
        placeholder = rootView.findViewById(R.id.blankPlaceholder);
        blankLayout = rootView.findViewById(R.id.blankLayout);
        rootView.findViewById(R.id.blankSetupRestore).setOnClickListener(v -> {
            if (fragment.getActivity() instanceof MainActivity) {
                ((MainActivity) fragment.getActivity()).onDbRestoreOptionClicked();
            }
        });
        // The blank leaves room for a card at the bottom, so it hides no row
        placeholder.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        updateBlankPadding());
    }

    void unbind() {
        root = null;
        shownData = null;
    }

    void saveTo(Bundle outState) {
        if (pending.groupId != null) outState.putLong(KEY_PENDING_GROUP_ID, pending.groupId);
        if (pending.subjectId != null) outState.putLong(KEY_PENDING_SUBJECT_ID, pending.subjectId);
        if (pending.classTypeId != null) {
            outState.putLong(KEY_PENDING_CLASS_TYPE_ID, pending.classTypeId);
        }
    }

    void restoreFrom(Bundle savedInstanceState) {
        pending.set(savedInstanceState.containsKey(KEY_PENDING_GROUP_ID)
                            ? savedInstanceState.getLong(KEY_PENDING_GROUP_ID) : null,
                    savedInstanceState.containsKey(KEY_PENDING_SUBJECT_ID)
                            ? savedInstanceState.getLong(KEY_PENDING_SUBJECT_ID) : null,
                    savedInstanceState.containsKey(KEY_PENDING_CLASS_TYPE_ID)
                            ? savedInstanceState.getLong(KEY_PENDING_CLASS_TYPE_ID) : null);
    }

    /** Adds the steps just done to the ones done before. */
    void addPending(Long groupId, Long subjectId, Long classTypeId) {
        pending.set(groupId != null ? groupId : pending.groupId,
                    subjectId != null ? subjectId : pending.subjectId,
                    classTypeId != null ? classTypeId : pending.classTypeId);
        if (isSetupShown) show(null);
    }

    void clearPending() {
        pending.set(null, null, null);
    }

    /**
     * Shows the setup checklist if {@code data} is null (no blank chosen), else the card for
     * a blank with nothing in it yet; and what is chosen in the choice bar.
     */
    void show(BlankData data) {
        if (root == null) return;
        shownData = data;
        isSetupShown = data == null;
        setup.setVisibility(isSetupShown ? View.VISIBLE : View.GONE);
        showPlaceholder(data);
        if (data != null) names = data.names; // loaded with the blank
        BlankSelection ids = isSetupShown ? pending : fragment.selection;
        if (names.isFor(ids.groupId, ids.subjectId, ids.classTypeId)) {
            showNames();
            return;
        }
        final Long groupId = ids.groupId, subjectId = ids.subjectId, classTypeId = ids.classTypeId;
        final Context context = fragment.getActivity().getApplicationContext();
        showNames(); // the old names (or none) until the new ones are loaded
        BackgroundTasks.execute(() -> Names.load(context, groupId, subjectId, classTypeId),
                                loaded -> {
                                    names = loaded;
                                    if (root != null) showNames();
                                }, null);
    }

    //============================= Choice bar and checklist =======================================

    private void showNames() {
        BlankSelection ids = isSetupShown ? pending : fragment.selection;
        Names n = names.isFor(ids.groupId, ids.subjectId, ids.classTypeId) ? names : new Names();
        boolean wide = fragment.getResources().getBoolean(R.bool.choice_bar_full_names);
        boolean[] done = {ids.groupId != null, ids.subjectId != null, ids.classTypeId != null};
        int next = !done[0] ? 0 : !done[1] ? 1 : !done[2] ? 2 : -1;
        if (!isSetupShown) next = -1;

        showChoice(R.id.btn_group_choice, R.string.group, n.group, done[0], next == 0);
        showChoice(R.id.btn_subject_choice, R.string.subject,
                   wide ? n.subject : n.subjectShort, done[1], next == 1);
        // The rating is chosen in the class type panel, and shown in its button
        boolean isRating = !isSetupShown && fragment.isBlankSummary;
        boolean isFinal = !isSetupShown && fragment.isBlankFinal;
        showChoice(R.id.btn_class_type_choice, R.string.class_type,
                   isFinal ? fragment.getString(R.string.final_grades)
                           : isRating ? fragment.getString(R.string.menu_blank_type_summary)
                           : wide ? n.classType : n.classTypeShort, done[2], next == 2);
        if (!isSetupShown) return;

        int doneCount = (done[0] ? 1 : 0) + (done[1] ? 1 : 0) + (done[2] ? 1 : 0);
        progress.setProgress(doneCount);
        progressText.setText(fragment.getString(R.string.blank_setup_progress, doneCount));

        showStep(R.id.blankSetupGroup, 1, R.string.blank_setup_group,
                 n.group == null ? fragment.getString(R.string.blank_setup_group_empty)
                         : fragment.getResources().getQuantityString(
                         R.plurals.blank_setup_students, n.studentCount, n.group,
                         n.studentCount),
                 done[0], next == 0,
                 v -> dialogs.showGroupChoiceDialog(pending.subjectId, pending.classTypeId));
        showStep(R.id.blankSetupSubject, 2, R.string.subject,
                 done[1] && n.subject != null ? n.subject
                         : fragment.getString(next == 1 ? R.string.blank_setup_subject_empty
                                                      : R.string.blank_setup_subject_wait),
                 done[1], next == 1,
                 v -> dialogs.showSubjectChoiceDialog(pending.groupId, pending.classTypeId));
        showStep(R.id.blankSetupClassType, 3, R.string.class_type,
                 done[2] && n.classType != null ? n.classType
                         : fragment.getString(next == 2 ? R.string.blank_setup_class_type_empty
                                                      : R.string.blank_setup_class_type_wait),
                 done[2], next == 2,
                 v -> dialogs.showClassTypeChoiceDialog(pending.subjectId, pending.groupId));
    }

    /** A button of the choice bar: what is chosen, else its name; the next step stands out. */
    private void showChoice(int buttonId, int labelId, String value, boolean done,
            boolean isNext) {
        Button button = (Button) root.findViewById(buttonId);
        button.setText(done && value != null ? value : fragment.getString(labelId));
        button.setSelected(isNext);
        button.setTextColor(done || isNext || !isSetupShown ? TEXT_NORMAL : TEXT_LATER);
    }

    private void showStep(int stepId, int number, int titleId, String status, boolean done,
            boolean isNext, View.OnClickListener onClick) {
        View step = root.findViewById(stepId);
        TextView badge = (TextView) step.findViewById(R.id.stepBadge);
        badge.setText(done ? "✓" : String.valueOf(number));
        badge.setBackgroundTintList(ColorStateList.valueOf(
                done ? COLOR_DONE : isNext ? COLOR_NEXT : COLOR_LATER));
        ((TextView) step.findViewById(R.id.stepTitle)).setText(titleId);
        ((TextView) step.findViewById(R.id.stepStatus)).setText(status);
        Button button = (Button) step.findViewById(R.id.stepButton);
        button.setText(done ? R.string.blank_setup_change : R.string.blank_setup_choose);
        button.setEnabled(done || isNext);
        button.setOnClickListener(onClick);
    }

    //============================= Card of an empty blank =========================================

    private void showPlaceholder(BlankData data) {
        TextView title = (TextView) root.findViewById(R.id.blankPlaceholderTitle);
        TextView text = (TextView) root.findViewById(R.id.blankPlaceholderText);
        Button button = (Button) root.findViewById(R.id.blankPlaceholderButton);
        Button secondButton = (Button) root.findViewById(R.id.blankPlaceholderSecondButton);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) placeholder.getLayoutParams();
        if (data != null && (data.studentList == null || data.studentList.isEmpty())) {
            // Little else is on the screen: the card is in the middle of it
            title.setText(fragment.getString(R.string.blank_no_students_title,
                                             data.names.group));
            text.setText(R.string.blank_no_students_text);
            button.setText(R.string.blank_no_students_import);
            button.setOnClickListener(v -> dialogs.showImportDialog());
            secondButton.setText(R.string.blank_no_students_add);
            secondButton.setOnClickListener(v -> dialogs.showStudentAUDDialog(
                    BaseAUDDialog.DIALOG_ADD, null, fragment.selection.groupId));
            secondButton.setVisibility(View.VISIBLE);
            params.gravity = Gravity.CENTER;
            placeholder.setVisibility(View.VISIBLE);
        } else if (data != null && data.type == BlankData.Type.CLASSES
                && (data.classList == null || data.classList.isEmpty())) {
            // Below the list of students, which may fill the screen
            title.setText(R.string.blank_no_classes_title);
            text.setText(R.string.blank_no_classes_text);
            button.setText(R.string.menu_blank_add_class_absents_select);
            button.setOnClickListener(v -> dialogs.showAbsentsSelectDialog());
            secondButton.setVisibility(View.GONE);
            params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            placeholder.setVisibility(View.VISIBLE);
        } else {
            placeholder.setVisibility(View.GONE);
        }
        placeholder.setLayoutParams(params);
        updateBlankPadding();
    }

    private void updateBlankPadding() {
        if (root == null) return;
        boolean atBottom = placeholder.getVisibility() == View.VISIBLE
                && (((FrameLayout.LayoutParams) placeholder.getLayoutParams()).gravity
                & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM;
        int padding = 0;
        if (atBottom) {
            FrameLayout.LayoutParams params =
                    (FrameLayout.LayoutParams) placeholder.getLayoutParams();
            padding = placeholder.getHeight() + params.topMargin + params.bottomMargin;
        }
        if (blankLayout.getPaddingBottom() != padding) {
            blankLayout.setPadding(blankLayout.getPaddingLeft(), blankLayout.getPaddingTop(),
                                   blankLayout.getPaddingRight(), padding);
        }
    }
}
