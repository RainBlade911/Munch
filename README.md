# Munch — Login and Registration Baseline (Milestone 1)

An offline-first Kotlin Android app based on the structure of
[RainBlade911/Munch](https://github.com/RainBlade911/Munch) and the provided
*Munch Technical Design Document* (November 16, 2026).

## What's working in this milestone

- New local account with username, password, age, sex, weight (pounds in the UI; kilograms internally), and goal.
- Input validation and duplicate-username handling.
- Salted password hashing; no plaintext passwords saved.
- Room persistence for users and profiles; Preferences DataStore for session.
- Session restoration after app restart, protected MainActivity, and logout.
- MVVM / StateFlow / use cases / repository interfaces, with explicit composition root.
- JVM unit tests and an Android Room integration test.
- Architecture diagram and design notes under `docs/`.

No camera, barcode, food logging, remote API, calorie target, or profile editing yet.
TDD sections 1.2, 16 and 17 are deferred. This is a local-account demo, not secure
server-backed identity authentication.

## Android Studio setup and Pixel 6

1. Open the root `Munch_Login_Milestone` directory in recent Android Studio.
2. Allow Gradle to install dependencies and SDK platform **37** (original starter target).
   Java/Gradle JDK **17 or newer** is required; Gradle 9.6.0 is configured.
3. **Gradle wrapper binary note:** the repository's original
   `gradle/wrapper/gradle-wrapper.jar` could not be fetched into the archive.
   Copy that binary (and optionally official `gradlew` / `gradlew.bat`) from your
   cloned original repository if Android Studio reports an absent wrapper.
   The archive includes the original `gradle-wrapper.properties`.
4. Choose **Tools > Device Manager > Create Device > Phone > Pixel 6**.
5. Select an installed Google APIs x86_64 / arm64 API 35, 36, or 37 image.
6. Run the app configuration. Package ID is still **`com.example.munch`**.
7. Tap **New here? Create an account**, fill the required fields, register.
8. Verify main screen, log out, log in again, then force-stop/relaunch to test session restoration.

If the starter Git checkout is available, copying this milestone's `app`, `gradle/libs.versions.toml`,
root Gradle files and `docs` into your checkout **while keeping the official wrapper binary**
is preferable to replacing your repository history.

## Tests

- `./gradlew testDebugUnitTest` — registration validation, use case seams, salted hashing.
- `./gradlew connectedDebugAndroidTest` — Room in-memory data integrity on the Pixel 6 emulator.
- `./gradlew assembleDebug` — local debug APK, when Android SDK and dependencies exist.

Room schema export is configured at `app/schemas` and will populate after the first
Gradle compile. No destructive Room migration strategy is enabled. When you change
schema in the next milestone, write a migration and increment the DB version.

## Engineering decisions to discuss before extending

1. The TDD recommends **Hilt**; a small **manual AppContainer** is used for this milestone,
   keeping dependency inversion and all constructor seams. Replace with Hilt when approved.
2. The user explicitly requested six fields. A **display name, height and activity level**
   are not collected, so the app deliberately **does not calculate calorie targets**.
3. Ages under 18 can register but will not receive a target/deficit plan when the
   calculation feature is added. No target generation exists in this milestone.
4. Usernames are canonicalized to lowercase; they are unique per device. Weight uses lbs in forms and profile displays; `WeightConverter` keeps domain/Room values in kg. Registration passwords must contain 5–20 characters.
5. Security boundaries: the session is local, Room is not encrypted, backups are disabled,
   and there is no backend or remote verification.

## Baseline note and build verification

The supplied GitHub repository was inspected through its public file views:
`app/build.gradle.kts`, `MainActivity.kt`, `activity_main.xml`, `AndroidManifest.xml`,
version catalog, Gradle wrapper properties, and root Gradle settings. This project
retains the original namespace/application ID, Gradle/AGP versions, SDK levels,
Java/Kotlin Android layout approach, and a `MainActivity` entry point (now protected).
A full git clone could not be downloaded in this build environment, so this is a
**reconstructed extension based on the inspected starter**, not a byte-for-byte
checkout. An Android SDK/emulator and Gradle dependencies are not available here;
**the project has not been built or run on a Pixel 6 in this environment.** The supplied
source should be verified in Android Studio before calling the milestone release-ready.

See `docs/ARCHITECTURE.md`, `docs/architecture.svg` and `docs/architecture.png`.

## Login and registration update

The baseline environment note above describes the original archive. The updated project
was built successfully in Android Studio; see `docs/LOGIN_REGISTRATION_HANDOFF.md`
for current test results, changed files, unit conventions, and the one-time Pixel 6 reset.
No reset runs at startup. To intentionally erase development accounts again, verify
`adb -s emulator-5554 emu avd name` reports `Pixel_6`, then run
`adb -s emulator-5554 shell pm clear com.example.munch`. This removes all Munch
accounts, profiles, and DataStore sessions on that emulator only.
