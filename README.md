# Munch — Android Food Tracker (Development Build)

Munch is a Kotlin Android application. This project currently contains the local account/login foundation, a live barcode scanner, and the Room database foundation for future food tracking.

## Implemented in this milestone

- Local account registration and login with salted password hashing.
- Preferences DataStore session restoration and logout.
- MVVM with XML layouts, ViewBinding, StateFlow, use cases, repository interfaces, and a manual `AppContainer`.
- Barcode scanning screen using CameraX and the bundled Google ML Kit barcode model.
- Runtime camera permission handling and live camera preview.
- UPC-A, UPC-E, EAN-8, EAN-13, and CODE-128 barcode recognition.
- Local scan history saved to Room and displayed in the scanner screen.
- Room food-product and food-log tables/DAOs ready for later nutrition lookup and meal logging.
- A non-destructive Room migration from database version 1 to version 2; existing accounts and profiles are retained.
- JVM unit tests and Android Room instrumentation tests.

**Current scanner boundary:** scanning currently decodes the barcode and saves its value and format locally. It does not yet call Open Food Facts or USDA, display product nutrition, or add a meal to the food log. Those are separate follow-up features. The food product and food log schema is in place for that work.

## Technology stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Android XML layouts and ViewBinding |
| Architecture | MVVM, repository pattern, use cases |
| Camera | CameraX 1.6.2 |
| Barcode recognition | Google ML Kit Barcode Scanning 17.3.0 (bundled model) |
| Local persistence | Room 2.8.5 / SQLite |
| Session | Preferences DataStore |
| Async work | Kotlin Coroutines and Flow |
| Dependency setup | Manual `AppContainer` |

The scanner uses the bundled ML Kit model, so the barcode model is included in the app rather than downloaded the first time a user scans. The camera permission is requested only when the scanner screen is opened. The app does not currently require Internet permission for these two actions.

## Android Studio setup

1. Open the `Munch` project folder in Android Studio.
2. Use JDK 17 or newer and install Android SDK platform 37 if it is not already installed.
3. Allow Gradle to sync and download the dependencies. The Gradle wrapper is included in `gradle/wrapper`.
4. Run the `app` configuration on a camera-enabled Android device or emulator.
5. Register a local account, open the main screen, and tap **Scan a food barcode**.
6. Grant camera access and position a supported product barcode inside the on-screen frame.
7. After a successful scan, verify that the barcode value and format appear and that the entry is listed under **Recent scans**.

A physical Android device is recommended for camera testing. An emulator must have a working virtual camera input to scan a real barcode.

## Useful Gradle commands

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

`connectedDebugAndroidTest` requires a running Android emulator or connected device. The Room instrumentation tests use an in-memory database and do not erase a user's app data.

## Room database version 2

The database file is `munch.db`. It contains:

- `users` and `profiles`: existing local account and profile data.
- `barcode_scans`: barcode value, recognized format, timestamp, and owning local user ID.
- `food_products`: ID-keyed packaged or generic food information, with an optional unique barcode and per-100-gram nutrition fields.
- `food_logs`: owning user ID, consumed-food snapshot, serving quantity, nutrient totals, meal type, and timestamp.

`MunchDatabase.MIGRATION_1_2` adds the new tables and indexes without dropping the original account/profile tables. Do not replace this with `fallbackToDestructiveMigration()`, because that would risk deleting existing local accounts and data.

## Current limitations and next work

- Barcode scanning records codes locally; it does not yet retrieve product details.
- Open Food Facts and USDA FoodData Central are not connected yet.
- Food product search, meal logging screens, calorie totals, and macro summaries are not yet wired into the UI.
- Data is stored locally and is not encrypted at rest. Android app backup is disabled in the manifest as in the original baseline.

The next logical step is to look up a scanned barcode through Open Food Facts, save the returned product in `food_products`, and then let the user select a serving and create a `food_logs` entry.

See `docs/ARCHITECTURE.md` and `docs/BARCODE_AND_ROOM_HANDOFF.md` for implementation details.
