package com.drprog.sjournal.utils;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.util.Log;

import com.drprog.sjournal.db.entity.StudyClassType;
import com.drprog.sjournal.db.entity.StudyGroup;
import com.drprog.sjournal.db.entity.StudySubject;

import java.util.Calendar;
import java.util.List;

/**
 * Created by Romka on 30.08.2014.
 */
public class CalendarSyncUtils {
    public static class GSTHandler{
        public long groupId = -1;
        public long subjectId = -1;
        public long classTypeId = -1;
        public String eventTitle;

        public GSTHandler(long groupId, long subjectId, long classTypeId, String eventTitle) {
            this.groupId = groupId;
            this.subjectId = subjectId;
            this.classTypeId = classTypeId;
            this.eventTitle = eventTitle;
        }

    }

    public static final String[] EVENT_PROJECTION = new String[] {
            CalendarContract.Instances.TITLE,
            //CalendarContract.Events.DTSTART,
//            CalendarContract.Events.DTEND,
            //CalendarContract.Events.DESCRIPTION
    };

    private static final int PROJECTION_TITLE = 0;
//    private static final int PROJECTION_DTSTART = 1;
//    private static final int PROJECTION_DTEND = 2;
    //private static final int PROJECTION_DESCRIPTION = 3;





    public static GSTHandler syncCalendarEvents(Context context, long window, List<StudyGroup> groupList, List<StudySubject> subjectList, List<StudyClassType> classTypeList){
        if (groupList == null || groupList.isEmpty()
                || subjectList == null || subjectList.isEmpty()
                || classTypeList == null || classTypeList.isEmpty()) return null;

        GSTHandler gstHandler = null;
        StudyGroup group = null;
        StudySubject subject = null;
        StudyClassType classType = null;

        long time = Calendar.getInstance().getTimeInMillis();
        //Uri uri = CalendarContract.Instances.CONTENT_URI;
        //String selection = "((" + CalendarContract.Instances.DTSTART + " <= ?) and (" + CalendarContract.Instances.DTEND + " >= ?))";
        //String[] selectionArgs = new String[]{String.valueOf(time - window), String.valueOf(time + window)};
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, time - window);
        ContentUris.appendId(builder, time + window);

        Cursor cur = context.getContentResolver()
                .query(builder.build(),//uri,
                       EVENT_PROJECTION,
                       null,//selection,
                       null,//selectionArgs,
                       CalendarContract.Events.DTSTART + " asc");               //sortOrder

        if (checkCursor(cur)){
            try {
                do {
                    String title = cur.getString(PROJECTION_TITLE);

                    if(title != null){
                        group = checkGroupContent(groupList, title);
                        subject = checkSubjectContent(subjectList, title);
                        classType =  checkClassTypeContent(classTypeList, title);
                        if(group != null && subject != null && classType != null){
                            return new GSTHandler(group.getId(),subject.getId(),classType.getId(), title);
                        }

                    }
                }
                while (cur.moveToNext());
            } finally {
                cur.close();
            }
        }

        return gstHandler;
    }

    private static StudyClassType checkClassTypeContent(List<StudyClassType> itemList, String title) {
        if(title == null) return null;
        for(StudyClassType item:itemList){
            if(containsWord(title, item.getAbbr())) {
                return item;
            }
        }
        return null;
    }

    private static StudySubject checkSubjectContent(List<StudySubject> itemList, String title) {
        if(title == null) return null;
        for(StudySubject item:itemList){
            if(containsWord(title, item.getAbbr())) {
                return item;
            }
        }
        return null;
    }

    private static StudyGroup checkGroupContent(List<StudyGroup> itemList, String title) {
        if(title == null) return null;
        //Log.d("SJournal_Debug",title);
        for(StudyGroup item:itemList){
            //Log.d("SJournal_Debug",item.getCode().toLowerCase().toString());
            if(containsWord(title, item.getCode())) {
                //Log.d("SJournal_Debug","Selected: " + item.toString());
                return item;
            }
        }
        return null;
    }

    /**
     * Whether {@code text} contains {@code word} as a whole word, ignoring case. The word is
     * matched literally: group codes and abbreviations may contain regex characters (C++, ІТ-1(б)).
     */
    static boolean containsWord(String text, String word) {
        if (text == null || word == null || word.isEmpty()) return false;
        String lowerText = text.toLowerCase();
        String lowerWord = word.toLowerCase();
        int from = 0;
        int index;
        while ((index = lowerText.indexOf(lowerWord, from)) >= 0) {
            int end = index + lowerWord.length();
            boolean startsWord = index == 0 || !Character.isLetterOrDigit(lowerText.charAt(index - 1));
            boolean endsWord = end == lowerText.length() || !Character.isLetterOrDigit(lowerText.charAt(end));
            if (startsWord && endsWord) return true;
            from = index + 1;
        }
        return false;
    }

    public static boolean checkCursor(Cursor cur) {
        if (cur == null) return false;
        if (!cur.moveToFirst()) {
            cur.close();
            return false;
        }
        return true;
    }
}
