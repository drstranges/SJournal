package com.drprog.sjournal.db;

import android.os.Parcel;
import android.os.Parcelable;

import com.drprog.sjournal.blank.Blank;
import com.drprog.sjournal.db.entity.Rule;
import com.drprog.sjournal.db.prefs.Dimensions;
import com.drprog.sjournal.db.prefs.DimensionsContainer;
import com.drprog.sjournal.db.utils.CompareSign;
import com.drprog.sjournal.testutil.TestDb;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * What Android does with a style being edited, a style dialog's arguments, or the rules of a
 * summary column when it saves the screen's state: writes them to a Parcel and reads them back.
 * Robolectric keeps saved state in memory, so the other tests never do this.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ParcelRoundTripTest {

    @Before
    public void setUp() {
        TestDb.resetHelpers();
    }

    @After
    public void tearDown() {
        TestDb.resetHelpers();
    }

    @Test
    public void everyStyleOfTheDefaultProfile_survives() {
        List<Dimensions> profile =
                new DimensionsContainer(RuntimeEnvironment.getApplication())
                        .loadCurrentDimensionProfile();
        assertEquals(true, profile.size() > 5);

        for (Dimensions dims : profile) {
            assertSameStyle(dims, roundTrip(dims, Dimensions.CREATOR));
        }
    }

    @Test
    public void editedStyle_withNoValuesSet_survives() {
        Dimensions dims = new Dimensions(RuntimeEnvironment.getApplication());
        dims.setKey(Blank.KEY_NAME_LEFT);
        dims.setTextSize(20);
        dims.setViewWidth(null);
        dims.setTextColor(null);
        dims.setBgColor(0xFFFF0000);
        dims.setTextStyle(null);
        dims.setMaxLines(1);

        Dimensions copy = roundTrip(dims, Dimensions.CREATOR);

        assertSameStyle(dims, copy);
        assertNull(copy.getViewWidth());
        assertNull(copy.getTextColor());
    }

    @Test
    public void rules_survive_andStillApply() {
        Rule number = new Rule(CompareSign.GREATER_EQUAL, "2", -5);
        number.setId(7L);
        Rule text = new Rule(CompareSign.EQUAL, "+", 2);

        Rule numberCopy = roundTrip(number, Rule.CREATOR);
        Rule textCopy = roundTrip(text, Rule.CREATOR);

        assertEquals(number, numberCopy);
        assertEquals(Long.valueOf(7L), numberCopy.getId());
        assertEquals(Integer.valueOf(-5), numberCopy.applyTo(3));
        assertNull(numberCopy.applyTo(1));
        assertEquals(text, textCopy);
        assertNull(textCopy.getId());
        assertEquals(Integer.valueOf(2), textCopy.applyTo("+"));
        assertNull(textCopy.applyTo("-"));
    }

    private static <T extends Parcelable> T roundTrip(T value, Parcelable.Creator<T> creator) {
        Parcel parcel = Parcel.obtain();
        try {
            value.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            return creator.createFromParcel(parcel);
        } finally {
            parcel.recycle();
        }
    }

    private static void assertSameStyle(Dimensions expected, Dimensions actual) {
        String key = "key " + expected.getKey();
        assertEquals(key, expected.getProfileName(), actual.getProfileName());
        assertEquals(key, expected.getKey(), actual.getKey());
        assertEquals(key, expected.getTextSize(), actual.getTextSize());
        assertEquals(key, expected.getTextColor(), actual.getTextColor());
        assertEquals(key, expected.getTextStyle(), actual.getTextStyle());
        assertEquals(key, expected.getBgColor(), actual.getBgColor());
        assertEquals(key, expected.getViewWidth(), actual.getViewWidth());
        assertEquals(key, expected.getGravity(), actual.getGravity());
        assertEquals(key, expected.getLayoutWidth(), actual.getLayoutWidth());
        assertEquals(key, expected.getLayoutHeight(), actual.getLayoutHeight());
        assertEquals(key, expected.getMaxLines(), actual.getMaxLines());
        assertEquals(key, expected.getMarginsLeft(), actual.getMarginsLeft());
        assertEquals(key, expected.getMarginsTop(), actual.getMarginsTop());
        assertEquals(key, expected.getMarginsRight(), actual.getMarginsRight());
        assertEquals(key, expected.getMarginsBottom(), actual.getMarginsBottom());
        assertEquals(key, expected.getPaddingLeft(), actual.getPaddingLeft());
        assertEquals(key, expected.getPaddingTop(), actual.getPaddingTop());
        assertEquals(key, expected.getPaddingRight(), actual.getPaddingRight());
        assertEquals(key, expected.getPaddingBottom(), actual.getPaddingBottom());
    }
}
