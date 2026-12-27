# Cue · Phase 1 — Project setup

## 1. What to install

- **Android Studio stable.** This machine already has Android Studio and Java 17. In Android Studio, open **File → Settings → Build, Execution, Deployment → Build Tools → Gradle** and select the embedded **Gradle JDK**. The build requires JDK 17 or newer and uses the Gradle wrapper to download Gradle 9.6.0 on first sync. [Android Studio download](https://developer.android.com/studio), [Build tool compatibility](https://developer.android.com/build/releases/agp-9-4-0-release-notes)
- **Android SDK 37.2.** Open **Tools → SDK Manager → SDK Platforms**, enable **Show Package Details**, and select the SDK platform for **Android 17 QPR2 (API 37.2)**. On **SDK Tools**, select **Android SDK Platform-Tools** and **Android SDK Build-Tools 36.0.0**. Select **Apply** to install the packages. [Android 17 QPR2 SDK](https://developer.android.com/blog/posts/android-17-qpr-2-is-live-in-aosp)
- **One device.** Install **Android Emulator** from **SDK Tools** if you want a virtual phone. In **Tools → Device Manager**, create a Pixel virtual device and select a stable Android 17 image. You can also use a phone running Android 8.0 or newer with USB debugging enabled. [Create a virtual device](https://developer.android.com/studio/run/managing-avds), [Run on a phone](https://developer.android.com/studio/run/device)

You can open this workspace in Android Studio and go straight to step 5. To practice creating the project yourself, follow steps 2–4 in a separate folder such as `CuePractice` next to your clone.

## 2. Create the project in Android Studio

1. Choose **New Project → Phone and Tablet → Empty Activity**, then click **Next**.
2. Enter the settings below. The template sets up a single screen using Kotlin and Compose.

| Field | Value |
| --- | --- |
| Name | `Cue` |
| Package name | `com.jhouanese.cue` |
| Save location | A new `CuePractice` folder outside this repository |
| Language | Kotlin, if shown |
| Minimum SDK | API 26, Android 8.0 (Oreo) |
| Build configuration language | Kotlin DSL, if shown |

3. Click **Finish**. In the left project panel, switch the dropdown from **Android** to **Project** so the paths below match what you see. [Create a Compose project](https://developer.android.com/develop/ui/compose/setup)

## 3. Set up the files and packages

Copy the complete file contents in step 4 to the matching paths in your practice project. The two `build.gradle.kts` files go in different places. The root file names the plugins we use, and the `app/` file applies them and lists the app’s dependencies.

| Path | What it does |
| --- | --- |
| `.gitignore` | Keeps generated outputs and machine-specific settings out of Git. |
| `settings.gradle.kts` | Names the project, includes the app module, and lists where Gradle looks for dependencies. |
| `build.gradle.kts` | Declares the versions of the build plugins through the version catalog. |
| `gradle.properties` | Gives Gradle memory for compilation and sets UTF-8 encoding. |
| `gradle/libs.versions.toml` | Keeps library and plugin names and versions in one place. |
| `gradle/wrapper/gradle-wrapper.properties` | Selects Gradle 9.6.0 for the wrapper. |
| `app/build.gradle.kts` | Sets SDK levels and enables Compose, Room’s compiler through KSP, Navigation Compose, and ViewModel support. |
| `app/src/main/AndroidManifest.xml` | Registers the screen Android opens from the launcher and selects the startup theme. |
| `app/src/main/res/values/strings.xml` | Sets the launcher name to Cue. |
| `app/src/main/res/values/themes.xml` | Sets Android’s light startup theme. |
| `app/src/main/res/xml/data_extraction_rules.xml` | Excludes Cue’s files from Android’s automatic backups and device transfers on Android 12 and newer. |
| `app/src/main/res/values-night/themes.xml` | Sets Android’s dark startup theme. Create the `values-night` folder if needed. |
| `app/src/main/java/com/jhouanese/cue/MainActivity.kt` | Starts Compose and fills the window with the theme’s surface color. |
| `app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt` | Chooses light or dark colors and uses system colors on Android 12 and newer. |

Keep the template’s generated `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `local.properties`. If your template placed Kotlin files under `app/src/main/kotlin`, move the generated `com/jhouanese/cue` folder to `app/src/main/java` before copying the code. That source directory also accepts Kotlin files.

If present, remove the wizard samples `ExampleUnitTest.kt` and `ExampleInstrumentedTest.kt` under `app/src/test` and `app/src/androidTest`. The copied Gradle files drop the sample tests’ dependencies. You can also remove the generated `ui/theme/Color.kt` and `ui/theme/Type.kt` because this phase uses Material 3’s default palettes and typography.

Under `app/src/main/java/com/jhouanese/cue`, create the folders shown here. You can right-click the base package in Android Studio and use **New → Package** for each leaf, such as `com.jhouanese.cue.data.local`.

```text
com/jhouanese/cue/
├── MainActivity.kt
├── data/
│   ├── local/
│   └── repository/
├── domain/
│   └── util/
├── ui/
│   ├── components/
│   ├── navigation/
│   ├── screens/
│   └── theme/
│       └── Theme.kt
└── notifications/
```

`data` will hold storage and repository code. `domain.util` is for reusable rules such as date calculations. `ui` holds what the user sees and how screens connect. `notifications` will handle reminder alarms and notifications. The empty folders in the workspace each contain an empty `.gitkeep` file so Git can track them.

## 4. Copy the complete files

The **minimum SDK** is 26, which controls the oldest Android version that can run Cue. The **compile SDK** is 37.2, which supplies the APIs the build can see. The **target SDK** is 37, the stable Android 17 target specified by Google for this minor SDK release. [Android 17 target and compile SDK settings](https://developer.android.com/blog/posts/android-17-qpr-2-is-live-in-aosp)

The Compose BOM keeps Compose libraries on compatible versions. Lifecycle Compose will let our screens collect ViewModel state safely. Room’s runtime provides database APIs, and KSP will generate the code that connects our Kotlin database declarations to SQLite. AGP 9 provides Kotlin support, while the Compose plugin compiles `@Composable` functions. [Compose BOM](https://developer.android.com/develop/ui/compose/bom), [Built-in Kotlin](https://developer.android.com/build/migrate-to-built-in-kotlin), [Room dependencies](https://developer.android.com/jetpack/androidx/releases/room)

Dynamic color needs Android 12 or newer. The SDK check in `CueTheme` uses Material 3’s light or dark palettes on older devices. Phase 1 needs no runtime permissions. [Material 3 dynamic color](https://developer.android.com/develop/ui/compose/designsystems/material3#dynamic_color)

Cue keeps its data on the device. The manifest disables automatic backup on older Android versions. Android 12 and newer use the accompanying data extraction rules for cloud backup and device-to-device transfers. [Android Auto Backup rules](https://developer.android.com/identity/data/autobackup)

### `.gitignore`

```gitignore
/.gradle/
/.kotlin/
/.idea/
**/build/
*.iml
/local.properties
```

### `settings.gradle.kts`

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Cue"
include(":app")
```

### `build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
```

### `gradle.properties`

```properties
org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
```

### `gradle/libs.versions.toml`

```toml
[versions]
agp = "9.4.0"
kotlin = "2.5.0"
ksp = "2.3.16"
activity = "1.13.0"
compose-bom = "2026.09.00"
lifecycle = "2.11.0"
navigation = "2.10.2"
room = "2.8.5"

[libraries]
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activity" }
androidx-compose-bom = { module = "androidx.compose:compose-bom", version.ref = "compose-bom" }
androidx-compose-foundation = { module = "androidx.compose.foundation:foundation" }
androidx-compose-material3 = { module = "androidx.compose.material3:material3" }
androidx-compose-ui = { module = "androidx.compose.ui:ui" }
androidx-lifecycle-runtime-compose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { module = "androidx.navigation:navigation-compose", version.ref = "navigation" }
androidx-room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
androidx-room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

### `gradle/wrapper/gradle-wrapper.properties`

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.6.0-bin.zip
distributionSha256Sum=bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01
networkTimeout=30000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

### `app/build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.jhouanese.cue"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.jhouanese.cue"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
}
```

### `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="false"
        android:label="@string/app_name"
        android:theme="@style/Theme.Cue">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

### `app/src/main/res/values/strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Cue</string>
</resources>
```

### `app/src/main/res/values/themes.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Cue" parent="android:style/Theme.Material.Light.NoActionBar" />
</resources>
```

### `app/src/main/res/values-night/themes.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Cue" parent="android:style/Theme.Material.NoActionBar" />
</resources>
```

### `app/src/main/res/xml/data_extraction_rules.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="root" path="." />
        <exclude domain="file" path="." />
        <exclude domain="database" path="." />
        <exclude domain="sharedpref" path="." />
        <exclude domain="external" path="." />
        <exclude domain="device_root" path="." />
        <exclude domain="device_file" path="." />
        <exclude domain="device_database" path="." />
        <exclude domain="device_sharedpref" path="." />
    </cloud-backup>
    <device-transfer>
        <exclude domain="root" path="." />
        <exclude domain="file" path="." />
        <exclude domain="database" path="." />
        <exclude domain="sharedpref" path="." />
        <exclude domain="external" path="." />
        <exclude domain="device_root" path="." />
        <exclude domain="device_file" path="." />
        <exclude domain="device_database" path="." />
        <exclude domain="device_sharedpref" path="." />
    </device-transfer>
</data-extraction-rules>
```

### `app/src/main/java/com/jhouanese/cue/MainActivity.kt`

```kotlin
package com.jhouanese.cue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.jhouanese.cue.ui.theme.CueTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CueTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {}
            }
        }
    }
}
```

### `app/src/main/java/com/jhouanese/cue/ui/theme/Theme.kt`

```kotlin
package com.jhouanese.cue.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme()
private val DarkColors = darkColorScheme()

@Composable
fun CueTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current

    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }

    MaterialTheme(colorScheme = colors, content = content)
}
```

## 5. Sync, run, and check

1. Select **File → Sync Project with Gradle Files**. The first sync downloads the Gradle distribution, build plugins, and libraries. If Android Studio reports that SDK 37.2 is missing, return to **Tools → SDK Manager** and check that the SDK platform for **37.2** is installed.
2. Select your phone or emulator in the toolbar. Select the `app` run configuration and press **Run ▶**.
3. Open the device’s **Settings → Display** or **Display & touch** and toggle **Dark theme**. Return to Cue and check the background again.

- [ ] Gradle sync finishes successfully.
- [ ] Cue appears in the launcher and opens to a blank screen.
- [ ] The background is light with Dark theme off and dark with Dark theme on.
- [ ] Cue opens without a permission prompt.

Reply **done** when you see the blank themed screen, or paste the first error from Android Studio’s **Build** window.
