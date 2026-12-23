import 'dart:io';

import 'package:cookie_jar/cookie_jar.dart';
import 'package:dio/dio.dart';
import 'package:dio_cookie_manager/dio_cookie_manager.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path_provider/path_provider.dart';

import '../core/config/api_config.dart';
import '../core/constants/app_constants.dart';
import '../core/errors/api_exception.dart';

/// Abstraction for secure CSRF token storage (enables clean unit testing).
abstract class CsrfTokenStore {
  Future<String?> readToken();
  Future<String?> readHeaderName();
  Future<void> write({required String token, required String headerName});
  Future<void> clear();
}

/// Production [CsrfTokenStore] backed by [FlutterSecureStorage] (Android Keystore encrypted).
class SecureCsrfTokenStore implements CsrfTokenStore {
  final FlutterSecureStorage _storage;

  SecureCsrfTokenStore([FlutterSecureStorage? storage])
      : _storage = storage ??
            const FlutterSecureStorage(
              aOptions: AndroidOptions(
                resetOnError: true,
              ),
            );

  @override
  Future<String?> readToken() =>
      _storage.read(key: AppConstants.secureCsrfTokenKey);

  @override
  Future<String?> readHeaderName() =>
      _storage.read(key: AppConstants.secureCsrfHeaderKey);

  @override
  Future<void> write({required String token, required String headerName}) async {
    await _storage.write(key: AppConstants.secureCsrfTokenKey, value: token);
    await _storage.write(
      key: AppConstants.secureCsrfHeaderKey,
      value: headerName,
    );
  }

  @override
  Future<void> clear() async {
    await _storage.delete(key: AppConstants.secureCsrfTokenKey);
    await _storage.delete(key: AppConstants.secureCsrfHeaderKey);
  }
}

/// Centralized Dio HTTP client implementing AutoPay Manager's exact backend security protocol:
/// - Server-side `HttpSession` via persistent `JSESSIONID` cookie jar (`dio_cookie_manager`)
/// - Session-bound `X-CSRF-TOKEN` persisted in `FlutterSecureStorage`
/// - Automatic CSRF fetch before state-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`)
/// - Automatic CSRF token rotation whenever auth responses include a fresh `csrfToken`
/// - Single retry on stale CSRF token for anonymous `/api/auth/` calls
/// - Global callback notification on `401` session expiration
/// - Full cookie + CSRF cleanup on logout/expiry
class ApiService {
  final Dio _dio;
  final CookieJar _cookieJar;
  final CsrfTokenStore _csrfStore;

  String? _cachedCsrfToken;
  String _csrfHeaderName = AppConstants.csrfHeaderName;
  Future<String>? _inFlightCsrfFetch;
  bool _initialized = false;

  /// Invoked when an authenticated endpoint returns HTTP 401 (expired/invalid session).
  VoidCallback? onSessionExpired;

  ApiService._({
    required this._dio,
    required this._cookieJar,
    required this._csrfStore,
  }) {
    _dio.interceptors.add(CookieManager(_cookieJar));
  }

  /// Creates the production [ApiService] with a persistent app-private cookie jar
  /// and Keystore-backed [SecureCsrfTokenStore].
  static Future<ApiService> create() async {
    ApiConfig.validateForEnvironment();

    final supportDir = await getApplicationSupportDirectory();
    final cookieDir = Directory('${supportDir.path}${Platform.pathSeparator}cookies');
    if (!cookieDir.existsSync()) {
      cookieDir.createSync(recursive: true);
    }

    final cookieJar = PersistCookieJar(
      ignoreExpires: false,
      storage: FileStorage(cookieDir.path),
    );

    final dio = Dio(
      BaseOptions(
        baseUrl: ApiConfig.baseUrl,
        connectTimeout: ApiConfig.connectTimeout,
        receiveTimeout: ApiConfig.receiveTimeout,
        sendTimeout: ApiConfig.sendTimeout,
        headers: const {'Accept': 'application/json'},
        responseType: ResponseType.json,
      ),
    );

    final service = ApiService._(
      dio: dio,
      cookieJar: cookieJar,
      csrfStore: SecureCsrfTokenStore(),
    );
    await service.init();
    return service;
  }

  /// Constructor for unit tests allowing an injected [Dio], [CookieJar], and [CsrfTokenStore].
  @visibleForTesting
  factory ApiService.forTesting({
    required Dio dio,
    required CookieJar cookieJar,
    required CsrfTokenStore csrfStore,
  }) {
    return ApiService._(
      dio: dio,
      cookieJar: cookieJar,
      csrfStore: csrfStore,
    );
  }

  /// Loads any previously persisted CSRF token from secure storage into memory.
  Future<void> init() async {
    if (_initialized) return;
    try {
      final token = await _csrfStore.readToken();
      final header = await _csrfStore.readHeaderName();
      if (token != null && token.isNotEmpty) {
        _cachedCsrfToken = token;
      }
      if (header != null && header.isNotEmpty) {
        _csrfHeaderName = header;
      }
    } catch (_) {
      // Secure storage unavailable or reset; client will fetch a fresh token.
      _cachedCsrfToken = null;
    }
    _initialized = true;
  }

  String? get cachedCsrfToken => _cachedCsrfToken;
  String get csrfHeaderName => _csrfHeaderName;

  /// Calls `GET /api/auth/csrf` (deduplicating concurrent calls) to initialize/sync the
  /// server `HttpSession` cookie (`JSESSIONID`) and session-bound CSRF token.
  Future<String> fetchCsrfToken() {
    final inFlight = _inFlightCsrfFetch;
    if (inFlight != null) return inFlight;

    final future = _doFetchCsrfToken();
    _inFlightCsrfFetch = future;
    future.whenComplete(() {
      if (identical(_inFlightCsrfFetch, future)) {
        _inFlightCsrfFetch = null;
      }
    });
    return future;
  }

  Future<String> _doFetchCsrfToken() async {
    try {
      final response = await _dio.get<dynamic>(AppConstants.csrfPath);
      final data = response.data;
      if (data is Map) {
        final token = data['csrfToken']?.toString() ?? '';
        final header = data['headerName']?.toString();
        if (token.isEmpty) {
          throw const ApiException(
            message: 'Server returned an empty security token.',
          );
        }
        await _persistCsrfToken(
          token,
          headerName:
              (header != null && header.isNotEmpty) ? header : _csrfHeaderName,
        );
        return token;
      }
      throw const ApiException(
        message: 'Failed to initialize security token.',
      );
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<void> _persistCsrfToken(String token, {String? headerName}) async {
    _cachedCsrfToken = token;
    if (headerName != null && headerName.isNotEmpty) {
      _csrfHeaderName = headerName;
    }
    await _csrfStore.write(token: token, headerName: _csrfHeaderName);
  }

  /// Clears both the persisted CSRF token and all stored session cookies (`JSESSIONID`).
  Future<void> clearSession() async {
    _cachedCsrfToken = null;
    _csrfHeaderName = AppConstants.csrfHeaderName;
    try {
      await _csrfStore.clear();
    } catch (_) {
      // Ignore secure storage delete failures during cleanup.
    }
    try {
      await _cookieJar.deleteAll();
    } catch (_) {
      // Ignore cookie jar delete failures during cleanup.
    }
  }

  Future<dynamic> get(
    String path, {
    Map<String, dynamic>? queryParameters,
    bool suppressSessionExpired = false,
  }) {
    return _request(
      'GET',
      path,
      queryParameters: queryParameters,
      suppressSessionExpired: suppressSessionExpired,
    );
  }

  Future<dynamic> post(
    String path, {
    Object? body,
    bool suppressSessionExpired = false,
  }) {
    return _request(
      'POST',
      path,
      body: body,
      suppressSessionExpired: suppressSessionExpired,
    );
  }

  Future<dynamic> put(
    String path, {
    Object? body,
    bool suppressSessionExpired = false,
  }) {
    return _request(
      'PUT',
      path,
      body: body,
      suppressSessionExpired: suppressSessionExpired,
    );
  }

  Future<dynamic> patch(
    String path, {
    Object? body,
    bool suppressSessionExpired = false,
  }) {
    return _request(
      'PATCH',
      path,
      body: body,
      suppressSessionExpired: suppressSessionExpired,
    );
  }

  Future<dynamic> delete(
    String path, {
    bool suppressSessionExpired = false,
  }) {
    return _request(
      'DELETE',
      path,
      suppressSessionExpired: suppressSessionExpired,
    );
  }

  Future<dynamic> _request(
    String method,
    String path, {
    Object? body,
    Map<String, dynamic>? queryParameters,
    bool suppressSessionExpired = false,
    bool isRetry = false,
  }) async {
    final upperMethod = method.toUpperCase();
    final isStateChanging = const {'POST', 'PUT', 'PATCH', 'DELETE'}.contains(
      upperMethod,
    );

    if (isStateChanging && (_cachedCsrfToken == null || _cachedCsrfToken!.isEmpty)) {
      await fetchCsrfToken();
    }

    final headers = <String, dynamic>{
      'Accept': 'application/json',
      if (body != null) 'Content-Type': 'application/json',
      if (isStateChanging && _cachedCsrfToken != null)
        _csrfHeaderName: _cachedCsrfToken,
    };

    try {
      final response = await _dio.request<dynamic>(
        path,
        data: body,
        queryParameters: queryParameters,
        options: Options(method: upperMethod, headers: headers),
      );

      final data = response.data;
      // Rotate CSRF token automatically when AuthController returns a fresh token on login/register.
      if (data is Map && data['csrfToken'] is String) {
        final rotated = (data['csrfToken'] as String).trim();
        if (rotated.isNotEmpty) {
          await _persistCsrfToken(rotated);
        }
      }
      return data;
    } on DioException catch (e) {
      final apiError = ApiException.fromDioException(e);

      // If an anonymous auth form hit a stale CSRF token (e.g. backend restarted),
      // refresh the token once and retry cleanly—matching React's apiClient.js.
      if (!isRetry && apiError.isCsrfError && path.startsWith('/api/auth/')) {
        await fetchCsrfToken();
        return _request(
          method,
          path,
          body: body,
          queryParameters: queryParameters,
          suppressSessionExpired: suppressSessionExpired,
          isRetry: true,
        );
      }

      // Notify app-level auth handler when an authenticated session expires (401).
      final isPublicAuthCall = path == AppConstants.loginPath ||
          path == AppConstants.registerPath ||
          path == AppConstants.csrfPath;
      if (apiError.isUnauthorized &&
          !isPublicAuthCall &&
          !suppressSessionExpired) {
        await clearSession();
        onSessionExpired?.call();
      }

      throw apiError;
    }
  }
}
