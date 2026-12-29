<p align="center">
  <img src="docs/cue.svg" alt="Cue logo" width="88" height="88">
</p>

<h1 align="center">Cue</h1>

<p align="center">
  An offline Android task planner for deadlines, checklists, and reminders.
</p>

<p align="center">
  <a href="https://github.com/StewieG18/Cue/releases/latest/download/Cue.apk"><strong>Download Cue for Android</strong></a> ·
  <a href="https://github.com/StewieG18/Cue/releases/latest">Release notes and checksum</a>
</p>

<p align="center">
  <a href="#getting-started">Getting started</a> ·
  <a href="#using-cue">Using Cue</a> ·
  <a href="#reminders">Reminders</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#testing">Testing</a>
</p>

Cue groups open tasks by urgency so you can see what slipped past its deadline, what needs attention today, and what can wait. Each category has its own default time. For example, choosing **Tomorrow** sets a school assignment for 11:59 PM and a meeting for 9:00 AM.

Attach a [reference image](#attach-a-reference-image) to keep a whiteboard photo, assignment screenshot or receipt with its task. Tap the thumbnail to zoom in.

Cue runs on Android 8.0 and newer. Tasks and settings stay on the device. You can use the app without an account or internet connection.

Long-press the Android home screen and choose **Widgets → Cue**. You can add either widget or keep both.

- **Today** shows overdue tasks and deadlines for the current day.
- **All tasks** lists every open task, including future tasks and tasks without deadlines. Scroll inside the widget. For more than 24 tasks, use the arrows at the bottom to switch pages.

Tap a circle to complete a task, a title to see its details, or **+** to add one. Both widgets follow Cue’s Light, Dark or System setting. See the [widget guide](TODAY-WIDGET.md) for setup and testing.

| Home | Task details | Calendar |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" alt="School tasks grouped into Overdue, Today, and Upcoming" width="245"> | <img src="docs/screenshots/details.png" alt="A field report with a deadline, notes, and two of three subtasks checked" width="245"> | <img src="docs/screenshots/calendar.png" alt="December calendar with two tasks on the selected day" width="245"> |

## Getting started

### Install on a phone

1. Open the [latest GitHub release](https://github.com/StewieG18/Cue/releases/latest) on Android 8.0 or newer and download **Cue.apk** under **Assets**. The APK includes both widgets.
2. Open the file. If Android asks, allow that browser or file manager to install apps from this source, then tap **Install**. You can turn the permission off again afterward.
3. Open Cue, tap **+** to create a task and visit **Reminders** to configure alerts.

**Upgrading from a development build?** The first public release uses a new signing certificate. Android cannot install it over the earlier test APKs. Cue stores tasks locally and has no export feature. Keep the test app installed until you have copied any tasks you need to keep. Uninstalling it deletes its data.

For updates between public releases, install the newer signed APK over the current one. The [release guide](RELEASING.md) explains how to verify a download.

### Prerequisites

| Component | Project configuration |
| --- | --- |
| Android Studio | A version that supports Android Gradle Plugin 9.5.3 |
| Gradle JVM | JDK 25, as specified in [the daemon configuration](gradle/gradle-daemon-jvm.properties) |
| Android SDK | Platform 37.2 and Build Tools 36.0.0 |
| Run target | Android phone or emulator with API 26 or higher |
| Build system | Gradle 9.6.0 via the included wrapper |
| Application | `com.jhouanese.cue` · version `1.2.0` · target SDK 37 |

The Gradle daemon uses JDK 25. The app's [Java compilation settings](app/build.gradle.kts) target Java 17.

### Run in Android Studio

1. Clone the repository.

   ```sh
   git clone https://github.com/StewieG18/Cue.git
   cd Cue
   ```

2. Choose **File → Open** and select the folder containing `settings.gradle.kts`.
3. In **Tools → SDK Manager**, enable **Show Package Details** to find platform **37.2**. Install the platform, Build Tools, and Platform-Tools.
4. Select JDK 25 as the Gradle JDK and let Gradle sync. The first sync downloads the wrapper distribution and dependencies.
5. Choose an emulator in **Device Manager** or connect a phone with USB debugging enabled. Select the **app** configuration and press **Run**.

On first launch, Cue creates the **General**, **School**, and **Meeting** categories. Tap **+** to add a task. To explore with sample data in a debug build, open **⋮ → Database check → Add deadline examples**, then tap **Open Cue Home**.

### Build from a terminal

Run the wrapper from the repository root. For a terminal-only setup, set `JAVA_HOME` to the JDK directory and `ANDROID_HOME` to the Android SDK directory. Android Studio can also record your SDK path in the ignored `local.properties` file.

| Goal | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Assemble a debug APK | `.\gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` |
| Install on a connected device | `.\gradlew.bat :app:installDebug` | `./gradlew :app:installDebug` |
| Run unit tests and lint | `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug` | `./gradlew :app:testDebugUnitTest :app:lintDebug` |
| Assemble an optimized APK | `.\gradlew.bat :app:assembleRelease` | `./gradlew :app:assembleRelease` |

The installable debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. The release build enables R8 and resource shrinking. It produces an unsigned APK at `app/build/outputs/apk/release/app-release-unsigned.apk`. Use **Build → Generate Signed App Bundle or APK** in Android Studio with your own signing key for distribution. Keep keystores and signing passwords outside version control.

## Using Cue

### Create and manage a task

1. Tap **+**, enter a title, and choose a category. Cue remembers the last one you used.
2. Choose a deadline or **No deadline**. Review the resolved date and time, select reminders, and set a priority.
3. Tap **Save task**. Undated tasks appear at the end of **Upcoming**.
4. Tap a task to read its details. Check off subtasks directly in this view to save them immediately.
5. Tap the pencil to edit the title, notes, category, priority, deadline, completion status, subtasks, or reminders. **Save** applies the draft. Cancel or Back asks before discarding unsaved changes.

| Action | Result |
| --- | --- |
| Tap the checkbox or swipe right on Home | Complete the task. Tap **Undo** to restore it. |
| Swipe left on Home | Delete the task. **Undo** restores its subtasks and reminders too. |
| Tap the trash icon in Task details | Review a confirmation dialog before deleting. |
| Tap a category chip | Filter the open tasks on Home. **All** clears the filter. |
| Tap the calendar | Pick a date to see its tasks. Dots include completed tasks. |
| Tap the magnifying glass | Search part of a title, including completed tasks. Open a result and edit its completion status to reopen it. |

### Attach a reference image

In Add Task or Edit, find **Refer to image**. Choose **Take photo** to open the camera or **Gallery** to pick one image. A new selection replaces the thumbnail in the draft. Tap **Remove** to clear it. Saving commits your choice. Cancelling an edit keeps the previously saved image.

Tap the thumbnail in the form or task details to open the full-screen viewer. Pinch or double-tap to zoom, drag to pan and tap the zoom percentage to return to the whole image. The **−** and **+** buttons also adjust zoom.

Cue copies the selected image into private app storage. Images can be up to 64 MiB each. The app uses Android’s camera and media picker without requesting camera or whole-library access. Removing a reference leaves the original gallery photo alone.

### Deadline shortcuts

The [quick-pick rules](app/src/main/java/com/jhouanese/cue/domain/util/QuickPick.kt) use the device time zone. The initial category times are **6:00 PM** for General, **11:59 PM** for School, and **9:00 AM** for Meeting.

| Shortcut | Deadline |
| --- | --- |
| Today | The category's time today. If it has passed, Cue adds one hour to the current time, even across midnight. |
| Tonight | 8:00 PM today. The option disappears once that time arrives. |
| Tomorrow | The category's time on the next calendar day. |
| This Friday | The next Friday, including a full week ahead if today is Friday. |
| Next week | The next Monday. |
| Next weekday for a category | The next occurrence of its configured meeting day. |
| Custom | Choose a date and time in the pickers. Past deadlines are blocked. |

Use **⋮ → Categories** to give each category a name, color, icon, default time, and optional meeting weekday. When deleting a category with tasks, you can move them to another category or delete them with the category.

Under **⋮ → Settings**, choose System, Light, or Dark and adjust the category times and default reminders. Changing defaults leaves existing deadlines intact.

## Reminders

Open **Reminders** in the Home toolbar to check whether Cue can deliver alerts. The **Settings** screen controls when alerts are requested.

- Cue starts with **1 day before**, **3 hours before**, and **At deadline**. Add custom intervals in minutes, hours, or days and override the defaults per task. Cue skips trigger times that have already passed.
- Tap a notification to open the corresponding task. Its actions let you **Mark done**, **Snooze 10 min**, or **Snooze 1 hour**.
- Editing a deadline recalculates the selected reminders. Completing or deleting a task cancels its alarms. Cue restores future reminders for open tasks after a reboot or app update.

| [Manifest permission](app/src/main/AndroidManifest.xml) | How Cue uses it |
| --- | --- |
| `POST_NOTIFICATIONS` | On Android 13 and newer, tap **Allow notifications** to let Cue display alerts. |
| `SCHEDULE_EXACT_ALARM` | On Android 12 and newer, **Open exact alarm settings** opens the system access screen. With access off, Cue falls back to inexact alarms, which can arrive late. |
| `RECEIVE_BOOT_COMPLETED` | Lets the restore receiver rebuild future alarms from saved reminders after the device restarts. |

**Missing an alert?** Check the **Deadline reminders** notification channel and exact alarm access, then check that the task is still open and its selected reminder is in the future. A task due in two hours has already passed its three-hour reminder.

## Architecture

Cue uses Kotlin, Jetpack Compose, Material 3, and Navigation Compose in a single Android app module. Screen ViewModels expose state through Kotlin flows. The repository coordinates Room transactions with Android's alarm and notification services.

| Source | Responsibility |
| --- | --- |
| [CueApplication](app/src/main/java/com/jhouanese/cue/CueApplication.kt) and [MainActivity](app/src/main/java/com/jhouanese/cue/MainActivity.kt) | Construct shared dependencies, apply the theme, and handle notification launches. |
| [Navigation](app/src/main/java/com/jhouanese/cue/ui/navigation/CueNavHost.kt) | Connect Home, Calendar, Search, Categories, Settings, reminder access, and task details. |
| [Screens](app/src/main/java/com/jhouanese/cue/ui/screens) and [components](app/src/main/java/com/jhouanese/cue/ui/components) | Render UI state, handle gestures, and keep edit drafts in a `SavedStateHandle`. |
| [Domain utilities](app/src/main/java/com/jhouanese/cue/domain/util) | Resolve deadline shortcuts and convert reminder offsets into timestamps. |
| [TaskRepository](app/src/main/java/com/jhouanese/cue/data/repository/TaskRepository.kt) | Save task changes, restore deleted tasks, and coordinate alarm updates. |
| [Room data layer](app/src/main/java/com/jhouanese/cue/data/local) | Define entities, queries, default categories, and migrations. KSP generates Room implementations. |
| [Preferences](app/src/main/java/com/jhouanese/cue/data/preferences/CueSettings.kt) | Persist theme and default reminder choices using SharedPreferences. |
| [Notifications](app/src/main/java/com/jhouanese/cue/notifications) | Schedule alarms, deliver notifications, and handle actions and reboot recovery. |
| [Home screen widgets](app/src/main/java/com/jhouanese/cue/widget) | Use Jetpack Glance for Today and All tasks. Both respond to task edits, theme changes and local time changes. |

Dependency versions live in [gradle/libs.versions.toml](gradle/libs.versions.toml). The debug build includes a [database check screen](app/src/debug/java/com/jhouanese/cue/DatabaseCheckActivity.kt) for adding examples and exercising reminder delivery. Release builds omit this menu entry.

### Local data and privacy

Room stores categories, tasks, subtasks, and reminders in `cue.db`. Each task belongs to a category and can own many subtasks and reminders. Dates are stored as epoch milliseconds. The UI formats them in the device's current time zone.

The [exported Room schemas](app/schemas/com.jhouanese.cue.data.local.AppDatabase) cover versions 1 through 3. The [migrations](app/src/main/java/com/jhouanese/cue/data/local/AppDatabase.kt) add `isSnooze` for reminders and a nullable `imageName` for tasks. Only the filename goes into Room. Existing tasks start without an image.

Cue has no account, sync service, or in-app export. The manifest disables automatic backup and the [data extraction rules](app/src/main/res/xml/data_extraction_rules.xml) exclude app data from backup and transfer. **Clearing app storage or uninstalling Cue removes local tasks.**

## Testing

Run `:app:testDebugUnitTest` for the JVM suite and `:app:lintDebug` for Android lint. The HTML reports are written to `app/build/reports/tests/testDebugUnitTest/index.html` and `app/build/reports/lint-results-debug.html`.

- [QuickPickTest](app/src/test/java/com/jhouanese/cue/domain/util/QuickPickTest.kt) covers category defaults, cutoffs, weekdays, midnight, time zones, and daylight saving transitions.
- [TaskListTest](app/src/test/java/com/jhouanese/cue/ui/screens/TaskListTest.kt) covers equal deadlines, undated tasks, section boundaries, a large sorted list, form clock updates, and title matching.
- [TodayTasksTest](app/src/test/java/com/jhouanese/cue/widget/TodayTasksTest.kt) checks local midnights, daylight saving transitions, empty days and the next task when overdue rows fill the widget.
- [AllTasksPageTest](app/src/test/java/com/jhouanese/cue/widget/AllTasksPageTest.kt) checks open-task groups, page boundaries and refreshes when the next deadline is on another page.
- [ImageViewportTest](app/src/test/java/com/jhouanese/cue/ui/components/ImageViewportTest.kt) checks zoom limits, focal points, panning and reset.

### Check a reference image on a device

1. Install Cue 1.0.0, save a task, then install 1.1.0 over it. Open the existing task and check that it has no reference yet.
2. In **Edit**, select **Gallery**, choose a portrait screenshot and save. Tap the thumbnail to check the full image, zoom controls and panning.
3. Replace the image using **Take photo**, then cancel the edit and discard changes. The original screenshot should remain.
4. Create a new task with a camera image, restart Cue, and check the thumbnail. Swipe left to delete the task, then press **Undo**. The image should return with it.
5. Edit the task, tap **Remove**, and save. Check that the reference section disappears from the reader. Confirm the gallery original remains available.

### Check a reminder on a device

1. Install the debug build, open **Reminders**, and allow notifications.
2. Under **⋮ → Settings**, enable **At deadline**.
3. Open **⋮ → Database check** and tap **Add a 2-minute reminder test**.
4. Return to Home and put the app in the background. When the alert appears, open it and confirm that it points to the test task.
5. Repeat with a fresh task to exercise **Snooze** and **Mark done**. With inexact alarms, allow extra time for delivery.

## Development notes

The phase guides record how Cue was built. Some examples reflect earlier versions of the app. Use the current source and build files when making changes.

[1. Setup](PHASE-1.md) · [2. Room](PHASE-2.md) · [3. Home](PHASE-3.md) · [4. Add Task](PHASE-4.md) · [5. Reminders](PHASE-5.md) · [6. Details and categories](PHASE-6.md) · [7. Calendar, search, and settings](PHASE-7.md)

[Performance notes](PERFORMANCE.md) describe how the app avoids repeated list scans and unnecessary redraws, with emulator measurements and a manual test checklist.
