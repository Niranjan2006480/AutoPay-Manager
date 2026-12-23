/// Application-wide constants aligned with the existing Spring Boot backend and React UI.
class AppConstants {
  AppConstants._();

  static const String appName = 'AutoPay Manager';
  static const String appTagline = 'Smart Recurring Payments';
  static const String appVersion = '1.0.0';

  // Brand assets copied from frontend/public/brand/
  static const String emblemAsset = 'assets/brand/autopay-emblem.png';
  static const String fullLogoAsset = 'assets/brand/autopay-logo-full.png';

  // Security & session constants matching RestCsrfService / RestAuthSessionService
  static const String csrfHeaderName = 'X-CSRF-TOKEN';
  static const String secureCsrfTokenKey = 'autopay_csrf_token';
  static const String secureCsrfHeaderKey = 'autopay_csrf_header';
  static const int sessionTimeoutMinutes = 30;
  static const int maxPasswordLength = 72;

  // Payment methods matching React AddAutopayPage & AutopaysPage
  static const List<String> paymentMethods = [
    'UPI',
    'Credit Card',
    'Debit Card',
    'Bank Account',
    'Other',
  ];

  // API endpoints (all relative to ApiConfig.baseUrl)
  static const String csrfPath = '/api/auth/csrf';
  static const String registerPath = '/api/auth/register';
  static const String loginPath = '/api/auth/login';
  static const String logoutPath = '/api/auth/logout';

  static const String currentUserPath = '/api/users/me';

  static const String autopaysPath = '/api/autopays';
  static const String autopaysSummaryPath = '/api/autopays/summary';

  static const String transactionsPath = '/api/transactions';

  static const String remindersPath = '/api/reminders';
}
