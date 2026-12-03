# Munch Development Handoff Summary

Date: 2026-11-16. Scope: local registration/login requirements and a one-time development reset.

## Files created

- `app/src/main/java/com/example/munch/domain/measurement/WeightConverter.kt`: pure Kotlin domain utility with documented exact conversion factor, pounds × 0.45359237 = kilograms; inverse for display. No rounding before storage.
- `app/src/test/java/com/example/munch/domain/measurement/WeightConverterTest.kt`: known-value forward/inverse conversion, round trip, and pounds validated through existing metric bounds, including non-finite and out-of-range values.
- `docs/LOGIN_REGISTRATION_HANDOFF.md`: this report.

## Files edited

- `app/src/main/java/com/example/munch/domain/validation/RegistrationValidator.kt`: inclusive registration password policy changed from 12–128 to 5–20 Kotlin String characters, with a comment explaining domain enforcement.
- `app/src/main/java/com/example/munch/ui/auth/RegisterFragment.kt`: parses pounds and delegates conversion to WeightConverter before constructing RegistrationInput.weightKg. Arithmetic is isolated in the utility.
- `app/src/main/java/com/example/munch/ui/main/MainActivity.kt`: converts Account.weightKg to pounds before localized one-decimal profile display; documents that display rounding does not alter storage.
- `app/src/main/res/values/strings.xml`: pounds label, pounds validation error, 5–20 password helper/error, pounds profile format; unused weight_kg_display resource renamed weight_lbs_display. Source search found no callers of the old resource.
- `app/src/test/java/com/example/munch/domain/validation/RegistrationValidatorTest.kt`: short-password case now uses four characters; tests every valid length 5–20 and rejects 21 characters.
- `app/src/test/java/com/example/munch/domain/usecase/AuthUseCasesTest.kt`: tests rejection at 4/21 before repository/session writes and acceptance at 5/20; fake repository counts registration calls.
- `app/src/androidTest/java/com/example/munch/data/local/AccountDaoInstrumentedTest.kt`: saves converted 180 lbs through Room and checks stored 81.6466266 kg and inverse conversion, alongside existing transactional assertions.
- `README.md`: updated units/password contract, linked report and manual emulator reset instructions; clarified that the old archive's unbuilt-environment note is historical.
- `docs/ARCHITECTURE.md`: documented UI/domain unit boundary, domain validation, compatibility and reset report.

No source files were deleted or moved. No Gradle dependencies were added, removed or updated.

## Architecture and database

MVVM, StateFlow, repository interfaces and use-case orchestration remain unchanged.
RegisterUseCase already calls RegistrationValidator before register/signIn, so the new
length policy is enforced outside the UI. ViewModels and production use cases needed
no edits. RoomAuthRepository, DataStoreSessionRepository, entities, DAOs, database
version/schema and DI remain unchanged. No migration is required.

RegistrationInput.weightKg, Account.weightKg and ProfileEntity.weightKg remain kilograms.
The existing valid range is inclusive 20–500 kg, approximately 44.0924524–1102.3113109 lbs.
The error deliberately says "approximately 44.1 and 1102.3 lbs"; displayed endpoints are
rounded and do not redefine the domain bounds. Invalid/unparseable input remains null
and fails domain validation; NaN/infinity also fail. Display uses one decimal.

PBKDF2 salt, iterations, hashing and verification are untouched. Login does not apply
the new registration length limits, so existing accounts on other installations can
still log in with their old passwords. String length follows Kotlin UTF-16 code-unit
semantics, consistent with the original implementation.

## One-time Pixel 6 reset

Started the existing Pixel_6 AVD and confirmed its identity using:

```powershell
adb -s emulator-5554 emu avd name
adb -s emulator-5554 shell pm clear com.example.munch
```

AVD identity returned Pixel_6 and pm clear returned Success. This clears all app-private
Room accounts/profiles and Preferences DataStore sessions for Munch on that emulator,
not other apps or devices. The updated app was deployed and the login screen was
observed. No destructive reset code was added to application startup.

A temporary account named munch_lbs_test was created only for verification.
Its final removal and final check results are recorded below.

## Verification evidence

- Android Studio Gradle build: :app:testDebugUnitTest and :app:assembleDebug succeeded; 22 JVM tests passed, none failed or skipped.
- Pixel 6/API 37: existing Room instrumented test passed before extension.
- Actual UI: new registration shows "Use 5 to 20 characters" and "Current weight (lbs)".
- Actual UI: registered munch_lbs_test using a five-character test password, age 30, Male, 180 lbs, Stay healthy. MainActivity displayed Weight: 180.0 lbs.
- Actual process restart: adb force-stop followed by launch of AuthActivity restored the same account and 180.0 lbs, verifying Room/DataStore persistence across process death.
- Actual UI: logout showed login; login with the newly registered credentials returned to the same profile.
- Password rejection at 4/21 and acceptance for every length 5–20 are covered by JVM tests. Not every boundary was manually repeated in the UI.
- Final combined :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest invocation succeeded. The extended Room test passed on emulator-5554 (1 passed, no failed Android tests).
- The instrumentation runner removed the target package during cleanup: the first cleanup pm clear returned Failed and launch reported Activity does not exist. Redeployment succeeded; a subsequent pm clear returned Success and launch showed Welcome back with empty login fields. Both the old account and temporary verification account/session are removed. The updated app remains installed, ready for fresh registration.
- Reading generated test XML was blocked by IDE AI exclude policies; test counts above come from Android Studio Gradle tool results.
- Initial direct gradlew.bat command failed because java was absent from shell PATH. Android Studio's Gradle tool successfully built/tested the project without environment or dependency changes.
- Git executable was unavailable on shell PATH, so git diff/status could not be used. The file list above records this task's edits; pre-existing changes were not reverted.

## Compatibility and follow-up

Future calorie calculations should consume weightKg directly. Future profile edit screens
should use WeightConverter at input/display boundaries and avoid converting metric data
twice. At the time of this authentication handoff, barcode scanning and food tracking were deferred; see `BARCODE_AND_ROOM_HANDOFF.md` for the later scanner/database milestone. No nutrition calculations or profile editing were introduced in this authentication milestone. Existing metric data needs
no migration and displays in pounds automatically.

The normal persistence behavior remains intact. The development reset erases every
Munch account on the selected emulator, so repeat it only intentionally. A force-stop
restart was tested; device reboot persistence and exhaustive UI validation combinations
were not tested. No known implementation defect was observed during the checks above.
