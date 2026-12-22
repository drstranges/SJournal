# Emulator tests

End-to-end tests of the app on an emulator or a phone, to run before each release. They use the
app as a teacher does: real taps on the action bar and its overflow menu, the choice panels, the
journal's cells and the dialogs; the device is really turned; the app's background work runs on
its own thread, as in the release. The unit tests (`src/test`, Robolectric) check the details;
these check that it all works together on Android itself.

## Running

Start an emulator (or connect a phone), then:

```
./gradlew preReleaseCheck
```

This runs the unit tests and lint, then the emulator tests of the free and the pro version.
With the release signing key in place it tests the **release build**, minified by R8 as it is
uploaded, which is where release-only crashes (a class R8 removed or renamed) show up; without
the key it tests the debug build.

Other ways to run them:

```
./gradlew connectedProDebugAndroidTest                             # pro, debug build
./gradlew connectedFreeReleaseAndroidTest -PtestBuildType=release  # free, release build
./gradlew connectedProDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class=com.drprog.sjournal.e2e.MarksTest
```

Or from Android Studio: run a test class or the `e2e` package.

Reports: `app/build/reports/androidTests/connected/`.

Each test runs in a process of its own with the app's data cleared (the Test Orchestrator), so
it starts as a fresh install. A test takes a few seconds; both versions take a few minutes.
Run them on a phone-size and a tablet-size screen when the layouts change: the mark dialog
has tabs on a phone, the settings have two panes on a tablet.

## What they cover

| Test | |
|---|---|
| `FirstJournalTest` | A fresh install, through the setup checklist, to the first mark; it is there the next day |
| `MarksTest` | Marks, absences, kinds of absence, notes, marks off the scale; taken back; turning the device; closing the app |
| `ClassesTest` | Classes added, renamed, deleted after asking; the roll call, also across turning the device |
| `StudentsTest` | Students added, fixed, made group leader, deleted with their marks; a list imported from a file |
| `RatingTest` | Rating columns add up the marks; the rating tile; back to the marks |
| `FinalGradesTest` | The semester's grade in the rating, set by hand and calculated again; the final grades table with the year, exam and final of a school and the exam, total and grade by a scale of a university |
| `SemesterTest` | The next semester starts empty, the past one stays |
| `SampleJournalsTest` | A year of journals (the sample DB: 4 groups, 137 students, ~18,000 marks): every group's journals open, scroll, turn |
| `BackupRestoreTest` | Backup and restore, a restore on a fresh install, a file that is not a backup |
| `ExportTest` (pro) | The journal, the rating and the final grades as a picture; CSV for a spreadsheet |
| `FreeVersionTest` (free) | Export offers the pro version |
| `AppMenuTest` | Every page of the settings; a setting changes the journal; help; about |
| `CalendarSyncTest` | Android's own permission dialog: access allowed, access denied |
| `StyleEditorTest` | The style editor opens, turns and closes |

The system's file pickers are answered with files of the test (Espresso-Intents); the backup,
restore, import and export then read and write them as they do the file a teacher picks.

## Writing tests

`Teacher` drives the app (`menu(R.id.menu_student, R.id.menu_student_add)`, `tapCell(...)`,
`giveMark(5)`, `rotate()`, `relaunch()`) and reads the journal (`mark("Adams", "L1")`,
`studentNames()`); `Given` puts data in before the app starts. Look for texts with
`teacher.string(R.string...)`: the device may be in any language.

A test of the release build can only reach the app's classes that `proguard-e2e-rules.pro`
keeps. These rules are added to the release only while its emulator tests run; Gradle refuses
to build a bundle to upload in the same run.
