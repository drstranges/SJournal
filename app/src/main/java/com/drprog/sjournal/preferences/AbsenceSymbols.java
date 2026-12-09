package com.drprog.sjournal.preferences;

import android.content.Context;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.StudyMark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The absence symbols of the "Absent" setting, separated by commas, e.g. "н, нп": the first is
 * a plain absence, the others kinds of it (an excused one, say).
 * <p>
 * A plain absence is stored without a symbol and shows the first symbol, whatever it is now.
 * Another kind is stored with its symbol, which it keeps when the setting changes.
 */
public final class AbsenceSymbols {
    /** Longest symbol: it has to fit a journal cell. */
    public static final int MAX_LENGTH = 3;

    private final List<String> symbols;

    private AbsenceSymbols(List<String> symbols) {
        this.symbols = symbols;
    }

    public static AbsenceSymbols of(Context context) {
        String fallback = context.getString(R.string.symbol_absent);
        return parse(PrefsManager.getInstance(context).getPrefs()
                             .getString(PrefsManager.PREFS_BLANK_ABSENT_SYMBOL, fallback),
                     fallback);
    }

    /** The symbols of the setting: trimmed, cut to {@link #MAX_LENGTH}, without repeats. */
    public static AbsenceSymbols parse(String value, String fallback) {
        List<String> list = new ArrayList<String>();
        if (value != null) {
            for (String part : value.split(",")) {
                String symbol = part.trim();
                if (symbol.length() > MAX_LENGTH) symbol = symbol.substring(0, MAX_LENGTH).trim();
                if (!symbol.isEmpty() && !list.contains(symbol)) list.add(symbol);
            }
        }
        if (list.isEmpty()) list.add(fallback);
        return new AbsenceSymbols(Collections.unmodifiableList(list));
    }

    /** The first symbol of the setting longer than {@link #MAX_LENGTH}, or null if none is. */
    public static String tooLong(String value) {
        if (value == null) return null;
        for (String part : value.split(",")) {
            String symbol = part.trim();
            if (symbol.length() > MAX_LENGTH) return symbol;
        }
        return null;
    }

    public List<String> all() {
        return symbols;
    }

    /** The plain absence. */
    public String first() {
        return symbols.get(0);
    }

    public boolean hasKinds() {
        return symbols.size() > 1;
    }

    /**
     * The symbol a tap puts after this one, where taps go through the kinds as in the roll
     * call: the first after none (null), and none after the last.
     */
    public String after(String symbol) {
        int next = symbol == null ? 0 : symbols.indexOf(symbol) + 1;
        return next < symbols.size() ? symbols.get(next) : null;
    }

    /** What an absence shows: its own symbol, or the first one for a plain absence. */
    public String shownFor(StudyMark absence) {
        String own = absence != null ? absence.getSymbol() : null;
        return own != null && !own.isEmpty() ? own : first();
    }

    /** The absence to store for a symbol chosen: a plain one, without a symbol, for the first. */
    public StudyMark absence(long studentId, long classId, String symbol) {
        return new StudyMark(null, studentId, classId, StudyMark.TYPE_ABSENT, null,
                             symbol == null || symbol.equals(first()) ? null : symbol, null);
    }
}
