# SJournal TODO

Findings from the code review of 2026-12-04. Paths are relative to
`app/src/main/java/com/drprog/sjournal/`.

## 1. Data loss and crashes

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

## 2. Stability and responsiveness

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

## 3. Data and privacy

- [x] 3.1 Auto Backup has no exclusions (student personal data goes to cloud backup);
      `SJournalDB-backup<ts>.dbk` files are never pruned (can exceed the 25 MB quota);
      `SJournalDB-tmp.db` is never deleted.
- [x] 3.2 `onUpgrade` handles only 2→3 (versions 0/1 silently marked as 3); migration SQL is built from
      string resources (an apostrophe in a translation breaks it) — use `execSQL(sql, bindArgs)`.
      Pre-migration snapshot is skipped if the target file exists.
- [x] 3.3 A class with a `NULL` abbreviation (possible in DBs migrated from v2) crashes the journal view
      (`blank/Blank.java` `drawClassViews`: `str.isEmpty()` on `null`).
- [x] 3.4 Cursors are not closed on exceptions (`db/utils/SQLBaseTable.java`, `utils/CalendarSyncUtils.java`).

## 4. Project health

- [x] 4.1 Tests: backup/restore/import, DB upgrade 2→3, `JournalImporter` parsing.
- [ ] 4.2 Move secrets (keystores, `private_key.pepk`, `key.secret`, service-account JSON) out of the
      project folder; revoke the service-account key if unused.
- [x] 4.3 `app/build.gradle`: fails to configure without `secret/key.secret`; remove commented-out
      flavors and dead dependency; consider Kotlin DSL + version catalog. `gradlew` is not executable.
- [x] 4.4 Cleanup: `PrefsActivity.isValidFragment` returns `true`; move `DebugUtils` to `src/debug/`
      (it was all commented out, so it was deleted); hard-coded `"NaN"`; tracked `SJournal.iml`.
- [x] 4.5 Split `BlankFragment` (~1100 lines) and `Blank` (~970 lines); goes with 2.2.
      Now `BlankFragment` (600) with `BlankDialogs`, `BlankCellClicks`, `BlankExport`,
      `BlankSelection`; `Blank` (380) with `ClassColumns`, `SummaryColumns`, `StudentNameFormat`.
- [ ] 4.6 Accessibility: journal cells have no content descriptions; editing is long-press only.
- [x] 4.7 `lintFreeDebug` fails with 80 errors, all false positives: `NewApi` in `App.java` (the insets
      callback is registered only on API 35+, add `@RequiresApi`) and `Range` on `getColumnIndex`
      (use `getColumnIndexOrThrow`). Fix them so lint can run in CI.

## 5. User feature requests (see `Documents/todo_SJournal.txt`)

- [ ] 5.1 Quick bulk entry of a group's students, "add next student" button (#1, #6, #10).
- [ ] 5.2 Automatic backups with date-stamped file names (#11).
- [ ] 5.3 Letters in student ID numbers (#7). The ID typed in the student dialog is the
      `students` primary key that marks and group membership refer to, so it can't become text.
      Add an optional text "Student number" column instead (e.g. `A-1024`): DB upgrade, student
      dialog, CSV import, and where names are shown. Keep the integer key internal and consider
      hiding the ID switch. Since `d595795` the ID field takes whole numbers only.
- [ ] 5.4 Absence reasons besides "absent" (#14).

## 6. Features

- [ ] 6.1 CSV export of a journal (classes, marks, absences) and of its summary, to open in a
      spreadsheet. Export now saves only a PNG image (pro). An unfinished CSV stub, never offered in
      the UI, was removed in `4ef6d71`; its commented-out draft is in git history
      (`blank/ExportUtils.java`).
