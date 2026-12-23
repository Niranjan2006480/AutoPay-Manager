import 'package:flutter/foundation.dart';

/// Centralized API base URL and timeout configuration.
///
/// Pass the target backend URL at build/run time via `--dart-define`:
/// - Android Emulator (default in debug):
///   `flutter run` (defaults to `http://10.0.2.2:8080`, matching docker-compose)
/// - Physical Android device (same Wi-Fi):
///   `flutter run --dart-define=API_BASE_URL=http://<PC-LAN-IP>:8080`
/// - Production release build:
///   `flutter build apk --release --dart-define=API_BASE_URL=https://api.yourdomain.com`
///
/// Never hardcode `localhost` as the production backend URL.
class ApiConfig {
  ApiConfig._();

  static const String _envBaseUrl = String.fromEnvironment('API_BASE_URL');

  /// Default local development URL for Android emulator hitting Docker Compose (host :8080 -> container :8090).
  static const String defaultAndroidEmulatorUrl = 'http://10.0.2.2:8080';

  /// Resolved backend base URL with any trailing slash stripped.
  static String get baseUrl {
    final raw = _envBaseUrl.trim();
    if (raw.isNotEmpty) {
      return _normalize(raw);
    }

    if (kReleaseMode) {
      throw StateError(
        'API_BASE_URL must be provided via --dart-define for release builds '
        '(e.g. --dart-define=API_BASE_URL=https://api.example.com).',
      );
    }

    if (!kIsWeb && defaultTargetPlatform == TargetPlatform.android) {
      return defaultAndroidEmulatorUrl;
    }

    return 'http://localhost:8080';
  }

  /// Validates that production builds never accidentally use plain HTTP or localhost.
  static void validateForEnvironment() {
    final url = baseUrl;
    if (kReleaseMode) {
      final uri = Uri.tryParse(url);
      if (uri == null || uri.scheme.toLowerCase() != 'https') {
        throw StateError('Release builds require an HTTPS API_BASE_URL.');
      }
      final host = uri.host.toLowerCase();
      if (host == 'localhost' || host == '127.0.0.1' || host == '10.0.2.2') {
        throw StateError(
          'Release builds cannot target a local loopback address ($host).',
        );
      }
    }
  }

  static String get environmentLabel {
    if (kReleaseMode) return 'Production';
    if (_envBaseUrl.trim().isNotEmpty) return 'Custom Dev';
    return 'Local Emulator';
  }

  static const Duration connectTimeout = Duration(seconds: 15);
  static const Duration receiveTimeout = Duration(seconds: 20);
  static const Duration sendTimeout = Duration(seconds: 15);

  static String _normalize(String url) {
    var result = url;
    while (result.endsWith('/')) {
      result = result.substring(0, result.length - 1);
    }
    return result;
  }
}
