import 'dart:convert';
import 'dart:typed_data';

import 'package:autopay_manager_mobile/core/errors/api_exception.dart';
import 'package:autopay_manager_mobile/services/api_service.dart';
import 'package:autopay_manager_mobile/services/auth_service.dart';
import 'package:cookie_jar/cookie_jar.dart';
import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';

class _InMemoryCsrfStore implements CsrfTokenStore {
  String? token;
  String? headerName;

  @override
  Future<void> clear() async {
    token = null;
    headerName = null;
  }

  @override
  Future<String?> readHeaderName() async => headerName;

  @override
  Future<String?> readToken() async => token;

  @override
  Future<void> write({required String token, required String headerName}) async {
    this.token = token;
    this.headerName = headerName;
  }
}

typedef _Handler = ResponseBody Function(RequestOptions options);

class _FakeHttpClientAdapter implements HttpClientAdapter {
  final _Handler handler;
  final List<RequestOptions> recordedRequests = [];

  _FakeHttpClientAdapter(this.handler);

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    recordedRequests.add(options);
    return handler(options);
  }

  @override
  void close({bool force = false}) {}
}

ResponseBody _jsonResponse(
  Map<String, dynamic> data, {
  int statusCode = 200,
  Map<String, List<String>>? headers,
}) {
  return ResponseBody.fromString(
    jsonEncode(data),
    statusCode,
    headers: {
      Headers.contentTypeHeader: ['application/json'],
      ...?headers,
    },
  );
}

void main() {
  test('fetches CSRF + cookie before POST, rotates token on login, and clears on logout',
      () async {
    final store = _InMemoryCsrfStore();
    final jar = CookieJar();
    int csrfCalls = 0;

    final adapter = _FakeHttpClientAdapter((options) {
      if (options.path == '/api/auth/csrf') {
        csrfCalls++;
        return _jsonResponse(
          {
            'csrfToken': 'csrf-initial',
            'headerName': 'X-CSRF-TOKEN',
          },
          headers: {
            'set-cookie': ['JSESSIONID=SESSION_ANON; Path=/; HttpOnly'],
          },
        );
      }

      if (options.path == '/api/auth/login') {
        expect(options.headers['X-CSRF-TOKEN'], 'csrf-initial');
        expect(options.headers['cookie'], contains('JSESSIONID=SESSION_ANON'));
        return _jsonResponse(
          {
            'message': 'Login successful',
            'csrfToken': 'csrf-rotated',
            'user': {
              'id': 10,
              'fullName': 'Ananya Sharma',
              'email': 'ananya@example.com',
              'createdAt': '2026-11-01T10:00:00',
            },
          },
          headers: {
            'set-cookie': ['JSESSIONID=SESSION_AUTH; Path=/; HttpOnly'],
          },
        );
      }

      if (options.path == '/api/auth/logout') {
        expect(options.headers['X-CSRF-TOKEN'], 'csrf-rotated');
        expect(options.headers['cookie'], contains('JSESSIONID=SESSION_AUTH'));
        return _jsonResponse({'message': 'Logged out successfully'});
      }

      return _jsonResponse({'message': 'Not found'}, statusCode: 404);
    });

    final dio = Dio(BaseOptions(baseUrl: 'http://10.0.2.2:8080'));
    dio.httpClientAdapter = adapter;

    final api = ApiService.forTesting(dio: dio, cookieJar: jar, csrfStore: store);
    final auth = AuthService(api);

    // Login automatically triggers CSRF init and rotates token from response
    final loginRes = await auth.login(
      email: 'ananya@example.com',
      password: 'secret',
    );
    expect(csrfCalls, 1);
    expect(loginRes.user.email, 'ananya@example.com');
    expect(store.token, 'csrf-rotated');

    // Logout uses rotated token + new JSESSIONID cookie and clears both afterwards
    await auth.logout();
    expect(store.token, isNull);
    final remainingCookies =
        await jar.loadForRequest(Uri.parse('http://10.0.2.2:8080/api/users/me'));
    expect(remainingCookies, isEmpty);
  });

  test('retries once on stale CSRF token during /api/auth/login', () async {
    final store = _InMemoryCsrfStore()..token = 'stale-token';
    final jar = CookieJar();
    int loginAttempts = 0;

    final adapter = _FakeHttpClientAdapter((options) {
      if (options.path == '/api/auth/csrf') {
        return _jsonResponse(
          {'csrfToken': 'fresh-token', 'headerName': 'X-CSRF-TOKEN'},
          headers: {
            'set-cookie': ['JSESSIONID=NEW_SESS; Path=/; HttpOnly'],
          },
        );
      }

      if (options.path == '/api/auth/login') {
        loginAttempts++;
        if (options.headers['X-CSRF-TOKEN'] == 'stale-token') {
          return _jsonResponse(
            {'message': 'Missing or invalid CSRF token'},
            statusCode: 403,
          );
        }
        return _jsonResponse({
          'message': 'Login successful',
          'csrfToken': 'rotated-after-retry',
          'user': {
            'id': 1,
            'fullName': 'Test User',
            'email': 'test@example.com',
          },
        });
      }

      return _jsonResponse({'message': 'Not found'}, statusCode: 404);
    });

    final dio = Dio(BaseOptions(baseUrl: 'http://10.0.2.2:8080'));
    dio.httpClientAdapter = adapter;

    final api = ApiService.forTesting(dio: dio, cookieJar: jar, csrfStore: store);
    await api.init();
    final res = await api.post(
      '/api/auth/login',
      body: {'email': 'test@example.com', 'password': 'pw'},
      suppressSessionExpired: true,
    );

    expect(loginAttempts, 2);
    expect(res['message'], 'Login successful');
    expect(store.token, 'rotated-after-retry');
  });

  test('clears session and fires onSessionExpired callback on 401', () async {
    final store = _InMemoryCsrfStore()..token = 'active-token';
    final jar = CookieJar();
    await jar.saveFromResponse(
      Uri.parse('http://10.0.2.2:8080'),
      [Cookie('JSESSIONID', 'EXPIRED_COOKIE')],
    );

    bool expiredFired = false;
    final adapter = _FakeHttpClientAdapter((options) {
      return _jsonResponse(
        {'message': 'Session expired. Please log in again.'},
        statusCode: 401,
      );
    });

    final dio = Dio(BaseOptions(baseUrl: 'http://10.0.2.2:8080'));
    dio.httpClientAdapter = adapter;

    final api = ApiService.forTesting(dio: dio, cookieJar: jar, csrfStore: store);
    api.onSessionExpired = () => expiredFired = true;

    await expectLater(
      () => api.get('/api/autopays'),
      throwsA(isA<ApiException>().having((e) => e.statusCode, 'status', 401)),
    );

    expect(expiredFired, isTrue);
    expect(store.token, isNull);
    final cookies =
        await jar.loadForRequest(Uri.parse('http://10.0.2.2:8080/api/autopays'));
    expect(cookies, isEmpty);
  });
}
