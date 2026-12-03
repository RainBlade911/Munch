# Munch — Application Architecture

Version: 0.2 development milestone | Platform: Android / Kotlin

## Current implementation boundary

Munch currently includes local registration and login, a camera-based barcode scanner, local barcode scan history, and the Room schema needed for future product and meal tracking. It does not yet retrieve nutrition data from Open Food Facts or USDA, calculate daily calorie targets, or provide the food logging UI.

The Android UI uses XML layouts and ViewBinding, not Jetpack Compose. The code follows MVVM with StateFlow, domain use cases, repository interfaces, and a small manual dependency-injection container (`AppContainer`).

## Logical architecture

```mermaid
flowchart TB
  subgraph Presentation[Presentation — Activities, XML, ViewBinding]
    AuthActivity[AuthActivity / Login and Register Fragments] --> AuthVM[AuthViewModel]
    MainActivity[MainActivity] --> MainVM[MainViewModel]
    MainActivity --> ScannerActivity[BarcodeScannerActivity]
    ScannerActivity --> ScannerVM[BarcodeScannerViewModel]
    ScannerActivity --> CameraX[CameraX Preview and ImageAnalysis]
    CameraX --> MLKit[ML Kit Barcode Scanner]
  end

  subgraph Domain[Domain — Kotlin]
    AuthUC[Auth and Session Use Cases]
    RecordScan[RecordBarcodeScanUseCase]
    ObserveScans[ObserveRecentBarcodeScansUseCase]
    ScanContract[[BarcodeScanRepository]]
  end

  subgraph Data[Data — Room and Android]
    AuthRepo[RoomAuthRepository] --> AccountDao[AccountDao]
    ScanRepo[RoomBarcodeScanRepository] --> ScanDao[BarcodeScanDao]
    FoodDao[FoodDao]
    Room[(Room / SQLite: users, profiles, barcode_scans, food_products, food_logs)]
    AccountDao --> Room
    ScanDao --> Room
    FoodDao --> Room
    SessionRepo[DataStoreSessionRepository] --> DataStore[(Preferences DataStore)]
  end

  ScannerVM --> RecordScan
  ScannerVM --> ObserveScans
  RecordScan --> ScanContract
  ObserveScans --> ScanContract
  ScanRepo -. implements .-> ScanContract
  AuthVM --> AuthUC
  MainVM --> AuthUC
  AuthUC --> AuthRepo
  AuthUC --> SessionRepo
```

## Application architecture

The **View** consists of Android Activities and XML layouts. `AuthActivity` hosts the login and registration fragments, `MainActivity` displays the signed-in user's profile and opens the scanner, and `BarcodeScannerActivity` displays the camera preview, scan result, permission state, and recent scan history.

The **ViewModel** layer owns screen state and coordinates asynchronous work. `AuthViewModel` and `MainViewModel` handle the existing authentication flow. `BarcodeScannerViewModel` calls the barcode scan use cases and exposes a `StateFlow` containing the latest saved scan, recent history, and any save error. The Activity observes state and updates the ViewBinding views; it does not execute SQL.

The **Domain** layer contains the barcode scan model, repository contract, and two use cases. `RecordBarcodeScanUseCase` validates and normalizes the scanned value before recording it. `ObserveRecentBarcodeScansUseCase` exposes the recent scan history as a Flow. The domain layer does not depend on Room or CameraX.

The **Data** layer implements `BarcodeScanRepository` with `RoomBarcodeScanRepository`. It maps Room entities into domain models and performs insert work on `Dispatchers.IO`. `AppContainer` creates the Room database, repositories, and use cases. This keeps dependency construction in one place and follows the existing manual dependency-injection approach.

## Barcode scanning sequence

1. The user opens the scanner from the main screen.
2. `BarcodeScannerActivity` requests Android camera permission if it has not already been granted.
3. CameraX binds a `Preview` and an `ImageAnalysis` use case to the Activity lifecycle.
4. Each camera frame is passed to the bundled ML Kit barcode scanner on a single-thread executor. Analysis uses `STRATEGY_KEEP_ONLY_LATEST` so old frames do not build up in a queue.
5. The scanner is configured for UPC-A, UPC-E, EAN-8, EAN-13, and CODE-128 formats.
6. On the first valid result, camera use cases are unbound and the barcode value and format are sent to `BarcodeScannerViewModel`.
7. The ViewModel invokes `RecordBarcodeScanUseCase`; the repository inserts a `BarcodeScanEntity` into Room.
8. The screen displays the saved value and the latest scan history. The user can choose to scan another barcode.

The ML Kit bundled dependency is used so barcode recognition does not depend on a first-run model download. Camera permission is only needed while the scanner screen is in use.

## Room database

The database file is `munch.db`. Its current version is **2** and its tables are:

| Table | Purpose |
| --- | --- |
| `users` | Local usernames and salted password hashes. |
| `profiles` | Existing account profile fields. |
| `barcode_scans` | Owning user ID, barcode string, detected format, and scan timestamp. |
| `food_products` | ID-keyed packaged or generic food information, optional unique barcode, and nutrition per 100 grams. |
| `food_logs` | Owning user ID, food name snapshot, consumed quantity, nutrient totals, meal type, and timestamp. |

`BarcodeScanDao` inserts user-scoped scan history and exposes the latest 25 scans for that account as a Flow. `FoodDao` provides product upsert and barcode lookup, product search, food-log insertion, and time-window queries for food logs. The food product and food log DAOs establish the local persistence layer for the next nutrition-tracking milestone; they are not yet connected to a product API or meal-entry screen.

`MunchDatabase.MIGRATION_1_2` creates the three new tables and their indexes. It leaves the existing `users` and `profiles` tables untouched, preserving accounts created with database version 1. The application registers this migration in `AppContainer`; no destructive fallback is configured.

## External services and permissions

The scanner currently runs on-device using CameraX and bundled ML Kit. It does not make a network request and the current manifest does not request Internet permission. Open Food Facts and USDA FoodData Central remain planned integrations, not implemented dependencies. When added, those APIs should be called through a repository/data-source layer and their returned products cached in `food_products`.

The manifest declares `android.permission.CAMERA` and marks camera hardware as optional. The runtime permission request is made from the scanner Activity. Existing Android backup behavior remains disabled. The local Room database is not encrypted at rest, and the account system is device-local rather than remote identity authentication.

## Testing

- Existing JVM unit tests continue to cover authentication validation, use cases, password hashing, and measurement conversion.
- `AccountDaoInstrumentedTest` continues to verify account/profile persistence.
- `FoodDatabaseInstrumentedTest` verifies user-scoped barcode history, packaged and generic food product upsert/lookup, and food-log persistence against an in-memory Room database.
- `MunchDatabaseMigrationTest` validates the version 1 to version 2 Room migration and confirms existing accounts/profiles are retained.
- Camera recognition should be manually verified on a camera-enabled Android device or emulator because the scanner depends on a live camera feed.

Recommended commands:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Next development milestone

The next step is to add an Open Food Facts lookup for a scanned barcode, map the response into `FoodProductEntity`, allow manual correction when a product is missing or incomplete, and build the food details/meal-entry UI on top of `FoodDao`. USDA FoodData Central can then support generic-food search. Daily calorie and macronutrient summaries should be added after meal entries can be created reliably.
