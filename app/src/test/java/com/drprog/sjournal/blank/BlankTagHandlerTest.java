package com.drprog.sjournal.blank;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcel;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.db.SQLiteJournalHelper;
import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;
import com.drprog.sjournal.dialogs.MarkAUDDialog;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BlankTagHandlerTest {

    private Context context;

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
    public void markDialogArguments_surviveParcelingWithViewAttached() {
        BlankTagHandler handler = new BlankTagHandler(BlankTagHandler.CeilType.MARK, 12L, 34L, "5");
        handler.setTextView(new TextView(context));
        MarkAUDDialog dialog = MarkAUDDialog.newInstance(null, null, 0, handler);

        // What the framework does with the saved state when the app goes to the background
        Bundle restored = parcelAndRead(dialog.getArguments());

        BlankTagHandler restoredHandler =
                (BlankTagHandler) restored.getSerializable("ARG_TAG_HANDLER");
        assertEquals(Long.valueOf(12L), restoredHandler.getClassId());
        assertEquals(Long.valueOf(34L), restoredHandler.getStudentId());
        assertEquals(BlankTagHandler.CeilType.MARK, restoredHandler.getCeilType());
        assertEquals("5", restoredHandler.getText());
        assertNull(restoredHandler.getTextView());
    }

    @Test
    public void everyMarkCell_isFoundByItsTag() {
        // refreshMark() finds the cell to update by the handler returned from the dialog
        SQLiteJournalHelper dbHelper = SQLiteJournalHelper.getWritableInstance(context);
        StudyGroup group = dbHelper.groups.getAll(null).get(0);
        StudySubject subject = dbHelper.subjects.getAllByFilter(group.getId(), null).get(0);
        StudyClassType classType =
                dbHelper.classTypes.getAllByFilter(subject.getId(), group.getId()).get(0);
        LinearLayout blank = new BlankLoader(context, group.getId(), subject.getId(),
                                             classType.getId(), false, null, false)
                .loadInBackground();

        List<TextView> markCells = new ArrayList<TextView>();
        collectMarkCells(blank, markCells);
        assertTrue(markCells.size() > 100);
        for (TextView cell : markCells) {
            BlankTagHandler fromCell = (BlankTagHandler) cell.getTag();
            BlankTagHandler fromDialog = new BlankTagHandler(BlankTagHandler.CeilType.MARK,
                                                             fromCell.getClassId(),
                                                             fromCell.getStudentId(), "4");
            assertSame(cell, blank.findViewWithTag(fromDialog));
        }
    }

    private static void collectMarkCells(View view, List<TextView> out) {
        if (view.getTag() instanceof BlankTagHandler) {
            BlankTagHandler tag = (BlankTagHandler) view.getTag();
            if (tag.getClassId() != null && tag.getStudentId() != null
                    && tag.getStudentId() >= 0) {
                out.add((TextView) view);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectMarkCells(group.getChildAt(i), out);
            }
        }
    }

    private static Bundle parcelAndRead(Bundle bundle) {
        Parcel parcel = Parcel.obtain();
        try {
            parcel.writeBundle(bundle);
            parcel.setDataPosition(0);
            Bundle restored = parcel.readBundle(BlankTagHandlerTest.class.getClassLoader());
            restored.size(); // unparcel now
            return restored;
        } finally {
            parcel.recycle();
        }
    }
}
