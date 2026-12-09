# Added to the release only when the emulator tests run against it (-PtestBuildType=release),
# never to the bundle that is uploaded. The tests drive the app through its screens, but also
# set up data and read the journal's cells through these classes, which R8 would otherwise
# rename, inline or remove. Everything else is minified as in the release.

# The test APK leaves out the Kotlin stdlib the app's classpath has, and R8 drops it from the app
-keep class kotlin.** { *; }

-keep class com.drprog.sjournal.utils.BackgroundTasks { *; }
-keep class com.drprog.sjournal.blank.BlankTagHandler { *; }
-keep class com.drprog.sjournal.blank.BlankTagHandler$CeilType { *; }
-keep class com.drprog.sjournal.db.** { *; }
-keep class com.drprog.sjournal.preferences.PrefsManager { *; }
-keep class com.drprog.sjournal.BuildConfig { *; }
# The view ids and strings the tests look for
-keep class com.drprog.sjournal.R$* { *; }
