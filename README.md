# CS412 — Assignment 2: Intents App

**Name:** Landon Schlangen
**Student ID:** 1209690

An Android app demonstrating navigation between two activities using both
**explicit** and **implicit** intents.

## Device / Emulator and Android OS Version

| | |
|---|---|
| **Device** | Pixel 9 (Android Studio Emulator / AVD) |
| **Android OS version** | Android 17 |
| **API level** | 37 |
| **System image** | Google APIs Play Store, x86_64 (16 KB page size) |
| **Emulator version** | 37.1.11 |

### Build configuration

| | |
|---|---|
| `minSdk` | 24 (Android 7.0 Nougat) |
| `targetSdk` | 37 |
| `compileSdk` | 37 |
| Language / UI | Kotlin with Jetpack Compose (Material 3) |

## Features

### Main Activity
- Displays full name and student ID.
- **Start Activity Explicitly** — launches `SecondActivity` with an explicit
  intent that names the target component directly:
  ```kotlin
  val intent = Intent(this, SecondActivity::class.java)
  startActivity(intent)
  ```
- **Start Activity Implicitly** — launches `SecondActivity` with an implicit
  intent using a custom action, resolved by the system through the intent
  filter declared in the manifest:
  ```kotlin
  val intent = Intent("com.example.intentsapp.ACTION_CHALLENGES").apply {
      addCategory(Intent.CATEGORY_DEFAULT)
  }
  startActivity(intent)
  ```

The matching intent filter in `AndroidManifest.xml`:

```xml
<activity android:name=".SecondActivity" android:exported="true">
    <intent-filter>
        <action android:name="com.example.intentsapp.ACTION_CHALLENGES" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

### Second Activity
Displays five mobile software engineering challenges:

1. Device Fragmentation
2. OS Fragmentation
3. Unstable and Dynamic Environments
4. Rapid Changes
5. Tool Support

A **Main Activity** button returns to the main screen by calling `finish()`,
which pops this activity off the back stack and reveals the existing
`MainActivity` instance rather than creating a duplicate.

### Services & Broadcast Receivers

Three more buttons on the main screen exercise a foreground `Service` and a
dynamically registered `BroadcastReceiver`:

- **Start Service** — calls `ContextCompat.startForegroundService(...)` on
  `MyService`. The service immediately calls `startForeground()` and posts a
  notification: *"The service has started"* (visible in the notification
  shade).
- **Bind Service** — calls `bindService(...)`. Once connected, `MainActivity`
  calls `MyService.getMyGrade()` through the returned `Binder` and displays
  the result next to the button.
- **Send Broadcast** — sends an explicit, same-package broadcast with action
  `com.example.MY_ACTION`. `MyBroadcastReceiver`, registered dynamically in
  `onStart()`/unregistered in `onStop()` (not declared in the manifest),
  shows a Toast: *"Broadcast received!"*.

### Custom Permission (MSE412)

`SecondActivity` (the challenges list) is exported and protected by a custom
permission, `com.example.intentsapp.MSE412`, with protection level
`dangerous`:

```xml
<permission
    android:name="com.example.intentsapp.MSE412"
    android:label="@string/mse412_permission_label"
    android:description="@string/mse412_permission_description"
    android:protectionLevel="dangerous" />

<uses-permission android:name="com.example.intentsapp.MSE412" />

<activity
    android:name=".SecondActivity"
    android:exported="true"
    android:permission="com.example.intentsapp.MSE412"> ... </activity>
```

Because the permission is `dangerous`, it must be granted at runtime.
`MainActivity.onCreate()` requests it (together with `POST_NOTIFICATIONS` on
API 33+, since Android allows only one permission request at a time). Both
"Start Activity" buttons check the permission first. If it was denied, they
ask again and open `SecondActivity` once it is granted. If it is permanently
denied (Android 11+ stops showing the dialog after two denials), they open the
app's page in Settings instead, where it can be allowed under
**Permissions → Additional permissions → MSE412 challenges**.

To reset it from the command line:

```bash
adb shell pm grant  com.example.intentsapp com.example.intentsapp.MSE412
adb shell pm revoke com.example.intentsapp com.example.intentsapp.MSE412
```

## Project Structure

```
app/src/main/
├── AndroidManifest.xml                  # Activity/service declarations + intent filter + permissions
├── java/com/example/intentsapp/
│   ├── MainActivity.kt                  # Name, ID, activity/service/broadcast buttons
│   ├── SecondActivity.kt                # Challenges list + return button
│   ├── MyService.kt                     # Foreground + bindable service (getMyGrade())
│   ├── MyBroadcastReceiver.kt           # Dynamically registered receiver
│   └── ui/theme/                        # Compose theme
└── res/                                 # Resources
```

## Building and Running

1. Open the project in Android Studio.
2. Select the **Pixel 9** emulator (or any device running API 24 or higher).
3. Click **Run**.

From the command line:

```bash
./gradlew assembleDebug      # build the debug APK
./gradlew installDebug       # install to a running device/emulator
```
