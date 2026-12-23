# AutoPay Manager — Mobile App Implementation Summary

This document summarizes the Flutter Android application implemented inside [`mobile/`](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/mobile) against the **existing** Spring Boot backend and MySQL database. No backend (`src/`) or React frontend (`frontend/`) files were modified.

---

## 1. Confirmed Architectural Decisions

| Decision | Implementation |
|---|---|
| State management | `provider` (`ChangeNotifierProvider` via `MultiProvider` in `main.dart`) |
| Theme | Light mode only, matching the existing React Royal Purple (`#33205E`), Vibrant Purple (`#7651C9`), and Soft Lavender (`#F2EFFB`) design system |
| Forgot Password | Honest informational screen ([forgot_password_screen.dart](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/mobile/lib/screens/auth/forgot_password_screen.dart)) explaining that backend recovery APIs are not implemented (no fake reset flow) |
| Existing backend & web | 100% untouched |
| Project location | Exclusively inside `mobile/` |
| Auth architecture | Exact backend match: `HttpSession` + persistent `JSESSIONID` cookie jar + `X-CSRF-TOKEN` in `FlutterSecureStorage` with rotation on login/register (no JWT) |

---

## 2. Directory Structure (`mobile/lib/`)

```text
mobile/
  assets/brand/
    autopay-emblem.png              # Copied from frontend/public/brand/
    autopay-logo-full.png           # Copied from frontend/public/brand/
  android/app/src/
    main/AndroidManifest.xml        # INTERNET + ACCESS_NETWORK_STATE + "AutoPay Manager" label
    debug/AndroidManifest.xml       # Debug-only networkSecurityConfig reference
    debug/res/xml/network_security_config.xml  # Cleartext HTTP allowed in debug only
  lib/
    main.dart                       # App entry point, MultiProvider, AuthGate, routes
    core/
      config/api_config.dart        # Centralized API_BASE_URL via --dart-define + release HTTPS guard
      constants/app_constants.dart  # Endpoints, payment methods, storage keys, limits
      theme/app_colors.dart         # Exact color tokens from frontend/src/styles/app.css
      theme/app_theme.dart          # Material 3 light ThemeData (Plus Jakarta Sans, Inter)
      utils/formatters.dart         # INR ₹ en_IN, ISO date parsing, monthly eq, reminder previews, TXN ref
      errors/api_exception.dart     # Maps Spring Boot ErrorResponse + network/timeout errors
    models/
      user_model.dart               # UserModel, AuthResponseModel
      subscription_model.dart       # SubscriptionModel, AutopaySummaryModel, AutopayRequestPayload, enums
      payment_model.dart            # PaymentModel, CreatePaymentPayload, TransactionStatus
      notification_model.dart       # NotificationModel, ReminderStatus
    services/
      api_service.dart              # Dio + PersistCookieJar + FlutterSecureStorage CSRF + interceptors
      auth_service.dart             # CSRF init, login, register, logout, getCurrentUser, updateProfile
      subscription_service.dart     # /api/autopays/** REST wrappers
      payment_service.dart          # /api/transactions/** REST wrappers
      notification_service.dart     # /api/reminders/** REST wrappers
    providers/
      auth_provider.dart            # Session restore, auth actions, expiry handling
      dashboard_provider.dart       # Summary + autopays + transactions + chart breakdowns
      subscription_provider.dart    # Autopay list, CRUD, pause/resume/cancel lifecycle
      payment_provider.dart         # Transaction ledger, autopay filter, record payment
      notification_provider.dart    # Reminder list, pending badge count, mark sent/cancel
    routes/app_routes.dart          # Named route constants
    widgets/
      common/
        brand_logo.dart
        status_badge.dart
        payment_method_badge.dart
        offline_banner.dart         # connectivity_plus live offline indicator
        state_views.dart            # Loading, Empty, Error, AlertBanner, ConfirmDialog, SnackBar
      dashboard/
        dashboard_widgets.dart      # HeroMonthlyCard, KpiMetricCard, BreakdownBarCard
      subscriptions/
        autopay_card.dart
        mandate_preview_card.dart
        record_payment_sheet.dart
    screens/
      splash/splash_screen.dart
      auth/
        login_screen.dart
        register_screen.dart
        forgot_password_screen.dart
      home_shell.dart               # 5-tab bottom NavigationBar + Calendar icon + Account menu
      dashboard/dashboard_screen.dart
      subscriptions/
        autopays_list_screen.dart
        autopay_detail_screen.dart
        add_edit_autopay_screen.dart
      payments/payment_history_screen.dart
      calendar/recurring_calendar_screen.dart
      notifications/reminders_screen.dart
      profile/profile_screen.dart
      settings/settings_screen.dart
  test/
    api_service_session_test.dart
    formatters_and_models_test.dart
    widget_test.dart
```

---

## 3. Authentication & CSRF Synchronization Details

Implemented in [api_service.dart](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/mobile/lib/services/api_service.dart):

- **Cookie persistence:** `PersistCookieJar` stored under `getApplicationSupportDirectory()/cookies` attached via `CookieManager` interceptor. Preserves `JSESSIONID` across app restarts within the server's 30-minute idle timeout.
- **CSRF storage:** `SecureCsrfTokenStore` backed by `FlutterSecureStorage` (Android Keystore). Never written to `SharedPreferences` or plain-text files.
- **Pre-flight CSRF initialization:** Before any `POST`, `PUT`, `PATCH`, or `DELETE`, if no token is cached, `fetchCsrfToken()` calls `GET /api/auth/csrf` (deduplicating concurrent calls).
- **CSRF rotation:** Any response containing a non-empty `csrfToken` string (specifically `/api/auth/login` and `/api/auth/register`) immediately updates memory and `FlutterSecureStorage`.
- **Stale CSRF recovery:** If an anonymous `/api/auth/*` call receives `403` containing `"CSRF"`, the client fetches a fresh token once and retries cleanly.
- **Session expiry (`401`):** Protected calls returning `401` clear both `CookieJar` and secure CSRF storage, clear all cached provider state, and notify `AuthProvider.handleSessionExpired()` to return the user to Login with a clear notice.
- **Logout cleanup:** `POST /api/auth/logout` executes with cookie + CSRF header, and a `finally` block always clears cookies and secure storage even if the server session had already expired.

---

## 4. Notable Implementation Notes

- **`google_fonts` v9 compatibility:** `google_fonts 9.0.0` exposes `material_ui` `TextTheme` on `*TextTheme()` helpers, so [app_theme.dart](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/mobile/lib/core/theme/app_theme.dart) constructs a standard Flutter `TextTheme` directly from `GoogleFonts.plusJakartaSans` and `GoogleFonts.inter`.
- **Business rules preserved in backend:** Monthly recurring totals on Dashboard come from `GET /api/autopays/summary`. Client-side `toMonthlyEquivalent` is used only for visual live preview/progress bars matching `AutopayService`.
- **No mock data in production screens:** All screens load directly from REST endpoints via services/providers. Test JSON fixtures exist solely under `mobile/test/`.
