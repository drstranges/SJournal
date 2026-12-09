package com.drprog.sjournal.blank;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.preferences.PrefsManager;
import com.drprog.sjournal.utils.BackgroundTasks;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The journal tabs under the choice bar, to switch journals with one tap: one tab per group and
 * subject with classes in the group's current semester, by group and then subject, so a tab
 * keeps its place. A tab opens the class type of its latest class. The open journal has a tab,
 * selected, even with no classes yet.
 * <p>
 * The user can hide the strip with its close button; a message then says that the menu brings it
 * back, with Undo. Hidden or not is kept in {@link PrefsManager#PREFS_JOURNAL_TABS_SHOWN}.
 */
class JournalTabs {
    /** How long the message after hiding the strip stays. */
    static final long MESSAGE_MILLIS = 8000;

    /** A tab: what it opens and what it says. */
    static class Journal {
        final long groupId, subjectId, classTypeId;
        final String label;

        /** What the tabs are sorted by. */
        final String group, subject;

        Journal(long groupId, long subjectId, long classTypeId, String group, String subject) {
            this.groupId = groupId;
            this.subjectId = subjectId;
            this.classTypeId = classTypeId;
            this.group = group;
            this.subject = subject;
            this.label = group + " · " + subject;
        }

        boolean isFor(Long groupId, Long subjectId) {
            return groupId != null && subjectId != null
                    && this.groupId == groupId && this.subjectId == subjectId;
        }

        /**
         * The journals with classes in this semester, and the open one ({@code open}, may be
         * incomplete) if it has none yet, by group and then subject. Call it off the main
         * thread.
         */
        static List<Journal> load(Context context, BlankSelection open) {
            SQLiteJournalHelper db = SQLiteJournalHelper.getWritableInstance(context);
            List<Journal> journals = new ArrayList<Journal>();
            boolean hasOpen = false;
            for (long[] ids : db.classes.getJournalsOfCurrentSemester()) {
                Journal journal = of(db, ids[0], ids[1], ids[2]);
                if (journal == null) continue;
                hasOpen |= journal.isFor(open.groupId, open.subjectId);
                journals.add(journal);
            }
            if (!hasOpen && open.isComplete()) {
                Journal journal = of(db, open.groupId, open.subjectId, open.classTypeId);
                if (journal != null) journals.add(journal);
            }
            final Collator collator = Collator.getInstance();
            Collections.sort(journals, (a, b) -> {
                int byGroup = collator.compare(a.group, b.group);
                return byGroup != 0 ? byGroup : collator.compare(a.subject, b.subject);
            });
            return journals;
        }

        private static Journal of(SQLiteJournalHelper db, long groupId, long subjectId,
                long classTypeId) {
            StudyGroup group = db.groups.get(groupId);
            StudySubject subject = db.subjects.get(subjectId);
            if (group == null || subject == null) return null;
            String abbr = subject.getAbbr();
            String name = abbr != null && !abbr.trim().isEmpty() ? abbr : subject.getTitle();
            return new Journal(groupId, subjectId, classTypeId, group.getCode(), name);
        }
    }

    private final BlankFragment fragment;

    private View strip;
    private ViewGroup tabs;
    private HorizontalScrollView scroll;
    private View message;
    private final Runnable hideMessage = () -> {
        if (message != null) message.setVisibility(View.GONE);
    };

    /** What the strip was last shown for, to show it again after Undo. */
    private boolean journalOpen;
    private int loadGeneration;

    JournalTabs(BlankFragment fragment) {
        this.fragment = fragment;
    }

    void bind(View rootView) {
        strip = rootView.findViewById(R.id.journalTabs);
        tabs = (ViewGroup) rootView.findViewById(R.id.journalTabsList);
        scroll = (HorizontalScrollView) rootView.findViewById(R.id.journalTabsScroll);
        message = rootView.findViewById(R.id.journalTabsMessage);
        rootView.findViewById(R.id.journalTabsClose).setOnClickListener(v -> {
            setShown(false);
            message.setVisibility(View.VISIBLE);
            message.removeCallbacks(hideMessage);
            message.postDelayed(hideMessage, MESSAGE_MILLIS);
        });
        rootView.findViewById(R.id.journalTabsUndo).setOnClickListener(v -> {
            hideMessage.run();
            setShown(true);
        });
    }

    void unbind() {
        if (message != null) message.removeCallbacks(hideMessage);
        strip = null;
        tabs = null;
        scroll = null;
        message = null;
        loadGeneration++;
    }

    boolean isShown() {
        return prefs().getBoolean(PrefsManager.PREFS_JOURNAL_TABS_SHOWN, true);
    }

    /** Shows or hides the strip for good, as the close button, Undo and the menu do. */
    void setShown(boolean shown) {
        prefs().edit().putBoolean(PrefsManager.PREFS_JOURNAL_TABS_SHOWN, shown).apply();
        if (fragment.getActivity() != null) fragment.getActivity().invalidateOptionsMenu();
        if (shown) {
            show(journalOpen);
        } else if (strip != null) {
            loadGeneration++;
            strip.setVisibility(View.GONE);
        }
    }

    /**
     * Loads the journals in the background and shows their tabs, if they are not hidden.
     * It is shown if there is another journal to switch to: two tabs or more, or one while no
     * journal is open.
     *
     * @param journalOpen whether a journal is shown, not the setup checklist
     */
    void show(boolean journalOpen) {
        this.journalOpen = journalOpen;
        if (strip == null) return;
        if (!isShown()) {
            strip.setVisibility(View.GONE);
            return;
        }
        final int generation = ++loadGeneration;
        final Context context = fragment.getActivity().getApplicationContext();
        final BlankSelection open = new BlankSelection();
        if (journalOpen) {
            BlankSelection s = fragment.selection;
            open.set(s.groupId, s.subjectId, s.classTypeId);
        }
        BackgroundTasks.execute(() -> Journal.load(context, open), journals -> {
            if (generation != loadGeneration || strip == null) return;
            showTabs(journals, open);
        }, null);
    }

    private void showTabs(List<Journal> journals, BlankSelection open) {
        tabs.removeAllViews();
        int needed = journalOpen ? 2 : 1;
        if (journals.size() < needed) {
            strip.setVisibility(View.GONE);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(strip.getContext());
        Button openTab = null;
        for (final Journal journal : journals) {
            Button tab = (Button) inflater.inflate(R.layout.item_journal_tab, tabs, false);
            tab.setText(journal.label);
            boolean isOpen = journal.isFor(open.groupId, open.subjectId);
            tab.setSelected(isOpen);
            if (isOpen) openTab = tab;
            tab.setOnClickListener(v -> {
                if (!v.isSelected()) fragment.openJournal(journal.groupId, journal.subjectId,
                                                          journal.classTypeId);
            });
            tabs.addView(tab);
        }
        strip.setVisibility(View.VISIBLE);
        if (openTab != null) {
            // The open journal's tab in sight, in case it was scrolled off
            final Button tab = openTab;
            scroll.post(() -> {
                if (scroll == null) return;
                if (tab.getRight() - scroll.getScrollX() > scroll.getWidth()
                        || tab.getLeft() < scroll.getScrollX()) {
                    scroll.scrollTo(Math.max(0, tab.getLeft() - tabs.getPaddingStart()), 0);
                }
            });
        }
    }

    private SharedPreferences prefs() {
        return PrefsManager.getInstance(fragment.getActivity()).getPrefs();
    }
}
