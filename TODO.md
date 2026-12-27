# SJournal TODO

Open items by priority, then the items that are done. Item numbers stay the same when an item
moves. Sources: the code review of 2026-12-04 (1.x–4.x), user requests (5.x),
Google Play reviews up to 2026-12-06 (7.x), and new languages (8.x). Code paths are relative to
`app/src/main/java/com/drprog/sjournal/`.

Priorities:
- **P1**: next release. What causes the 1★ reviews, or cheap.
- **P2**: soon. Repeated requests from teachers.
- **P3**: later.

## P1

None open.

## P2

- [ ] 8.2 Decimal marks, e.g. 7.5 (Brazil, Mexico, Spain), 4.5 (Poland) or 6.3 (Chile, Colombia).
      A mark is a whole number (`Marks.Mark` is an integer, the picker and the scale setting take
      digits only), and so are the points of a rule, the sums and the final grade. Needs a DB
      version. A mark typed as a symbol ("7.5") shows but isn't counted.
- [ ] 8.3 Students with one name, common in Indonesia: the first name is required in the student
      dialog, and the list import skips a line without one.
- [ ] 6.2 Pro as an in-app purchase in the free app, instead of installing the separate pro app:
      a one-time product (Google Play Billing) that unlocks the paid functions, now the export
      to a picture and to CSV. The free build checks only `BuildConfig.IS_VERSION_FREE`
      (`utils/RunUtils.showMessageIfFree`); it should check the purchase too, and
      `dialogs/VersionRestrictionDialog.java` should offer to buy it, or restore it, rather than
      link to the pro app. Don't forget promo codes: a purchase made with one has no order ID
      (`Purchase.getOrderId()`), so it must not be required or used as a key; go by the purchase
      token. A code can also be redeemed in the Play Store, outside the app, so check the
      purchases when the app is resumed. To decide: what those who bought the pro app get, and
      whether that app stays on sale.

## P3

- [ ] 5.14 Absences that don't count: every absence symbol (e.g. "н", "нп") counts in the
      absences of a class and in the rating. Let a symbol be marked as not counted in Settings,
      e.g. with a suffix: "н, нп-" where "нп" is an excused absence left out of the counts.
- [ ] 5.8 Read a cell's full text, e.g. an essay topic, when it doesn't fit: show it on tap, or
      allow a different table style per class type.
- [ ] 5.12 A variant or team number per student, and sorting the list by it, e.g. to split a
      group into teams of 2–3 for lab work.
- [ ] 7.9 Points instead of, or as well as, marks, with totals.
- [ ] 7.10 Weights for mark types.
- [ ] 7.11 Coloured marks. Check first what styles and rating rules already allow.
- [ ] 7.13 School "classes" as well as university "groups" in names and labels.
- [ ] 7.16 Automatic width of the name column, also when the table style changes (also asked
      by users directly).

## Not sure

Not decided whether to do these.

- [ ] 5.2 Automatic backups. Name backup files from the date and time instead of asking for a
      name, which can't reuse an existing one anyway.
- [ ] 7.6 Homework for a class, tied to its date (also asked by users directly): a column next to
      the class or a line in its header. A class already has a Note field
      (`dialogs/ClassAUDDialog.java`); consider labelling and showing it as homework instead of
      adding a new field.
- [ ] 7.7 Editable quick-entry symbols, so users can add marks like 3+, 3-, 5/4.
- [ ] 4.6 Accessibility: journal cells have no content descriptions. (Since 0.11.0 a tap opens a
      cell, so editing is no longer long-press only.)
- [ ] 5.5 Show the student's number in the group list in the student dialog, so after a pause
      it's clear which student was entered last.
- [ ] 5.10 Group details: group code, year of study, form of study (full-time, part-time,
      evening), degree level (bachelor, master, specialist, postgraduate).
- [ ] 5.11 Journal modes, each changing what a tap does: giving marks, marking absences,
      essay topics, and so on.
- [ ] 7.12 Statistics for a semester and a year across subjects.
- [ ] 7.14 Timetable with lesson times; create classes from it instead of one by one.
- [ ] 7.15 See which classes were on a given day.
- [ ] 7.17 Better layout on phones in portrait.

## To check

Probably done already; check and close.

- [ ] 7.23 Calendar sync on Samsung: sync was reworked in 0.11.0. It reads events from every
      calendar on the device (`CalendarContract.Instances`, no account filter), so a Samsung
      calendar should work too; not tried on a Samsung device yet.
- [ ] 7.18 Opaque app icon; the transparent one is hard to see on some wallpapers.

## Not planned

- Students or parents see their marks: needs a server and accounts.
- PC or web version, iPhone version.
- More mark systems and appearance settings: too vague.
- Smaller app size.
- Update of the pro app: undecided.

## Done

### 1. Data loss and crashes

- [x] 1.1 Restoring a backup can destroy the journal (`db/SQLiteBackupHelper.java`, `utils/IOFiles.java`).
      The live DB is deleted before the new copy is written; a failed safety copy (`null`) makes the
      rollback crash; only `IOException` is caught, so a bad DB stays installed and the app crashes on
      every launch; the validated temp copy is not the file that gets installed; validation only checks
      table names (no `quick_check`, no `user_version` check).
- [x] 1.2 Crash when the app goes to the background with the mark dialog open: `BlankTagHandler` is
      `Serializable` but holds a `TextView`, and is put into the dialog arguments (`dialogs/MarkAUDDialog.java`).
- [x] 1.3 The DB is force-closed in `MainActivity.onCreate/onDestroy` while `BlankLoader` may still be
      querying on a background thread ("attempt to re-open an already-closed object" on rotation).
- [x] 1.4 Calendar sync crashes on group/subject names with regex characters (`C++`, `IT-1(`) and on a
      null abbreviation (`utils/CalendarSyncUtils.java`).
- [x] 1.5 `onRequestPermissionsResult` reads `grantResults[0]` without a length check (`blank/BlankFragment.java`).
- [x] 1.6 Export can miss recent edits still in the SQLite WAL file; `close()` is deferred while the DB is frozen.

### 2. Stability and responsiveness

- [x] 2.1 Main-thread work: backup/restore file copies, calendar sync in every `onResume`, PNG export
      (full-table bitmap, OOM risk), deprecated `AsyncTask` / `Loader`. All DB work now runs on one
      background thread (`utils/BackgroundTasks`). Left on the main thread on purpose: drawing the blank
      (views must be built there) and the single indexed count query in `refreshMark` after a mark edit.
- [x] 2.2 `BlankLoader` builds `TextView`s off the main thread with the Activity context and keeps them
      across rotation (Activity leak). Load data only, build views in `onLoadFinished`.
- [x] 2.3 `ImportDialog` import: freeze is not released on error (no try/finally); one transaction per
      student instead of one for the whole import.
- [x] 2.4 `SQLiteJournalHelper.frozeList` is a plain `ArrayList` mutated from several threads.
- [x] 2.5 State lost on rotation: `isBlankSummary`, `exportKey`, `exportFileUri` are not saved.
- [x] 2.6 Back handling: always-enabled `OnBackInvokedCallback` disables predictive back;
      `backPressCount` never resets.

### 3. Data and privacy

- [x] 3.1 Auto Backup has no exclusions (student personal data goes to cloud backup);
      `SJournalDB-backup<ts>.dbk` files are never pruned (can exceed the 25 MB quota);
      `SJournalDB-tmp.db` is never deleted.
- [x] 3.2 `onUpgrade` handles only 2→3 (versions 0/1 silently marked as 3); migration SQL is built from
      string resources (an apostrophe in a translation breaks it) — use `execSQL(sql, bindArgs)`.
      Pre-migration snapshot is skipped if the target file exists.
- [x] 3.3 A class with a `NULL` abbreviation (possible in DBs migrated from v2) crashes the journal view
      (`blank/Blank.java` `drawClassViews`: `str.isEmpty()` on `null`).
- [x] 3.4 Cursors are not closed on exceptions (`db/utils/SQLBaseTable.java`, `utils/CalendarSyncUtils.java`).

### 4. Project health

- [x] 4.1 Tests: backup/restore/import, DB upgrade 2→3, `JournalImporter` parsing.
- [x] 4.3 `app/build.gradle`: fails to configure without `secret/key.secret`; remove commented-out
      flavors and dead dependency; consider Kotlin DSL + version catalog. `gradlew` is not executable.
- [x] 4.4 Cleanup: `PrefsActivity.isValidFragment` returns `true`; move `DebugUtils` to `src/debug/`
      (it was all commented out, so it was deleted); hard-coded `"NaN"`; tracked `SJournal.iml`.
- [x] 4.5 Split `BlankFragment` (~1100 lines) and `Blank` (~970 lines); goes with 2.2.
      Now `BlankFragment` (600) with `BlankDialogs`, `BlankCellClicks`, `BlankExport`,
      `BlankSelection`; `Blank` (380) with `ClassColumns`, `SummaryColumns`, `StudentNameFormat`.
- [x] 4.7 `lintFreeDebug` fails with 80 errors, all false positives: `NewApi` in `App.java` (the insets
      callback is registered only on API 35+, add `@RequiresApi`) and `Range` on `getColumnIndex`
      (use `getColumnIndexOrThrow`). Fix them so lint can run in CI.

### 5. User feature requests

- [x] 5.1 Quick entry of a group's students, "add next student" button (also asked in Play
      reviews). The "+" row stays under the students after the first one is added.
- [x] 5.9 Saving a style asked for the profile name every time. Save now saves to the current
      profile; "Save as…" asks for a new name, and so does Save on Default
      (`blank/BlankStyleFragment.java`).
- [x] 5.3 Letters in Student IDs (also asked in Play reviews). The Student ID in the student
      dialog is any text now, e.g. `A-1024`, and doesn't have to be unique; the key that marks
      and groups refer to is the app's own and isn't shown. DB version 6 adds
      `Students.Number` and copies each student's old ID into it. The list import takes it
      from a first column with a digit; Settings → Blank → Student IDs shows it after the name
      in the journal.
- [x] 5.4 Kinds of absence: Settings → Blank → Absence symbols takes several, separated by
      commas, e.g. "н, нп" for an excused absence. With more than one, the absence tile of the
      mark picker opens a list of them. A plain absence (the first) is stored without a symbol;
      the others keep theirs. All count as absences; rating text rules tell them apart
      (`preferences/AbsenceSymbols.java`).
- [x] 5.15 Hide a student who left from the current semester on instead of deleting them
      (`GroupManagement.LeftSemester`, DB version 8): "Hide from semester N" in a student's menu
      in the journal. The semesters before keep the student and their marks; from semester N on
      they are not listed, and their marks there are kept but not shown or counted. ⋮ →
      Students → Hidden…, always in the menu (disabled with no group chosen), lists the hidden
      of the group; a tap returns one, after a confirmation. A hidden leader is no longer the
      leader. A student who joined late is 5.17.
- [x] 5.17 A student who joined late is not listed in the semesters before
      (`GroupManagement.JoinedSemester`, DB version 9, checked with `LeftSemester` in
      `TableGroupManagement.listedIn`): "Hide before semester N" in a student's menu in the
      journal, from semester 2 on. Marks they have before are kept but not shown or counted.
      ⋮ → Students → Hidden… lists them too ("before semester N"); a tap returns one to every
      semester.
- [x] 5.7 The class short title is optional: typing one for every class topic was tedious (also
      asked in Play reviews), and it was required when a class was edited. Left empty, it is the
      start of the theme (`db/entity/StudyClass.shortTitle`); "Only short title" headers show
      the date for a class without one.
- [x] 5.6 Group leader (староста), one per group (`Groups.LeaderId`, DB version 7): set in a
      student's menu in the journal, shown in bold with ★ after the name (`blank/StudentNameFormat.java`)
      and named in the first line of the CSV export. A deputy, or a leader per semester, can
      come with 5.15.
- [x] 5.13 Student names start with a capital letter: the name fields use `textCapWords`
      (`res/layout/dialog_student.xml`).
- [x] 5.16 Roll call: choose the kind of absence. With several absence symbols each tap on a
      student puts the next one, e.g. "н" → "нп" → present again (`AbsenceSymbols.after`). The
      dialog is titled "New class" with the date as a button, so a class with its absentees can
      be added for another day, and counts the absent and the present
      (`dialogs/AddClassWithAbsentDialog.java`).

### 6. Features

- [x] 6.1 CSV export of a journal (pro): ⋮ → Export → To CSV saves the marks or the rating
      shown, a row per student, ";"-separated UTF-8 with a BOM (`blank/JournalCsv.java`). The
      free version offers the pro version instead.

### 7. Google Play reviews

- [x] 7.1 In-app help. About half of the 2025–26 reviews say the app can't be figured out. The Help
      menu item showed one annotated 2014 screenshot (long clicks, old toolbar); it now shows
      "How it works" in six steps, from opening a journal to averages and backups, with a link
      to the videos (`dialogs/HelpDialog.java`).
- [x] 7.2 List of journals. Users got stuck at "Choose a journal" and didn't know how. A row of
      tabs under the choice bar lists the journals with classes this semester, one per group and
      subject (the class type of its latest class opens), to switch with one tap; it can be
      hidden, and ⋮ → Journal tabs shows it again (`blank/JournalTabs.java`).
- [x] 7.3 Make the averages easy to find (asked for since 2013). The class type panel has a
      Rating tile after the class types, and the button then reads "Rating"; ⋮ → Rating too.
- [x] 7.4 Empty cells and absences ("Н") lowered the average, e.g. 5 and Н gave 2.5 (reported
      since 2015). A rating cell now has points or none, and the average counts only cells with
      points. "Otherwise ⇒ 0", the last rule, is for any cell no rule matched, empty cells and
      absences too (only text rules match those, e.g. "= Н"); a new column doesn't have it, so
      such cells are left out, until it is added with + (up to 0.14.1 every new column had
      it). A column of absences without rules isn't counted. The column dialog has a "?" with
      an example (`db/entity/SummaryEntry.java`, `dialogs/SumEntryAUDDialog.java`).
- [x] 7.5 Final grades. The Rating has a Final column, the grade of the semester: calculated
      from Avg (rounded) or Results until set by hand. The Final grades table (class type panel
      or ⋮) shows every semester and the columns added with "+": by hand, a sum, an average or a
      grade by a scale; ready sets for a year grade, an exam and a credit
      (`blank/FinalGrades.java`, `blank/FinalTableColumns.java`, `blank/FinalDialogs.java`).
- [x] 7.8 Video lessons for the current interface: an intro and six topics in English, Russian and
      Ukrainian, a YouTube playlist for each language. Help opens the one of the app's language
      (`help_video_url`), and the 2014 video, linked in Play replies, links to the Russian one.
- [x] 7.19 The average shows one decimal (`%.1f`, `blank/SummaryColumns.java`).
- [x] 7.20 Choice lists show the groups, subjects and class types with classes this semester
      first, then the rest (`ChoicePanelsTest`).
- [x] 7.21 Attendance: absences ("н", or "a" in English; the symbol is a setting), roll call
      adds today's class with the absentees.
- [x] 7.22 A student without a middle name is added; an empty middle name is stored as none
      (`StudentsUseCaseTest.middleName_mayBeLeftOut_butNotStartWithASpace`).

### 8. Languages

- [x] 8.1 Spanish, Portuguese, Polish, Turkish, Indonesian, Kazakh and Uzbek, with the mark scale,
      absence symbol, class types and final grade scales of the country
      (`preferences/RegionalDefaults.java` keeps the old ones for those who had the app before).
