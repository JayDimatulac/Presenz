<img width="1556" height="671" alt="image" src="https://github.com/user-attachments/assets/779b0196-167c-48c4-bad5-02fc10230341" /><p align="center">
  <img src="docs/banner.png" alt="Presenz: Attendance, made simple." width="85%">
</p>

<p align="center">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-0092F9?style=for-the-badge&logo=android&logoColor=white&labelColor=084C75">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0092F9?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=084C75">
  <img alt="Bluetooth LE" src="https://img.shields.io/badge/Bluetooth-Low%20Energy-0092F9?style=for-the-badge&logo=bluetooth&logoColor=white&labelColor=084C75">
  <img alt="SQLite" src="https://img.shields.io/badge/SQLite-on--device-0092F9?style=for-the-badge&logo=sqlite&logoColor=white&labelColor=084C75">
  <img alt="Offline" src="https://img.shields.io/badge/Works-100%25%20offline-0B6CA3?style=for-the-badge&labelColor=084C75">
  <img alt="Status" src="https://img.shields.io/badge/Status-course%20prototype-0B6CA3?style=for-the-badge&labelColor=084C75">
</p>

<p align="center">
  <b>Presenz</b> checks that a student's phone is <i>physically inside the classroom</i> before it records attendance.<br>
  No internet. No server. No QR code to forward.
</p>

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Table of Contents

1. [Why Presenz](#why-presenz)
2. [Key Highlights](#key-highlights)
3. [How it Works](#how-it-works)
4. [Features](#features)
5. [Security Model](#security-model)
6. [Architecture](#architecture)
7. [Getting Started](#getting-started)
8. [Using Presenz](#using-the-app)
9. [Configuration](#configuration)
10. [Recorded Report](#the-pdf-report)
11. [Testing](#testing)
12. [Troubleshooting](#troubleshooting)
13. [Limitations](#limitations)
14. [Roadmap](#roadmap)
15. [FAQ](#faq)
16. [Meet the Team](#team-and-course)
17. [References](#references)

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Why Presenz

Taking attendance on paper is slow, easy to fake, and hard to turn into reports:

- Students can **sign for absent classmates**.
- Roll calls and sign-in sheets **eat class time**.
- Records are **error-prone** and painful to compile.
- QR codes and shared links look modern, but they **can be forwarded** to someone who isn't in the room, so they don't prove presence.

**Presenz fixes this with Bluetooth Low Energy (BLE).** The teacher's phone broadcasts the session, and a student's phone can only check in when it is *close enough to hear it*. The teacher's phone then decides whether to accept the check-in, saves it in a local database, and can export a PDF report. Everything works with no internet connection.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Key Highlights

| | |
|---|---|
| 📍 **Proximity check** | A check-in only goes through when the signal is stronger than −80 dBm, roughly "inside this room". |
| 🔄 **Rotating code** | A new 6-digit code every 30 seconds, so a forwarded code stops working within a minute. |
| 📱 **One phone, one SR-Code** | Each SR-Code is linked to the first phone that checks in with it, across sessions. |
| 🔐 **PIN sign-in** | Both teachers and students unlock the app with a PIN, stored only as a salted hash. |
| 📋 **Class lists** | Only listed SR-Codes can check in, and absent students are counted automatically. |
| ✅ **Two-step confirm** | Students confirm their details, then confirm the class (course, teacher, session) before anything is sent. |
| ⏰ **Late detection** | Check-ins after 10 minutes are marked Late. |
| 🛡️ **Security alerts** | Blocked and suspicious attempts show up in the teacher's Alerts tab. |
| 🗂️ **On-device database** | SQLite keeps courses, class lists, sessions, attendance, and history on the phone. |
| 📄 **PDF reports** | Present, Late, and Absent in one formatted page, shareable from the share sheet. |
| 📴 **Offline by design** | No server, no cloud, no internet permission. |

<img src="docs/divider.svg" alt="" width="100%" height="6">

## How it Works

```mermaid
sequenceDiagram
    autonumber
    participant T as Teacher phone
    participant S as Student phone
    T->>T: Start attendance (new secret, session saved)
    loop every 30 seconds
        T-->>S: BLE advertising with service and a new 6-digit code
    end
    S->>S: Scan and check signal strength (limit -80 dBm)
    S->>T: Connect over GATT and read class details
    T-->>S: Course, teacher, session number, current code
    S->>S: Student confirms "Check me in"
    S->>T: Write code, name, SR-Code, signal, device ID
    T->>T: Run the four checks
    T-->>S: Accepted as Present or Late, or rejected with a reason
    T->>T: Save the attendance in SQLite
```

### The four checks on the teacher's phone

```mermaid
flowchart TD
    A[Check-in received] --> B{Code current or previous?}
    B -- No --> X1[Reject: expired code]
    B -- Yes --> C{SR-Code on the class list?}
    C -- No --> X2[Reject: not enrolled]
    C -- Yes --> D{Already checked in this session?}
    D -- Yes --> X3[Reject: duplicate]
    D -- No --> E{SR-Code and phone match their registered pair?}
    E -- No --> X4[Reject: wrong phone]
    E -- Yes --> F[Save as Present or Late]
```

*If the course has no class list, the class list check is skipped, and anyone in the room can check in.*

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Features

### Teacher

| Tab / screen | What it does |
|---|---|
| **Sign in** | Employee code, name, and a PIN on first use. After that, just the PIN. |
| **Home** | Overview (courses and enrolled students), course cards, **Start attendance**, **Add course**, **Add / Edit class list**. |
| **Live session** | Rotating code ring with a countdown, live list with Present / Late chips and signal bars, **End session**, **Export PDF**. |
| **Records** | Average attendance, attendance by course, recent sessions. Tap a session to see Present, Late, and Absent and export its PDF. |
| **Alerts** | Blocked attempts: wrong phone, not on the class list, expired code, and more. |
| **Profile** | Name, employee code, courses, registered phones with **Reset all**, sign out. |

### Student

| Tab / screen | What it does |
|---|---|
| **Sign in** | SR-Code, full name, and a PIN on first use. After that, just the PIN. |
| **Home** | Greeting, classes attended (on time and late), the **Find my class** card, recent check-ins. |
| **Check-in** | Step 1: confirm your details. Scan. Step 2: see the course, teacher, and session, then **Check me in**. Result screen with the time. |
| **Records** | Your attendance history grouped by course. |
| **Alerts** | Recorded, late, and blocked notifications. |
| **Profile** | Name, SR-Code, courses, sign out. |

### Screenshots

<p align="center">
  <img src="docs/1.png" alt="Presenz" width="100%">
  <img src="docs/2.png" alt="Presenz" width="100%">
  <img src="docs/3.png" alt="Presenz" width="100%">
</p>

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Security Model

Presenz stacks several small defenses. No single one is perfect, but together they make cheating hard.

| Threat | Defense | What can still get through |
|---|---|---|
| Absent student gets the code or signs remotely | The code travels only over Bluetooth, needs close range, and expires fast | A classmate **inside the room** relaying the code |
| Checking in twice | One check-in per SR-Code and per phone in each session | |
| Using someone's SR-Code on another phone | One phone ↔ one SR-Code, remembered across sessions | Whoever registers an SR-Code **first** owns it, so the teacher resets |
| One phone checking in for many SR-Codes | The same one-phone rule | |
| Someone not enrolled | Class list check | If no list is loaded, anyone in the room can check in |
| A borrowed, unlocked phone | PIN sign-in | A friend who knows the PIN |
| PIN guessing | 30-second lock after 5 wrong tries | A very determined attacker with direct access to the stored data (a 4-digit PIN has only 10,000 combinations) |

**How the pieces work**

- **Rotating code:** `HMAC-SHA256(secret, time slot)` truncated to 6 digits. The secret is random per session and never leaves the teacher's phone. The teacher's phone accepts the current and the previous slot, so a code is valid for at most 60 seconds.
- **Signal strength (RSSI):** the student's phone measures the teacher's broadcast and refuses to continue if it is weaker than −80 dBm.
- **PIN:** stored as `SHA-256(salt + PIN)` with a random salt per account. The PIN itself is never saved.
- **Binding:** the teacher's database stores `SR-Code ↔ device ID` pairs. The device ID is the Android ID of the student's phone.

> ⚠️ **Honest note:** Presenz proves that a *registered phone* is in the room. It does **not** prove *who is holding it*, and the BLE check-in link is not encrypted.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Architecture

### Overview

A star topology with **no server, internet, or cloud**. The teacher's phone is the BLE peripheral (advertiser and GATT server). Each student's phone is a BLE central (scanner and GATT client) that connects briefly and then disconnects, so one teacher phone serves many students one after another.

| Existing / reused | Custom-built |
|---|---|
| Android BLE stack, Android SQLite, PdfDocument, share sheet and FileProvider, Jetpack Compose, Navigation Compose, Lifecycle, javax.crypto | The check-in protocol, rotating-code logic, the four checks, PIN and binding rules, class list handling, database design, PDF layout, and all screens |

### Tech Stack

| Layer | Technology |
|---|---|
| Language and UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose 2.8.3 |
| State | MVVM with `ViewModel`, `StateFlow`, and Kotlin coroutines (Lifecycle 2.8.7) |
| Communication | Android BLE APIs: `BluetoothLeAdvertiser`, `BluetoothLeScanner`, `BluetoothGattServer`, `BluetoothGatt` |
| Storage | Android SQLite (`SQLiteOpenHelper`), `SharedPreferences` for the PIN hash |
| Security | `javax.crypto` HMAC-SHA256 and `MessageDigest` SHA-256 |
| Export | `android.graphics.pdf.PdfDocument`, FileProvider, and the Android share sheet |
| Min SDK | 26 (Android 8.0) |

### Project Structure

<img src="docs/divider.svg" alt="" width="100%" height="6">

```
Presenz/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                          themes.xml, strings.xml, xml/file_paths.xml
│       └── java/com/presenz/app/
│           ├── MainActivity.kt           navigation: role → access → teacher or student
│           ├── ble/
│           │   ├── TeacherBeacon.kt      advertiser and GATT server
│           │   └── StudentClient.kt      scanner, GATT client, check-in state machine
│           ├── data/
│           │   ├── Core.kt               BLE constants and the rotating-code generator
│           │   ├── PresenzDb.kt          SQLite database
│           │   ├── AuthStore.kt          PIN sign-in (salted hash)
│           │   └── PdfExporter.kt        PDF report
│           ├── vm/
│           │   ├── AppViewModel.kt       database, sign-in, PIN lockout
│           │   ├── TeacherViewModel.kt   live session and the four checks
│           │   └── StudentViewModel.kt   check-in and history
│           └── ui/
│               ├── Theme.kt, Components.kt, Permissions.kt
│               ├── RoleScreen.kt, AccessScreen.kt
│               ├── StudentScreens.kt     home, records, alerts, profile, check-in
│               ├── TeacherScreens.kt     home, records, alerts, profile
│               └── TeacherSession.kt     live session and session detail
├── docs/                                 images used by this README
└── README.md
```

### Bluetooth Protocol

**Service UUID:** `0000A7E1-0000-1000-8000-00805F9B34FB`

| Characteristic | UUID | Access | Content |
|---|---|---|---|
| Check-in | `0000A7E2-…` | Write (acknowledged) | `code│name│SR-Code│signal│deviceId` |
| Result | `0000A7E3-…` | Read | `courseCode│courseName│sessionNo│P or L` |
| Info | `0000A7E4-…` | Read | `courseCode│courseName│teacher│sessionNo│currentCode` |

*(`│` is the pipe character `|` used as the field separator.)*

**Status codes returned on the check-in write**

| Code | Meaning |
|---|---|
| `0x00` | Accepted |
| `0x81` | Duplicate check-in |
| `0x82` | Expired code |
| `0x83` | Bad request |
| `0x84` | SR-Code is registered to a different phone |
| `0x85` | This phone is registered to a different SR-Code |
| `0x86` | SR-Code is not on the class list |

The student's phone requests an ATT MTU of 185 bytes so the details fit in one packet. The broadcast carries the service UUID plus the 6-digit code in the scan response, which is kept short because an advertising packet holds only about 31 bytes.

### Database Schema

SQLite file `presenz.db` (version 2), stored in app-private storage.

| Table | Columns | Used on |
|---|---|---|
| `course` | `id`, `code`, `name`, `section`, `room` | Teacher |
| `roster` | `course_id`, `sr_code`, `name` (primary key: course + SR-Code) | Teacher |
| `session` | `id`, `course_id`, `session_no`, `started_at`, `ended_at` | Teacher |
| `attendance` | `session_id`, `sr_code`, `name`, `ts`, `status`, `rssi`, `device_id` | Teacher |
| `binding` | `sr_code` (key), `device_id` (unique) | Teacher |
| `alert` | `id`, `ts`, `message` | Teacher |
| `my_event` | `id`, `ts`, `kind`, `course_code`, `course_name`, `session_no`, `note` | Student |

<img src="docs/divider.svg" alt="" width="100%" height="6">


## Getting Started

### Requirements

- **Visual Studio Code or Android Studio** – Development environment.
- **Git** – For cloning the repository and version control.
- **JDK 17 or compatible version** – Required for Gradle.
- **Android SDK** – Required for building and deploying the application.
- **Two physical Android phones**, Android 8.0 or newer, with Bluetooth Low Energy (BLE). Emulators cannot run the Bluetooth-based check-in functionality.
- A USB cable, or a way to transfer the generated APK to another phone.

### 1. Clone the repository

Open your terminal (VS Code terminal or PowerShell) and navigate to your preferred working directory.

Clone the repository:

```powershell
git clone https://github.com/JayDimatulac/Presenz.git
```

### 2. Set up your development environment

Choose either Visual Studio Code or Android Studio.

#### Option A: Visual Studio Code

1. Download and install [Visual Studio Code](https://code.visualstudio.com/).
2. Install the following extensions:
   - Kotlin
   - Extension Pack for Java
   - Gradle for Java
3. Install JDK 17 or the version required by the project.
4. Install the Android SDK and SDK Platform-Tools.
5. Configure the `ANDROID_HOME` environment variable.

Default Windows Android SDK location:

```text
C:\Users\<username>\AppData\Local\Android\Sdk
```

Add the following paths to your system PATH:

```text
%ANDROID_HOME%\platform-tools
%ANDROID_HOME%\cmdline-tools\latest\bin
```

6. Open the cloned `Presenz` folder in VS Code.

#### Option B: Android Studio

1. Download and install [Android Studio](https://developer.android.com/studio).
2. Launch Android Studio and select **Open**.
3. Navigate to the cloned `Presenz` project folder.
4. Allow Android Studio to sync the project and download the required Gradle dependencies.
5. Open **Tools → SDK Manager** and install the required Android SDK components if prompted.
6. Wait until Gradle synchronization finishes successfully.

**Note:** Android Studio already includes Kotlin support, Gradle integration, and Android development tools. Additional VS Code extensions are not necessary.

### 3. Verify the development setup

For VS Code users, open the integrated terminal. For Android Studio users, open the Terminal tab.

Verify Java:

```powershell
java -version
```

Verify Android Debug Bridge (ADB):

```powershell
adb --version
```

Accept Android SDK licenses if necessary:

```powershell
sdkmanager --licenses
```

### 4. Build the application

From the project's root directory, execute:

```powershell
.\gradlew.bat assembleDebug
```

A successful build should display:

```text
BUILD SUCCESSFUL
```

The generated APK can be found at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 5. Install the application

Connect an Android phone using a USB cable.

Enable **Developer Options** and **USB Debugging** on the device.

Check whether the device is detected:

```powershell
adb devices
```

Once the device is authorized, install the application:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Alternatively, transfer the generated APK to another Android phone and install it manually.

### 6. Test Bluetooth check-in

To test the complete attendance workflow:

1. Install Presenz on both physical Android phones.
2. Enable Bluetooth on both devices.
3. Grant the necessary Bluetooth and nearby-device permissions.
4. Ensure both devices are within Bluetooth range.
5. Run the check-in process and verify that the devices communicate successfully.

**Note:** Physical Android devices are required to test Bluetooth Low Energy functionality. Android emulators cannot replicate the required Bluetooth check-in workflow.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Using the app

### Quick first run

| Step | Teacher phone | Student phone |
|---|---|---|
| 1 | Tap **I'm a Teacher** and create your account (employee code, name, PIN). | Tap **I'm a Student** and create your account (SR-Code, name, PIN). |
| 2 | **Add course**: code `CS204`, name `Data Structures`, and a class list (see below). | |
| 3 | Tap **Start attendance** and allow Bluetooth. Wait for **LIVE**. | |
| 4 | | **Find my class**, confirm your details, wait for **Class found**, then tap **Check me in**. |
| 5 | Watch the student appear on the live list. | See **You're in!** with the time. |
| 6 | **End session**, open **Records**, tap the session, and **Export PDF**. | Open **Records** to see your history. |

### Class list format

One student per line: **SR-Code, Full name**.

```
24-00001, Maria Santos
24-00002, Juan Dela Cruz
24-00003, Ana Reyes
```

- A comma, semicolon, tab, or just a space works as the separator, and the order can be name-first.
- Pasting a new list into **Edit class list** *replaces* the old one.
- With a class list, only those SR-Codes can check in, and anyone who doesn't check in is counted as Absent.
- With **no** class list, anyone in the room can check in, and Absent is unknown.

### Late rule

A check-in that arrives more than **10 minutes** after the session started is saved as **Late**.

### Reset registered phones

If a student gets a new phone, or someone registered an SR-Code by mistake, the teacher opens **Profile → Registered phones → Reset all**. This clears the SR-Code ↔ phone links only. Courses, class lists, and attendance are kept. The best practice is to do the first registration in class, with the teacher watching.

### Tips for a good demo

- Turn **Bluetooth on** for both phones and allow the permissions.
- Keep the teacher's phone **screen on** and the app **open** during the session.
- Start with the phones about **1 to 2 meters** apart.
- End sessions properly, and export the PDF before closing the app.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Configuration

The main settings live in code, so you can tune them for your classroom.

| Setting | Default | Where |
|---|---|---|
| Signal limit (`RSSI_MIN`) | −80 dBm | `data/Core.kt` → `BleConfig` |
| Rotating code window (`WINDOW_MS`) | 30,000 ms | `data/Core.kt` → `CodeGenerator` |
| Late after (`LATE_AFTER_MS`) | 10 minutes | `vm/TeacherViewModel.kt` |
| Scan timeout | 20 seconds | `ble/StudentClient.kt` |
| Confirm timeout | 45 seconds | `ble/StudentClient.kt` |
| PIN lock | 30 s after 5 wrong tries | `vm/AppViewModel.kt` |

**Tuning the signal limit:** if students *inside* the room see "too far", make the limit weaker (for example −85). If someone *outside* the room gets in, make it stronger (for example −75). Walls, crowds, and phone models all change the signal, so test in your real room.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## The PDF report

Each session can be exported from the live screen or from **Records → session → Export PDF**. The A4 report has:

- a header with the course and session,
- summary cards for **Present**, **Late**, and **Absent**,
- a table of name, SR-Code, time in, status, and signal bars,
- automatic extra pages for long lists, with the header repeated.

<p align="center">
  <img src="docs/PDF.png" width="100%">
</p>

*Sample report with made-up students.*

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Testing

The evaluation plan from the project proposal:

| Metric | Method | Target |
|---|---|---|
| Check-in time | Stopwatch from tapping "Check me in" to the success screen, 20 trials | 8 seconds or less in at least 90% of trials |
| Proximity accuracy | 20 tries inside the room and 20 outside | At least 90% each |
| Invalid check-in rejection | Second phone with the same SR-Code, SR-Code not on the list, repeat check-in | 100% blocked |
| Report accuracy | Compare the PDF with a manual list over 3 sessions | 100% match |

**Manual test checklist**

- [ ] Both accounts created, and PIN sign-in works after closing the app
- [ ] Course added with a class list, and the card shows the right student count
- [ ] Student sees **Class found** with the right course, teacher, and session
- [ ] Student appears on the teacher's live list with the right status
- [ ] Same SR-Code on a second phone is blocked, and shows in **Alerts**
- [ ] SR-Code not on the list is blocked
- [ ] Second check-in from the same phone is blocked
- [ ] 5 wrong PINs lock the screen for 30 seconds
- [ ] Walking out of range shows "too far" or a clear failure message
- [ ] PDF shows the right Present, Late, and Absent
- [ ] Reset clears registered phones

*Test results for the final report are kept separately by the group.*

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Troubleshooting

| Problem | What to try |
|---|---|
| Phone doesn't appear in Android Studio | Turn on USB debugging, set USB to **File transfer**, try another cable, then unplug and replug. |
| Build fails | Run **Build → Clean Project**, then **Assemble Project**, and read the first red error. |
| "No class found nearby" | Make sure the teacher's session says **LIVE**, Bluetooth is on for both phones, and you are in the room. Try again closer. |
| "Class found, but you're too far" | Walk closer, or loosen the signal limit in `BleConfig`. |
| Student sees "Not on this class's list" | The SR-Code isn't in the class list. Check the spelling in **Edit class list**. |
| "Registered to a different phone" | The SR-Code was first used on another phone. The teacher can use **Profile → Reset all**. |
| Absent shows "—" in the PDF | The course has no class list. Use **Add class list** on the course card. |
| Check-in works once, then Bluetooth stops | Some phones (for example OPPO and realme) stop Bluetooth to save battery. Allow background activity for Presenz and keep the screen on. |
| Permission was denied | Open Settings → Apps → Presenz → Permissions and allow **Nearby devices** (or Location on Android 11 and below). |
| Old version behaves strangely | Uninstall the app from the phone and install again. |
| Can't test on an emulator | Emulators have no Bluetooth LE. Use real phones. |

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Limitations

- Android 8.0+ only. There is no iOS version.
- It confirms that a **registered phone** is in the room, not **who** is holding it.
- The first phone to use an SR-Code gets it, so a wrongly registered SR-Code needs a teacher reset.
- A classmate **inside** the room could relay the current code (it expires within about a minute).
- The BLE check-in link is **not encrypted** (there is no pairing).
- Records stay on the **teacher's phone**. There is no cloud sync, and students can't see an overall percentage or "absent" notices.
- Proximity depends on signal strength, which walls, crowds, and phone models affect, so it must be tuned per room.
- One active session per teacher phone, and the teacher's phone must stay on and open during the session.
- Classroom scale (30 to 50 students) has been simulated with a few phones and sample SR-Codes, not tested with a full class.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Roadmap

- [ ] Optional cloud sync, so records are backed up and students can see their own percentage and absent notices
- [ ] Fingerprint unlock and teacher-verified first registration, for stronger identity checks
- [ ] Encrypted check-in link
- [ ] Import the class list from a CSV file
- [ ] Per-student unbind (instead of **Reset all**)
- [ ] Full-class load test (30 to 50 phones)
- [ ] iOS support

<img src="docs/divider.svg" alt="" width="100%" height="6">

## FAQ

**Why not just use a QR code?**
A QR code or shared link can be photographed and sent to someone who isn't in the room. Presenz's code travels only over Bluetooth, which has a short range, and it changes every 30 seconds.

**Why Bluetooth Low Energy and not Wi-Fi?**
BLE is automatic (no network to join), works offline, uses little power, and has a short range that can be tuned to one room. Wi-Fi reaches neighboring rooms, needs students to switch networks, and drains the teacher's phone faster.

**Does it need internet?**
No. Presenz doesn't ask for the internet permission at all.

**Where is the data stored?**
In a SQLite database on each phone. The teacher's phone holds the attendance records, and the student's phone holds their own history.

**Can a friend check in for me from inside the room?**
Not from their own phone, because your SR-Code is registered to your phone. Not on your phone without your PIN. If they know your PIN and borrow your phone, they could. That's why the teacher sees the live list and can reset.

**What happens if the teacher's app closes mid-session?**
Check-ins already saved stay in the database. The broadcast stops, so students can't check in until the teacher starts a new session.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## Team and course

Built for **CS 312: Mobile Computing**, College of Informatics and Computing Sciences, Batangas State University, The National Engineering University (Alangilan Campus). Group 7, BSCS 3104.

| Member | Role |
|---|---|
| Dimatulac, John Joseph S. | Backend and Logic Developer |
| Verana, Stella Abigail L. | Interface Developer and Tester |

The interface follows the group's Figma design, adapted so that check-in uses Bluetooth instead of a QR scanner.

**License:** not chosen yet. This is an academic project.

<img src="docs/divider.svg" alt="" width="100%" height="6">

## References

- Android Developers. (n.d.). *AdvertiseSettings*. https://developer.android.com/reference/android/bluetooth/le/AdvertiseSettings
- Bluetooth Special Interest Group. (2024). *Core specification (amended) 5.4*. https://www.bluetooth.com/specifications/specs/core-specification-amended-5-4/
- M'Raihi, D., Machani, S., Pei, M., & Rydell, J. (2011). *TOTP: Time-based one-time password algorithm* (RFC 6238). https://doi.org/10.17487/RFC6238
- Krawczyk, H., Bellare, M., & Canetti, R. (1997). *HMAC: Keyed-hashing for message authentication* (RFC 2104). https://doi.org/10.17487/RFC2104

<p align="center"><sub>Presenz · Attendance, made simple.</sub></p>
