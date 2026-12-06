package com.drprog.sjournal.dialogs.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.entity.Student;

import java.util.ArrayList;
import java.util.List;

/**
 * The students of an import, one row each: a mark, the name, then the reason a student is
 * skipped or the other fields.
 * <p>
 * Created by Romka on 12.08.2014.
 */
public class StudentImportListAdapter extends BaseAdapter {
    public static final int STATUS_OK = 0;
    public static final int STATUS_INVALID = 1;
    public static final int STATUS_ID_USED = 2;
    public static final int STATUS_IN_GROUP = 3;
    public static final int STATUS_LISTED_TWICE = 4;

    private static final int COLOR_OK = Color.parseColor("#2E7D32");
    private static final int COLOR_SKIPPED = Color.parseColor("#8A4B00");
    private static final int COLOR_MIDDLE_NAME = Color.parseColor("#757575");
    private static final int BACKGROUND_SKIPPED = Color.parseColor("#FFF3E0");
    private static final String NOT_SPECIFIED = "[???]";

    private List<Student> studentList;
    private int[] statuses = new int[0];
    private final Context context;

    public StudentImportListAdapter(Context context, List<Student> studentList) {
        this.studentList = studentList;
        this.context = context;
    }

    /** {@code statuses} has a STATUS_ for each student; null if all of them are OK. */
    public void setStudentList(List<Student> studentList, int[] statuses) {
        this.studentList = studentList;
        this.statuses = statuses != null ? statuses : new int[0];
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return studentList.size();
    }

    @Override
    public Object getItem(int position) {
        return studentList.get(position);
    }

    @Override
    public long getItemId(int position) {
        Long id = studentList.get(position).getId();
        return id != null ? id : -1L;
    }

    private int status(int position) {
        return position < statuses.length ? statuses[position] : STATUS_OK;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context)
                    .inflate(R.layout.item_import_student, parent, false);
        }
        TextView mark = (TextView) convertView.findViewById(R.id.viewMark);
        TextView name = (TextView) convertView.findViewById(R.id.viewName);
        TextView details = (TextView) convertView.findViewById(R.id.viewDetails);

        Student student = studentList.get(position);
        int status = status(position);
        boolean ok = status == STATUS_OK;
        mark.setText(ok ? "✓" : "–");
        mark.setTextColor(ok ? COLOR_OK : COLOR_SKIPPED);
        convertView.setBackgroundColor(ok ? Color.TRANSPARENT : BACKGROUND_SKIPPED);

        name.setText(name(student));
        String text = ok ? details(student) : reason(status, student);
        details.setText(text);
        details.setTextColor(ok ? name.getCurrentTextColor() : COLOR_SKIPPED);
        details.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        return convertView;
    }

    private String reason(int status, Student student) {
        switch (status) {
            case STATUS_ID_USED:
                return context.getString(R.string.import_status_id_used);
            case STATUS_IN_GROUP:
                return context.getString(R.string.import_status_in_group);
            case STATUS_LISTED_TWICE:
                return context.getString(R.string.import_status_listed_twice);
            default:
                return (student.isValid() & Student.CODE_ERROR_ID) != 0
                        ? context.getString(R.string.import_status_id_invalid)
                        : context.getString(R.string.import_status_no_name);
        }
    }

    /** The ID and the notes, as they are. */
    private static String details(Student student) {
        return join(" · ", student.getId() != null ? "ID " + student.getId() : null,
                    student.getEmail(), student.getMobilePhone(), student.getPhone(),
                    student.getNote());
    }

    /**
     * Last name bold, first name plain, middle name grey italic: what goes into which field
     * shows, e.g. "Potter Harry James" as three names, not one last name.
     */
    private static CharSequence name(Student student) {
        SpannableStringBuilder name = new SpannableStringBuilder();
        append(name, student.getLastName(), new StyleSpan(Typeface.BOLD));
        name.append(' ');
        append(name, student.getFirstName());
        String middleName = student.getMiddleName();
        if (!TextUtils.isEmpty(middleName) && !middleName.trim().isEmpty()) {
            name.append(' ');
            append(name, middleName.trim(), new StyleSpan(Typeface.ITALIC),
                   new ForegroundColorSpan(COLOR_MIDDLE_NAME));
        }
        return name;
    }

    /** The text with the styles, or a marked "[???]" if there is none. */
    private static void append(SpannableStringBuilder builder, String text, Object... styles) {
        int start = builder.length();
        if (TextUtils.isEmpty(text) || text.trim().isEmpty()) {
            builder.append(NOT_SPECIFIED);
            builder.setSpan(new ForegroundColorSpan(COLOR_SKIPPED), start, builder.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return;
        }
        builder.append(text.trim());
        for (Object style : styles) {
            builder.setSpan(style, start, builder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static String join(String separator, String... parts) {
        List<String> nonEmpty = new ArrayList<String>();
        for (String part : parts) {
            if (part != null && !part.trim().isEmpty()) nonEmpty.add(part.trim());
        }
        return TextUtils.join(separator, nonEmpty);
    }

    public void clear() {
        studentList.clear();
        statuses = new int[0];
        notifyDataSetChanged();
    }
}
