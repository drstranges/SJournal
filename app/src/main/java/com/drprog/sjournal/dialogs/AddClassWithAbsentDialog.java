package com.drprog.sjournal.dialogs;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.Fragment;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import com.drprog.sjournal.R;
import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.TableClasses;
import com.drprog.sjournal.db.entity.Student;
import com.drprog.sjournal.db.entity.StudyClass;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.dialogs.utils.BaseDialogFragment;
import com.drprog.sjournal.preferences.AbsenceSymbols;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The roll call: adds a class, today's unless another date is chosen, with the absentees.
 * <p>
 * Everyone is present at first. A tap on a student puts an absence, and with several
 * {@link AbsenceSymbols kinds of absence} each further tap puts the next kind, e.g.
 * "a" → "ea" → present again.
 * <p>
 * Created by Romka on 22.08.2014.
 */
public class AddClassWithAbsentDialog extends BaseDialogFragment
        implements DatePickerDialog.OnDateSetListener {
    public static final String TAG = "ABSENT_SELECT_DIALOG";

    private static final String ARG_GROUP_ID = "ARG_GROUP_ID";
    private static final String ARG_SUBJECT_ID = "ARG_SUBJECT_ID";
    private static final String ARG_CLASS_TYPE_ID = "ARG_CLASS_TYPE_ID";
    private static final String KEY_CALENDAR = "Calendar";
    private static final String KEY_ABSENCES = "Absences";

    private Long argGroupId;
    private Long argSubjectId;
    private Long argClassTypeId;

    private Calendar calendar = Calendar.getInstance();
    /** The absent students: the absence symbol shown for each, by student id. */
    private HashMap<Long, String> absences = new HashMap<Long, String>();
    private AbsenceSymbols symbols;
    private final List<Student> students = new ArrayList<Student>();

    private EditText editText;
    private ListView listView;
    private Button btnDate;
    private Button btnOk;
    private TextView hintView;
    private View countBar;
    private TextView absentCountView;
    private TextView presentCountView;
    private ArrayAdapter<Student> adapter;


    public static AddClassWithAbsentDialog newInstance(Fragment clickListener, Integer requestCode,
            Long groupId, Long subjectId, Long classTypeId) {
        AddClassWithAbsentDialog dialog = new AddClassWithAbsentDialog();
        if (clickListener != null && requestCode != null) {
            dialog.setTargetFragment(clickListener, requestCode);
        }
        Bundle bundle = new Bundle();

        if (groupId != null) { bundle.putLong(ARG_GROUP_ID, groupId); }
        if (subjectId != null) { bundle.putLong(ARG_SUBJECT_ID, subjectId); }
        if (classTypeId != null) { bundle.putLong(ARG_CLASS_TYPE_ID, classTypeId); }

        dialog.setArguments(bundle);
        return dialog;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments().containsKey(ARG_GROUP_ID)) {
            argGroupId = getArguments().getLong(ARG_GROUP_ID);
        }
        if (getArguments().containsKey(ARG_SUBJECT_ID)) {
            argSubjectId = getArguments().getLong(ARG_SUBJECT_ID);
        }
        if (getArguments().containsKey(ARG_CLASS_TYPE_ID)) {
            argClassTypeId = getArguments().getLong(ARG_CLASS_TYPE_ID);
        }
        if (savedInstanceState != null) {
            Serializable savedCalendar = savedInstanceState.getSerializable(KEY_CALENDAR);
            if (savedCalendar instanceof Calendar) calendar = (Calendar) savedCalendar;
            Serializable savedAbsences = savedInstanceState.getSerializable(KEY_ABSENCES);
            if (savedAbsences instanceof Map) {
                absences = new HashMap<Long, String>((Map<Long, String>) savedAbsences);
            }
        }
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        // The title is a row of the layout, to have the date button in it
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return dialog;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.dialog_absent_check, container);
        editText = (EditText) v.findViewById(R.id.edit);
        TextView emptyView = (TextView) v.findViewById(R.id.empty);
        listView = (ListView) v.findViewById(R.id.list);
        listView.setEmptyView(emptyView);
        hintView = (TextView) v.findViewById(R.id.roll_call_hint);
        countBar = v.findViewById(R.id.roll_call_count_bar);
        absentCountView = (TextView) v.findViewById(R.id.roll_call_absent_count);
        presentCountView = (TextView) v.findViewById(R.id.roll_call_present_count);
        btnDate = (Button) v.findViewById(R.id.button_date);
        btnDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new DatePickerDialog(getActivity(), AddClassWithAbsentDialog.this,
                                     calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                                     calendar.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        btnOk = (Button) v.findViewById(R.id.button_ok);
        Button btnCancel = (Button) v.findViewById(R.id.button_cancel);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        return v;

    }

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        showDate();

        if (argGroupId == null || argSubjectId == null || argClassTypeId == null) {
            return;
        }
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        StudyGroup studyGroup = dbHelper.groups.get(argGroupId);
        if (studyGroup == null) return;

        symbols = AbsenceSymbols.of(getActivity());
        students.clear();
        // The class is added to the group's current semester
        students.addAll(dbHelper.students.getStudentsByGroupId(argGroupId,
                                                               studyGroup.getSemester()));

        adapter = new ArrayAdapter<Student>(getActivity(), R.layout.item_absent_list,
                                            android.R.id.text1, students) {
            @Override
            public boolean hasStableIds() {
                return true;
            }

            @Override
            public long getItemId(int position) {
                if (position >= 0 && position < getCount()) {
                    return getItem(position).getId();
                }
                return -1;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = super.getView(position, convertView, parent);
                String symbol = absences.get(getItem(position).getId());
                ((TextView) row.findViewById(R.id.roll_call_number))
                        .setText(String.valueOf(position + 1));
                TextView mark = (TextView) row.findViewById(R.id.roll_call_mark);
                mark.setText(symbol);
                mark.setVisibility(symbol != null ? View.VISIBLE : View.GONE);
                row.setBackgroundResource(symbol != null ? R.color.roll_call_absent_row : 0);
                return row;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            // Each tap puts the next kind of absence; after the last the student is present again
            String next = symbols.after(absences.get(id));
            if (next != null) absences.put(id, next); else absences.remove(id);
            adapter.notifyDataSetChanged();
            showCount();
        });

        boolean hasStudents = !students.isEmpty();
        hintView.setVisibility(hasStudents ? View.VISIBLE : View.GONE);
        countBar.setVisibility(hasStudents ? View.VISIBLE : View.GONE);
        hintView.setText(symbols.hasKinds()
                                 ? getString(R.string.roll_call_hint_kinds,
                                             TextUtils.join(" → ", symbols.all()))
                                 : getString(R.string.roll_call_hint));
        showCount();

        btnOk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addClass();
            }
        });
    }

    /** Adds the class with the absences marked; stays open if it could not be saved. */
    private void addClass() {
        String abbr = editText.getText().toString();
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(getActivity());
        int semester = dbHelper.groups.get(argGroupId).getSemester();
        String date = TableClasses.dateFormat.format(calendar.getTime());
        StudyClass studyClass =
                new StudyClass(null, semester, argGroupId, argSubjectId, argClassTypeId,
                               date, null, abbr, null, null, null);
        boolean res;
        dbHelper.getWritableDatabase().beginTransaction();
        try {
            long classId = dbHelper.classes.insert(studyClass);
            res = classId >= 0;
            if (res) {
                for (Student student : students) {
                    String symbol = absences.get(student.getId());
                    if (symbol == null) continue;
                    res = res && dbHelper.marks.insert(
                            symbols.absence(student.getId(), classId, symbol)) >= 0;
                }
            }
            if (res) dbHelper.getWritableDatabase().setTransactionSuccessful();
        } finally {
            dbHelper.getWritableDatabase().endTransaction();
        }
        if (res) {
            sendCallbackOk();
        } else {
            showNotify(null, R.string.error);
        }
    }

    /** The date button: "Today, 12/8/26", or the day of the week for another date. */
    private void showDate() {
        Calendar now = Calendar.getInstance();
        boolean today = calendar.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && calendar.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        String day = today
                ? getString(R.string.roll_call_today)
                : new SimpleDateFormat("EEE", Locale.getDefault()).format(calendar.getTime());
        String date = DateFormat.getDateFormat(getActivity()).format(calendar.getTime());
        btnDate.setText(day + ", " + date);
    }

    private void showCount() {
        int absent = 0;
        for (Student student : students) {
            if (absences.containsKey(student.getId())) absent++;
        }
        absentCountView.setText(getString(R.string.roll_call_absent_count, absent));
        presentCountView.setText(
                getString(R.string.roll_call_present_count, students.size() - absent));
    }

    @Override
    public void onDateSet(DatePicker view, int year, int monthOfYear, int dayOfMonth) {
        calendar.set(year, monthOfYear, dayOfMonth);
        showDate();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable(KEY_CALENDAR, calendar);
        outState.putSerializable(KEY_ABSENCES, absences);
    }
}
