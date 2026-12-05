package com.drprog.sjournal.testutil;

import android.database.sqlite.SQLiteDatabase;

import java.io.File;

/**
 * Builds a journal DB in the v2 ("first beta") format.
 * <p>
 * No v2 DB or its source is left, so the schema is reconstructed from the columns that
 * {@code SQLiteJournalHelper.migrateFromFirstBeta} reads.
 */
public final class V2Db {

    public static final int GROUPS = 2;
    public static final int STUDENTS = 5;
    public static final int GROUP_MEMBERS = 6;
    public static final int SUBJECTS = 2;
    public static final int CLASSES = 4;
    public static final int MARKS = 3;
    public static final int SYMBOLS = 1;
    public static final int ABSENCES = 2;

    private V2Db() {
    }

    public static void create(File file, int version) {
        file.getParentFile().mkdirs();
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            createSchema(db);
            fill(db);
            db.setVersion(version);
        }
    }

    private static void createSchema(SQLiteDatabase db) {
        db.execSQL("create table Profiles (_id integer primary key, Name text)");
        db.execSQL("create table Subjects (_id integer primary key, Abbr text, Subject text)");
        db.execSQL("create table sGroups (_id integer primary key, sGroup text)");
        db.execSQL("create table Students (_id integer primary key, LastName text,"
                           + " FirstName text, MiddleName text)");
        db.execSQL("create table GroupMembers (_id integer primary key, GroupID integer,"
                           + " StudentID integer)");
        db.execSQL("create table Classes (_id integer primary key, SubjectID integer,"
                           + " GroupID integer, Type integer, DATE text, Title text, Abbr text,"
                           + " RowColor integer, Note text)");
        db.execSQL("create table Marks (_id integer primary key, StudentID integer,"
                           + " ClassID integer, Mark integer, Note text)");
        db.execSQL("create table Symbols (_id integer primary key, StudentID integer,"
                           + " ClassID integer, Symbol text, Note text)");
        db.execSQL("create table Absent (_id integer primary key, StudentID integer,"
                           + " ClassID integer, Note text)");
        db.execSQL("create trigger tr_sGroups after delete on sGroups begin"
                           + " delete from GroupMembers where GroupID = old._id; end");
    }

    private static void fill(SQLiteDatabase db) {
        db.execSQL("insert into Subjects values (1, 'ВМ', 'Вища математика'),"
                           + " (2, 'C++', 'Програмування C++')");
        db.execSQL("insert into sGroups values (1, 'КН-21'), (2, 'ІТ-1(')");
        db.execSQL("insert into Students values (1, 'Шевченко', 'Тарас', 'Григорович'),"
                           + " (2, 'Дем''яненко', 'Олена', null), (3, 'O''Brien', 'Sean', null),"
                           + " (4, 'Коваль', 'Ірина', 'Петрівна'), (5, 'Бондар', 'Петро', null)");
        db.execSQL("insert into GroupMembers (GroupID, StudentID) values"
                           + " (1, 1), (1, 2), (1, 3), (2, 3), (2, 4), (2, 5)");
        // Type: 0 - lesson, 1 - practice, 2 - lab. RowColor 0 means no color.
        db.execSQL("insert into Classes values"
                           + " (1, 1, 1, 0, '05.09.2014', 'Множини', 'Л1', 0, null),"
                           + " (2, 1, 1, 1, '12.09.2014', null, null, -16711936, 'Нотатка'),"
                           + " (3, 2, 2, 2, '01.10.2014', 'Вказівники', '', 0, null),"
                           + " (4, 2, 2, 0, '15.10.2014', null, null, null, null)");
        db.execSQL("insert into Marks (StudentID, ClassID, Mark, Note) values"
                           + " (1, 1, 5, null), (2, 2, 4, 'перескладання'), (3, 3, 3, null)");
        db.execSQL("insert into Symbols (StudentID, ClassID, Symbol, Note) values (4, 3, '+', null)");
        db.execSQL("insert into Absent (StudentID, ClassID, Note) values (2, 1, 'хворіє'), (5, 4, null)");
    }
}
