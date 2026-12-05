package com.drprog.sjournal.testutil;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.provider.CalendarContract;

import org.robolectric.Robolectric;

import java.util.ArrayList;
import java.util.List;

/** Calendar provider returning {@link #eventTitles} for any query, ignoring the time window. */
public class FakeCalendarProvider extends ContentProvider {

    public static final List<String> eventTitles = new ArrayList<String>();
    public static volatile int queries;

    /** Registers the provider with no events. */
    public static void install() {
        eventTitles.clear();
        queries = 0;
        Robolectric.setupContentProvider(FakeCalendarProvider.class, CalendarContract.AUTHORITY);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        queries++;
        MatrixCursor cursor = new MatrixCursor(projection);
        for (String title : eventTitles) {
            cursor.addRow(new Object[]{title});
        }
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
            String[] selectionArgs) {
        return 0;
    }
}
