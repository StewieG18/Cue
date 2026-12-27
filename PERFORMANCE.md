# Cue performance changes

## Where the app does less work

The Kotlin paths below are relative to [the main package](app/src/main/java/com/jhouanese/cue). The linked files contain the complete changes and imports. No dependency, permission, database migration or alarm registration change is required.

| File | What changed |
| --- | --- |
| [TaskWithCategory.kt](app/src/main/java/com/jhouanese/cue/data/local/TaskWithCategory.kt) | Added `TaskListItem` and `CategoryTaskCount` so lists can skip full notes and history. Task details still use the full task. |
| [TaskDao.kt](app/src/main/java/com/jhouanese/cue/data/local/TaskDao.kt) | Added `observeOpenItems`, `observeSearchItems`, `observeMonth` and `observeCategoryCounts`. Keep the Home query sorted by deadline with nulls last. The section lookup relies on that order. |
| [TaskRepository.kt](app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt) | Exposed the smaller results, used local month boundaries and skipped rewriting an unchanged task when only its reminders or subtasks change. |
| [HomeViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/HomeViewModel.kt) | `HomeItems.sections` uses binary search to locate two boundaries in a sorted list. The clock waits for the next deadline or local midnight. Snackbar notices have their own state. |
| [HomeScreen.kt](app/src/main/java/com/jhouanese/cue/ui/screens/HomeScreen.kt) and [TaskRow.kt](app/src/main/java/com/jhouanese/cue/ui/components/TaskRow.kt) | Separated headings from task rows for Compose reuse. Reused localized date formatting across rows, simplified the chip background and limited swipe background updates to changes in direction. |
| [TaskClock.kt](app/src/main/java/com/jhouanese/cue/ui/screens/TaskClock.kt) | Added lifecycle-aware clock updates for read-only and editable screens. Recheck on screen wake, date, time or time zone changes. |
| [AddTaskSheet.kt](app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskSheet.kt) and [AddTaskViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/AddTaskViewModel.kt) | Passed Home's categories directly, removed a duplicate Room subscription and cached quick-pick calculations and previews. |
| [TaskDetailsViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsViewModel.kt) and [TaskDetailsScreen.kt](app/src/main/java/com/jhouanese/cue/ui/screens/TaskDetailsScreen.kt) | Kept the draft in SavedStateHandle. The editor observes input separately so each keystroke can skip rebuilding the whole screen state. The reader updates the overdue label at the deadline. |
| [SearchViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/SearchViewModel.kt) and [SearchScreen.kt](app/src/main/java/com/jhouanese/cue/ui/screens/SearchScreen.kt) | Kept a live list while the query has text, filtered titles on a worker thread and stopped replacing results with a spinner after every character. Completed tasks and Unicode matching are included. |
| [CalendarViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/CalendarViewModel.kt) and [CalendarScreen.kt](app/src/main/java/com/jhouanese/cue/ui/screens/CalendarScreen.kt) | Grouped the displayed month's tasks once in the background and reused the groups when selecting a day. |
| [CategoriesViewModel.kt](app/src/main/java/com/jhouanese/cue/ui/screens/CategoriesViewModel.kt) | Used counts from SQLite instead of loading every task to count them. |
| [CueSettings.kt](app/src/main/java/com/jhouanese/cue/data/preferences/CueSettings.kt), [MainActivity.kt](app/src/main/java/com/jhouanese/cue/MainActivity.kt) and [Theme.kt](app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt) | Separated theme updates from reminder preferences and cached dynamic colors across unrelated changes. |
| [CueNavHost.kt](app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt) | Shortened screen fades and supplied time changes to Home and Calendar. |
| [app/build.gradle.kts](app/build.gradle.kts) and [app/proguard-rules.pro](app/proguard-rules.pro) | Enabled release code optimization and removal of unused resources. Preserved the serializable draft classes. Debug builds still include the database test menu. |
| [TaskListTest.kt](app/src/test/java/com/jhouanese/cue/ui/screens/TaskListTest.kt) | Added six tests for deadline grouping, midnight, a short daylight saving day, list work, clock timing and title matching. |

## What the measurements show

I ran the same inputs twice per debug build on the isolated Android emulator with Gradle idle. The test data included 4,000 temporary tasks with 1,024-character notes, 3,000 of them completed, plus five existing test records. Each run started with a cold launch. The table shows the mean change in the app process's user and system CPU ticks, read from `/proc/<pid>/stat` around each action.

| Action | Original | Updated | CPU reduction |
| --- | ---: | ---: | ---: |
| Three vertical swipes | 267 | 227.5 | 15% |
| Open details and return | 224 | 112.5 | 50% |
| Type a ten-character search | 525 | 168 | 68% |

These measure processor work. They do not predict how quickly a particular phone will respond. The shorter fades and removal of repeated loading indicators also reduced the number of drawn frames. In the debug comparison, Android classified a larger percentage of the remaining frames as late during navigation and search. For scrolling, the 95th-percentile frame time went from 57 ms in both original runs to 53 and 48 ms. This comparison preceded the last change to reuse categories in Add Task and move the clock receiver registration off the UI thread.

In a separate run of the optimized APK on the same emulator, the 95th-percentile frame times were 28 ms for scrolling, 150 ms for details and 36 ms for search. There were still noticeable delays in navigation. A phone test is needed to assess actual smoothness on your device.

## Checks after installing

- [ ] Add a task with a reminder, then open it and check its saved deadline.
- [ ] Edit the title. Try both discarding it and saving it.
- [ ] Swipe in each direction and tap Undo after each swipe.
- [ ] Search for a completed task and open it.
- [ ] Pick multiple days in Calendar, then change months.
- [ ] Switch themes and confirm the reminder settings are still visible.

To rerun the build checks from the project folder in PowerShell, use

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```
