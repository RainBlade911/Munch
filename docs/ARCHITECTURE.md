# Munch — Authentication Milestone Architectural Design

Version: 0.1 | Source: Technical Design Document (TDD), 16 November 2026 | Module: Android Kotlin

## Design boundary

This milestone implements only on-device user account creation, username/password login,
profile collection (age, sex, weight entered/displayed in pounds, and goal), session restoration, local
logout, and a protected placeholder MainActivity. This deliberately does **not** implement
calorie calculations, barcode scanning, food storage/logging, remote APIs, or full wizard.
TDD sections 1.2, 16, and 17 are deferred as requested.

The attached `architecture.png` / `architecture.svg` is a box-and-arrow architecture
in the same spirit as the provided T.A.C.O. reference image. The architecture is Munch-specific,
not a copy of that unrelated system.

## Logical architecture

```mermaid
flowchart TB
  subgraph Presentation[Presentation — Android XML plus ViewBinding]
    direction LR
    AuthActivity[AuthActivity] --> LoginFragment[LoginFragment]
    AuthActivity --> RegisterFragment[RegisterFragment]
    AuthActivity --> AuthVM[AuthViewModel — StateFlow]
    MainActivity[MainActivity] --> MainVM[MainViewModel — StateFlow]
  end

  subgraph Domain[Domain — pure Kotlin]
    direction LR
    LoginUC[LoginUseCase]
    RegisterUC[RegisterUseCase]
    SessionUC[GetSignedInAccountUseCase]
    LogoutUC[LogoutUseCase]
    Validation[RegistrationValidator]
    AuthInterface[[AuthRepository]]
    SessionInterface[[SessionRepository]]
  end

  subgraph Data[Data — Android implementations]
    direction LR
    RoomAuth[RoomAuthRepository] --> Dao[AccountDao]
    Dao --> Room[(Room: users / profiles)]
    RoomAuth --> Hasher[PBKDF2 PasswordHasher]
    DataStoreSession[DataStoreSessionRepository] --> DataStore[(Preferences DataStore)]
  end

  AuthVM --> LoginUC
  AuthVM --> RegisterUC
  AuthVM --> SessionUC
  MainVM --> SessionUC
  MainVM --> LogoutUC
  RegisterUC --> Validation
  LoginUC --> AuthInterface
  RegisterUC --> AuthInterface
  SessionUC --> AuthInterface
  LoginUC --> SessionInterface
  RegisterUC --> SessionInterface
  SessionUC --> SessionInterface
  LogoutUC --> SessionInterface
  RoomAuth -. implements .-> AuthInterface
  DataStoreSession -. implements .-> SessionInterface
```

## Responsibilities

| Component | One responsibility | Dependency |
| --- | --- | --- |
| AuthActivity | Hosts auth NavHost and handles authenticated Intent transition | AuthViewModel |
| LoginFragment / RegisterFragment | Input fields, localized errors, navigation, rendering | AuthViewModel |
| AuthViewModel | Immutable UI state, asynchronous requests, single-use navigation events | Use cases |
| MainActivity / MainViewModel | Verify account hand-off, show saved profile, log out | Use cases |
| RegisterUseCase | Validate, register, open session | AuthRepository, SessionRepository, RegistrationValidator |
| LoginUseCase | Authenticate and open session | AuthRepository, SessionRepository |
| GetSignedInAccountUseCase | Validate session against real user row | Repositories |
| RoomAuthRepository | Database credential checks and entity mapping | AccountDao, PasswordHasher |
| DataStoreSessionRepository | Save/read/clear selected local user ID | DataStore |
| AppContainer | Construct dependency graph in one place | Android application context |

## Sequence: new account

```mermaid
sequenceDiagram
    actor User
    participant F as RegisterFragment
    participant VM as AuthViewModel
    participant UC as RegisterUseCase
    participant Repo as AuthRepository
    participant DB as Room/AccountDao
    participant Session as SessionRepository
    participant Main as MainActivity
    User->>F: username, password, age, sex, weight, goal
    F->>VM: register(input)
    VM->>UC: invoke(input)
    UC->>UC: RegistrationValidator
    UC->>Repo: register(input)
    Repo->>Repo: salt and PBKDF2 hash password
    Repo->>DB: createAccount (transaction)
    DB-->>Repo: userId
    Repo-->>UC: Account
    UC->>Session: signIn(userId)
    UC-->>VM: Success(Account)
    VM-->>F: SignedIn event (collected by Activity)
    F-->>Main: AuthActivity Intent extras
    Main->>Session: read and verify userId
    Main-->>User: show saved account profile
```

## Sequence: login / restore

`AuthActivity` launches `GetSignedInAccountUseCase` to restore a valid session.
No stored session shows `LoginFragment`. `LoginFragment` submits username and password;
`LoginUseCase` verifies a per-user salted slow hash, and a successful check sets DataStore
userId. `AuthActivity` starts `MainActivity` with `EXTRA_USER_ID` and `EXTRA_FIRST_NAME`
(the username is used as the first-name fallback until first-name capture is implemented).
`MainActivity` independently verifies the `EXTRA_USER_ID` is identical to DataStore's
current userId and that an actual profile exists. Logout removes the session.

## SOLID application

- **Single responsibility**: views render; ViewModels coordinate state; use cases own
  individual rules; persistence and hashing are isolated in the data layer.
- **Open/closed**: add future profile attributes and source adapters without rewriting screens.
- **Liskov substitution**: fake AuthRepository and SessionRepository implementations are used
  in JVM tests; later server-backed implementations can adhere to the same contracts.
- **Interface segregation**: account operations and session operations use separate interfaces.
- **Dependency inversion**: use cases rely on domain interfaces, not Room or DataStore.

**Proposed architectural trade-off for this baseline:** the TDD recommends Hilt; this
milestone keeps the exact separation but uses a single explicit `AppContainer` for DI to
minimize build/code-generation complexity. Swapping the composition root for Hilt is
isolated. Get team agreement before expanding this design.

## Measurement and registration policy

`WeightConverter` is a pure domain utility: pounds × 0.45359237 = kilograms;
kilograms ÷ 0.45359237 = pounds. RegisterFragment parses input and calls the utility
before constructing metric RegistrationInput; MainActivity calls the inverse for
localized one-decimal display. No storage rounding is performed. Account,
RegistrationInput, repositories, and ProfileEntity retain weightKg. The validator
retains inclusive 20–500 kg bounds (approximately 44.1–1102.3 lbs).

RegistrationValidator enforces inclusive 5–20 character passwords via RegisterUseCase
before repository/session writes. Login does not apply registration length rules,
so pre-existing credentials remain usable. PBKDF2 and persistence are unchanged.
See LOGIN_REGISTRATION_HANDOFF.md for verification and the manual development reset.

## Local persistence and security

`UserEntity(id, username UNIQUE, passwordHash, salt, hashIterations, createdAt)` and
`ProfileEntity(userId PK/FK, age, sex, weightKg, goal, displayName?, heightCm?,
activityLevel?, dailyKcalTarget?)` are stored in Room. The latter nullable fields are
only schema extension points, not implemented UI. A single DataStore key persists the
active user ID. Both tables are excluded from Android Auto Backup by disabling backups.
No extra permissions are requested. This is not remote identity authentication and does
not provide cloud access control or encrypted-at-rest database storage.

PBKDF2-HMAC-SHA256 uses a cryptographic random 128-bit salt, 600,000 iterations,
256-bit output and constant-time comparison. There is no plaintext password column.
All database and hashing work is called from a `Dispatchers.IO` repository context.

## Expected application behavior

| Case | Expected result |
| --- | --- |
| Fresh install | Login screen with option to register |
| Valid new account | User and profile persisted, session recorded, MainActivity greeting |
| Invalid field | TextInputLayout shows field error, nothing persisted |
| Repeated username | Friendly unique-name error |
| Wrong credentials | Generic incorrect username/password error |
| App relaunch after success | Existing account restored |
| Log out | DataStore session cleared, login screen shown |
| Returning user | Existing credentials work offline |
| Age younger than 18 | Registration allowed, no calorie plan or deficit advice created |

## TDD mapping and changes for this milestone

| TDD section | Treatment |
| --- | --- |
| 3.2–3.4 Architecture | MVVM, repository interfaces, domain use cases; manual DI temporary |
| 4 Activity boundary | AuthActivity and MainActivity, Intent extras for account ID/name |
| 4.2 Onboarding | Condensed to the six explicit fields; full wizard deferred |
| 5.1 User/Profile Room | Implemented; future fields reserved as nullable |
| 5.2 DataStore | Implemented current user ID only |
| 6.1 Login/security | Implemented: salted hashes, validation, local session |
| 6.2 Calculations | Deferred; no calorie target without height/activity level |
| 8 Coroutines/Flow | Implemented via viewModelScope, StateFlow, Channel and lifecycle collection |
| 9 SOLID | Implemented through explicit interfaces and injection |
| 10 Security | Offline, disabled backups, no credentials in logs, no remote auth |
| 11 Material 3 | XML, ViewBinding, TextInputLayout, scroll forms |
| 13 Testing | Domain/hash unit tests and Room in-memory instrumentation test |
| 1.2, 16, 17 | Explicitly out of scope |

## Proposed next milestone (not implemented)

A separate display name, height (cm), activity level, nutrition-target interface,
full multi-step onboarding wizard, and Hilt modules should be agreed on before
implementing any food/calorie functionality. No daily calories are generated now.
