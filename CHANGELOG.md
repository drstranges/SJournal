# Changelog

All notable changes to SJournal are listed here, newest first.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [0.14.2] - 2026-12-28

Version code 40. Empty cells and absences no longer lower the average in new Rating columns.

### Changed
- A new column of the Rating has no "[ otherwise ] ⇒ 0": an empty cell, an absence or a note such
  as "5-" is not counted, where it was a 0 that lowered the average and the final grade, so that
  fives with one empty cell gave a 4. Add it with + where such a cell should be 0. The columns
  already made keep theirs; ✕ takes it off.

## [0.14.1] - 2026-12-26

Version code 39. A student is added to the group ticked, not to another one; two crashes fixed.

### Changed
- Help opens the new video lessons, a playlist in English, Russian or Ukrainian, instead of the
  video of 2014.

### Fixed
- The groups of a student: ticking a group could add the student to another one (since 0.14.0)
  when the alphabet's order differs from that of the characters' codes, e.g. "b-1" and "C-1".
- Crash on OK in the dialog that adds a group, a subject or a class type when the choice panel
  had closed behind it, e.g. by Back pressed right after Add.
- Crash on Delete or Update in a second menu of a student or a class that was already deleted: a
  quick double tap in the journal no longer opens two menus.

## [0.14.0] - 2026-12-23

Version code 38. Seven more languages, with the marks and absences usual there; lists in the
order of the phone's alphabet.

### Added
- Spanish, Portuguese (Brazilian), Polish, Turkish, Indonesian, Kazakh and Uzbek.
- In these languages the mark scale, the absence symbol, the class types and the ready scales of
  final grades start as is usual in the country, e.g. marks 1 to 6 and "nb" in Polish. Spanish
  has scales of its own for Chile, Colombia, Peru and Venezuela, Portuguese for Portugal. Someone
  who already uses the app keeps the scale and the symbol they had.
- The list import reads Windows-1250, Windows-1252 and Windows-1254 files, and starts with the
  encoding usual for the language.

### Fixed
- Students, groups, subjects and class types are listed by the alphabet of the phone's language:
  "Іваненко" was before "Андрієнко", "Çelik" after "Yılmaz". Students with the same last name are
  listed by the first name.
- Calendar sync on a phone in Turkish: "it-11" in an event is found for the group "IT-11".
- The date of a class with a four-digit year, as in Polish, Turkish or Brazilian Portuguese, no
  longer wraps in the column header: the year has two digits.

### Changed
- Plain English for the backup and restore messages.

## [0.13.0] - 2026-12-23

Version code 37. Final grades of a semester and a table of them for every semester; hiding
a student who left or joined late.

### Added
- Final grades. The Rating has a Final column: the grade of the semester, calculated from Avg
  (rounded), from Results or not at all, until it is set by hand with a tap. A tap on its
  header keeps the calculated grades, changes what they are calculated from, or deletes those
  set by hand.
- The Final grades table, opened from the list of class types or from ⋮, shows the grade of
  every semester and the columns you add with "+": typed by hand, a sum or a rounded average of
  other columns, or a grade by a scale. Ready sets: a year grade of the semesters you choose; a
  year grade, an exam and a final; a semester with an exam on 100 points (A to F); a semester
  with a credit. The last two count the semester in points and say so first. A calculated grade is
  in italic, one set by hand in bold. The table is exported to an image and to CSV; the Rating's
  CSV has the Final column.
- Database version 10 adds the final grades and their columns; older backups are upgraded when
  restored.
- Hide a student who left: "Hide from semester N" in a student's menu takes them off the list
  from the group's current semester on. The semesters before keep the student and their marks;
  marks from semester N on are kept but not shown or counted. ⋮ → Students → Hidden… lists the
  hidden students of the group, and a tap returns one. A hidden leader is no longer the
  group's leader.
- A student who joined late: "Hide before semester N" in a student's menu, from semester 2
  on, takes them off the list in the semesters before the current one. They are returned from
  ⋮ → Students → Hidden… too.
- Database version 9 adds the semesters a student left and joined in to their place in a
  group; older backups are upgraded when restored.

### Fixed
- Crash on OK in the style's name dialog when the style editor had closed behind it: the style
  is now saved. The same for the "Save the style changes?" and delete profile dialogs.
- Discard in "Save the style changes?" puts the journal back to the saved style even when the
  style editor had closed behind the question.

## [0.12.0] - 2026-12-09

Version code 36. Group leader, export to CSV, pasting a list of students, journal tabs,
kinds of absence and clearer rating rules. Needs Android 7.0 or newer.

### Added
- Group leader (староста): a tap on a student's name opens their menu, where "Make group
  leader ★" shows their name in bold with ★ after it in the journal and the rating, in place of the
  group's leader before; "Not the group leader" takes it off. A student taken out of the group
  or deleted is no longer its leader. The CSV export names the leader at the end of the first
  line. Database version 7 adds the leader to each group; older backups are upgraded when
  restored.
- Export to CSV (full version): ⋮ → Export → To CSV saves the journal shown for a spreadsheet.
  The first line is the group, subject, class type (or "Rating") and semester; then a row per
  student with the number, Student ID, last, first and middle name, then a column per class
  (its short title and date) with the marks as shown and the student's absences, and a last
  row with the absences of each class. The rating gives each column's points, then Results
  and Avg. Fields are separated by ";" and the file is UTF-8 with a BOM, so Excel shows
  Cyrillic names right. The free version offers the full version instead.
- Paste a list of students: ⋮ → Students → Import… (and "Import a list" on an empty journal)
  has Paste next to From a file. Rows copied from a spreadsheet keep their columns, and lines
  like "Potter Harry James" or "1. Potter Harry" from a document work too. The list can be
  edited before the import; students already in the group, or listed twice, are skipped.
  Notes 1–3 and Note come from the columns after the middle name, as any text: Notes 2 and 3
  used to keep digits only, from when they were phone numbers.
- "Save & next" in the new student dialog adds the student and clears the form for the next one.
- Journal tabs: a row of tabs under the Group / Subject / Class type bar, one for each group
  and subject with classes in the group's current semester, by group and then subject. A tap
  opens that journal with the class type of its latest class, so switching between journals
  takes one tap instead of three choices. The × at the end hides the row for good;
  ⋮ → Journal tabs shows it again.
- Rating rules end with "[ otherwise ] ⇒ 0": the points of a cell that no rule matched, an
  empty cell or an absence too. Tap it to change the points; take it off with its ✕ to leave
  such cells out, and the rule list offers it again.
- Rating in the class type panel, after the class types, once there is one: it opens the rating of
  the group and subject, and the class type button then reads "Rating". A class type there opens
  its marks again.
- A "?" in the rating column dialog explains columns, rules and averages, with an example of a
  100-point rating. The dialog also says that the first rule that matches gives the points.
- Rules can be taken off the rule picker with their ✕. A rule no column uses is deleted; one
  that columns use is only hidden, and they keep it. Making the same rule again shows it again.

- Student IDs can have letters, e.g. A-1024, and two students can have the same one. A
  student's ID is kept as it was, but changing it no longer touches their marks. The list
  import takes it from a first column with a digit, and Settings → Blank → Student IDs shows it
  after the name in the journal.
- Kinds of absence: Settings → Blank → Absence symbols takes several, separated by commas,
  e.g. "н, нп" for an excused absence; the first is a plain absence. The absence tile of the
  mark picker then opens a list to choose from. All of them count as absences, and rating rules
  can give them different points, e.g. [ = н ] ⇒ -2 and [ = нп ] ⇒ 0.

### Changed
- New class (the roll call) lets you choose the kind of absence. With several absence symbols
  in Settings, each tap on a student puts the next one, e.g. "a" → "ea" → present again; with
  one symbol a tap marks the absence, as before. The date is a button next to the title, so a
  class with its absentees can be added for another day. Absent students are tinted and show
  their symbol instead of the red and green rows, and a line above the buttons counts the
  absent and the present.
- The student dialog always shows the Student ID field; left empty, the student has none.
  Its switch and Settings → General → Student ID ("Enter Student ID manually") are gone: they
  chose between typing the ID and a generated one, and no ID is generated any more.
- Table style: Save saves to the current profile without asking for its name. "Save as…" makes
  a new profile, offering a free name like "My style 2". On Default, which stays as it is,
  Save asks for a new profile's name too.
- In the rating, an empty cell or an absence gets the "otherwise" points, or none when the
  column has no "otherwise": then it no longer lowers the average, so a 5 and an absence
  average 5, not 2.5. Text rules match them, e.g. [ = н ] ⇒ -2; a rule with a number doesn't.
- In the rating, a mark is matched by text rules with ≠ too: a 5 is not "н", so [ ≠ н ] ⇒ 1
  now gives it 1 point. Before, marks skipped text rules, and a column with only that rule
  gave a mark 0. Ratings with such a rule before the rules for marks change: with
  [ ≠ + ] ⇒ 0, [ = 5 ] ⇒ 10 a 5 gets 0, not 10. Add the rules for marks first.
- A rating cell with 0 points shows "0", not an empty cell, and counts in the average. The
  average is empty when a student has no cells with points.
- A rating column of absences without rules shows the number of absences but doesn't add it
  to the result: "Do not count in results" is ticked and locked until a rule is added.
- The app now needs Android 7.0 or newer (was 5.0). Older devices keep the version they have.
- A file to import is shown as text, can be edited, and is read again when another encoding is
  chosen. Each student takes one line in the list, with the reason if they are skipped. The
  last name is bold, the first name plain and the middle name grey italic, so it shows how a
  line was split.
- The Import dialog has a new look: outlined Paste and From a file buttons, a boxed text field,
  and Cancel and Import at the bottom, always on the screen however long the list.
- The short title of a class is optional, when it is edited too. Left empty, it is the start
  of the theme, e.g. "Quadratic…" for "Quadratic equations". With "Only short title" for the
  class headers, a class with no short title shows its date instead of nothing.
- Adding a group, subject or class type from its panel keeps the panel open and shows the new
  item there, instead of choosing it and moving to the next panel.

### Fixed
- Journal settings, such as the name format, show at once on coming back from Settings; the
  journal used to keep the old look until it was opened again.
- Editing a rating column of a class showed "Absences - all" with no class, and saving it
  unchanged turned it into a column of all absences, when the column had no class type saved
  or the class's type was changed later.
- The Semester item was missing from the menu after the app started, until the blank was
  switched to the rating and back.
- Crash when a student ID was not a whole number, e.g. `12.5`. The ID field takes digits only
  and asks for a whole number greater than 0.
- Editing a student rejected an ID written with leading zeros, e.g. `007` for 7, as already in use.
- Crash when the style editor was closed while its size dialog stayed open, then OK was pressed.
- The app could stop responding when a style was saved on a device with slow storage. The
  style is saved in the background, in one write.
- Crash when the mark dialog was opened again, e.g. after the app came back from the
  background, for a class or student that had been deleted. The dialog closes instead.

## [0.11.0] - 2026-12-06

Version code 35. Easier setup for new users, safer backups, and many fixes found in a code
review and on a phone.

### Added
- Journal setup for new users: until a group, subject and class type are chosen, the journal
  shows the steps with progress, plus "Restore a backup". A new journal offers to import or add
  students, or to add the first class.
- A "+" row under the students to add one, until the first class is added.
- Tap a cell to open what a long press opens: the mark dialog, or the student or class menu.
- A setting to open cells with a long press only (Settings → Blank): a tap then only shows a
  hint, so nothing is opened by accident.
- Calendar sync explains in Settings how event titles are matched, with an example. If access to
  the calendar is denied, a message says sync is off; if Android won't ask again, the app offers to
  open its system settings, and sync comes back on once the calendar is allowed there.
- Menu icons.
- The style editor asks to save changes when it closes.

### Changed
- Choice panels show what has classes this semester, with More for the rest.
- After a restore, the open journal stays; if the backup doesn't have it, the journal of the
  latest class opens (e.g. on a new phone).
- Shorter dialog titles, in a smaller size that wraps instead of being cut off.
- The class dialog's colour button is a swatch of the class's colours.
- Phones no longer get the "may not work properly" warning (smallest width 360dp).
- The Default style's class columns fit the "Result" and "Average" headers.
- Database and file work runs off the main thread, so journals load more smoothly.
- The journal is excluded from cloud Auto Backup.

### Fixed
- A backup is checked before it replaces the journal, and a failed restore puts the old journal
  back. Backups include the latest edits.
- Student import reads quoted CSV fields from Excel and LibreOffice (separators, quotes and line
  breaks inside a field), skips blank lines and trims fields.
- Crashes: going to the background with the mark dialog open; rotating while a journal loads;
  saving a mark after opening its cell; calendar sync with names like `C++`; an interrupted
  permission request; classes without a name from old databases; exporting a very large image.
- Rating rules: a text rule that didn't match stopped the rules after it from being tried.
- The "Last F." name format showed "Last First" for students without a middle name.
- Row numbers were cut to "…" when the marks were made bigger.
- The student dialog's buttons needed two taps.
- Adding a class type from the top bar started the setup over instead of opening its journal.
- Back: "press twice to close" lasts as long as its message, and predictive back works.
- Typos in the Ukrainian and Russian texts.

## [0.10.6] - 2026-10-18

Version code 33.

### Fixed
- A field of the student dialog no longer uses the email keyboard (Play Console flagged it as
  email collection).

## [0.10.5] - 2026-10-18

Version code 32.

### Changed
- Support for the latest Android versions (target SDK 37).
- Improved back navigation on Android 16.

### Fixed
- Layout on Android 15+: content is no longer hidden behind the top bar.

[Unreleased]: https://github.com/drstranges/SJournal/compare/v0.14.2...develop
[0.14.2]: https://github.com/drstranges/SJournal/releases/tag/v0.14.2
[0.14.1]: https://github.com/drstranges/SJournal/releases/tag/v0.14.1
[0.14.0]: https://github.com/drstranges/SJournal/releases/tag/v0.14.0
[0.13.0]: https://github.com/drstranges/SJournal/releases/tag/v0.13.0
[0.12.0]: https://github.com/drstranges/SJournal/releases/tag/v0.12.0
[0.11.0]: https://github.com/drstranges/SJournal/releases/tag/v0.11.0
[0.10.6]: https://github.com/drstranges/SJournal/compare/2baa42e...6979e10
[0.10.5]: https://github.com/drstranges/SJournal/compare/3462cfd...2baa42e
