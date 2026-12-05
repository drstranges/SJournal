package com.drprog.sjournal.db.prefs;

import android.content.Context;
import android.text.TextPaint;

import com.drprog.sjournal.blank.Blank;
import com.drprog.sjournal.dialogs.DimensionSetDialog;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The Default style's class columns fit the summary's headers on the phone's screen; the widths
 * of a profile of the user's own stay as chosen. Text is only measured in native graphics.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "uk-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DefaultStyleWidthTest {

    private final Context context = RuntimeEnvironment.getApplication();

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void defaultClassColumns_fitTheSummaryHeaders_withAWidthTheEditorOffers() {
        List<Dimensions> style = profile(TableDimensions.STR_DEFAULT);
        int width = find(style, Blank.KEY_CLASS_TOP).getViewWidth();

        TextPaint paint = new TextPaint();
        paint.setTextSize(16 * context.getResources().getDisplayMetrics().scaledDensity);
        assertTrue(width + " px for \"Результат\"", width >= paint.measureText("Результат"));
        assertTrue(Arrays.asList(DimensionSetDialog.viewWidths).contains(width));
        assertEquals("the marks are as wide",
                     width, (int) find(style, Blank.KEY_CLASS_BODY).getViewWidth());
        assertEquals((Integer) width, find(style, Blank.KEY_ABSENT_CEIL).getViewWidth());
    }

    @Test
    public void ownProfile_keepsItsWidths() {
        DimensionsContainer container = new DimensionsContainer(context);
        container.setDimensionsList(container.loadCurrentDimensionProfile());
        container.findDimensions(Blank.KEY_CLASS_TOP).setViewWidth(100);
        container.saveDimensionProfile("Mine");

        TestDb.resetHelpers(); // opened again, as when the app starts

        assertEquals((Integer) 100, find(profile("Mine"), Blank.KEY_CLASS_TOP).getViewWidth());
    }

    private List<Dimensions> profile(String name) {
        return SQLiteProfileHelper.getInstance(context, true).dimensions.getProfile(name);
    }

    private static Dimensions find(List<Dimensions> style, int key) {
        for (Dimensions dims : style) {
            if (dims.getKey() == key) return dims;
        }
        throw new AssertionError("no style for " + key);
    }
}
