# AutoPay Manager — Mobile Testing Report

## 1. Environment & Verification Summary

- **Flutter SDK:** `3.47.1` (`stable`), Dart `3.13.1`
- **Java JDK:** Microsoft OpenJDK `17.0.20`
- **Android Build:** Debug APK built cleanly (`assembleDebug` — 58.0s)
- **Live Docker Backend:** Docker Desktop daemon was **not running** during this session (`npipe:////./pipe/dockerDesktopLinuxEngine` unavailable)
- **Connected Android Devices / Emulators:** None attached (`adb devices` returned empty)

---

## 2. Automated Verification Results

### 2.1 Static Analysis (`flutter analyze`)

- **Command:** `cd mobile && flutter analyze`
- **Initial run:** 5 issues found (fixed immediately):
  1. `google_fonts` v9 `TextTheme` return type mismatch in `lib/core/theme/app_theme.dart` → resolved by constructing Flutter `TextTheme` directly with `GoogleFonts.plusJakartaSans` and `GoogleFonts.inter`.
  2. `prefer_initializing_formals` lint infos in `lib/services/api_service.dart` → switched `ApiService._` to initializing formals.
  3. Invalid `const` expression in `lib/widgets/subscriptions/mandate_preview_card.dart` → removed `const` from `Expanded`.
- **Re-run result:** **`No issues found! (ran in 13.5s)`** — exit code `0`.

### 2.2 Unit & Widget Tests (`flutter test`)

- **Command:** `cd mobile && flutter test`
- **Result:** **13 / 13 tests passed** (`All tests passed!`, exit code `0`).

| Test File | Test Case | Status |
|---|---|---|
| `test/api_service_session_test.dart` | Fetches CSRF + cookie before POST, rotates token on login, and clears on logout | Passed |
| `test/api_service_session_test.dart` | Retries once on stale CSRF token during `/api/auth/login` | Passed |
| `test/api_service_session_test.dart` | Clears session and fires `onSessionExpired` callback on `401` | Passed |
| `test/formatters_and_models_test.dart` | Formats INR with `en_IN` grouping (`₹0.00`, `₹649.00`, `₹1,25,000.50`) | Passed |
| `test/formatters_and_models_test.dart` | Computes monthly equivalent matching `AutopayService` | Passed |
| `test/formatters_and_models_test.dart` | Parses ISO dates without timezone shift | Passed |
| `test/formatters_and_models_test.dart` | Generates `TXN-YYYYMMDD-XXXX` reference format | Passed |
| `test/formatters_and_models_test.dart` | Previews 7d, 1d, and 0d reminder milestones | Passed |
| `test/formatters_and_models_test.dart` | Parses `UserModel` and `AuthResponseModel` | Passed |
| `test/formatters_and_models_test.dart` | Parses `SubscriptionModel` & `AutopaySummaryModel` | Passed |
| `test/formatters_and_models_test.dart` | Parses `PaymentModel` and `CreatePaymentPayload` | Passed |
| `test/widget_test.dart` | Unauthenticated startup opens Login and shows honest Forgot Password notice | Passed |
| `test/widget_test.dart` | Authenticated session loads Dashboard and bottom nav on compact Android screen (`360×640`) | Passed |

### 2.3 Android Debug APK Build (`flutter build apk --debug`)

- **Command:** `cd mobile && flutter build apk --debug`
- **Result:** **Succeeded** (`√ Built build\app\outputs\flutter-apk\app-debug.apk`, Gradle `assembleDebug` in `58.0s`, exit code `0`).

---

## 3. Code Coverage vs. Required Test Checklist

| # | Scenario | Automated Status | Live E2E Status |
|---|---|---|---|
| 1 | Registration & login (CSRF fetch + rotation) | Verified in `api_service_session_test.dart` | Pending live backend |
| 2 | Authentication persistence (`PersistCookieJar` + `FlutterSecureStorage`) | Implemented & wired; cookie jar tested in memory | Pending emulator/device |
| 3 | Logout & cookie/CSRF cleanup | Verified in `api_service_session_test.dart` | Pending live backend |
| 4 | Dashboard data loading (`summary`, `autopays`, `transactions`) | Verified via widget test + mocked Dio adapter | Pending live backend |
| 5 | Subscription creation | Model/payload + form validation implemented | Pending live backend |
| 6 | Subscription editing & reminder resync | Implemented via `PUT /api/autopays/{id}` | Pending live backend |
| 7 | Subscription deletion (permanent soft-cancel with confirmation dialog) | Implemented via `DELETE /api/autopays/{id}` | Pending live backend |
| 8 | Payment history & recording | Model/payload + sheet + filter implemented | Pending live backend |
| 9 | API error handling (`ErrorResponse`, timeouts, network errors) | Implemented in `ApiException` & `ErrorStateView` | Pending live backend |
| 10 | Expired session (`401`) handling | Verified in `api_service_session_test.dart` | Pending live backend |
| 11 | Poor/offline internet connectivity | `OfflineBanner` + Dio timeouts + Retry UX | Pending device airplane mode |
| 12 | Different Android screen sizes | Verified `360×640` compact viewport widget test without overflow | Pending multi-device visual check |
| 13 | Web-to-mobile data synchronization | Shared backend endpoints confirmed 1:1 | Pending running Docker stack |
| 14 | Mobile-to-web data synchronization | Shared backend endpoints confirmed 1:1 | Pending running Docker stack |

---

## 4. Recommended Manual Live E2E Steps

Once Docker Desktop and an Android emulator/device are started:

1. Start the full stack: `docker compose up -d --build` (web at `http://localhost:3001`, API at `http://localhost:8080`).
2. Run Flutter: `cd mobile && flutter run` (emulator) or `flutter run --dart-define=API_BASE_URL=http://<PC-LAN-IP>:8080` (device).
3. Register a new account in Flutter → confirm the same account signs in on `http://localhost:3001`.
4. Create an autopay in Flutter → verify it appears (with 7d/1d/0d reminders) on the React web app.
5. Edit, pause, resume, and record a `SUCCESSFUL` payment on the React web app → pull-to-refresh in Flutter and verify `lastPaymentDate` updates while `nextPaymentDate` stays unchanged.
6. Cancel a mandate in Flutter (via confirmation dialog) → verify status is `CANCELLED` on web and cannot be resumed.
7. Force-stop and reopen the app within 30 minutes → confirm session persists via `JSESSIONID` cookie.
8. Toggle airplane mode → confirm `OfflineBanner` and retry UX appear cleanly.
9. Sign out → confirm cookies and CSRF token are cleared and protected screens redirect to Login.

---

## 5. Untouched Existing Code Verification

`git status --short` confirms **zero** edits to `src/`, `frontend/`, `pom.xml`, `Dockerfile`, or `docker-compose.yml`. All new work lives exclusively under `mobile/` and the five `MOBILE_*.md` documentation files.
