import 'dart:convert';
import 'dart:typed_data';

import 'package:autopay_manager_mobile/main.dart';
import 'package:autopay_manager_mobile/services/api_service.dart';
import 'package:cookie_jar/cookie_jar.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

class _MemCsrfStore implements CsrfTokenStore {
  String? _token;
  String? _header;

  @override
  Future<void> clear() async {
    _token = null;
    _header = null;
  }

  @override
  Future<String?> readHeaderName() async => _header;

  @override
  Future<String?> readToken() async => _token;

  @override
  Future<void> write({required String token, required String headerName}) async {
    _token = token;
    _header = headerName;
  }
}

class _TestAdapter implements HttpClientAdapter {
  final bool authenticated;

  _TestAdapter({this.authenticated = false});

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    if (options.path == '/api/users/me') {
      if (!authenticated) {
        return ResponseBody.fromString(
          jsonEncode({'message': 'Authentication required'}),
          401,
          headers: {Headers.contentTypeHeader: ['application/json']},
        );
      }
      return ResponseBody.fromString(
        jsonEncode({
          'id': 10,
          'fullName': 'Ananya Sharma',
          'email': 'ananya@example.com',
          'createdAt': '2026-11-01T10:00:00',
        }),
        200,
        headers: {Headers.contentTypeHeader: ['application/json']},
      );
    }
    if (options.path == '/api/auth/csrf') {
      return ResponseBody.fromString(
        jsonEncode({'csrfToken': 'tok-123', 'headerName': 'X-CSRF-TOKEN'}),
        200,
        headers: {
          Headers.contentTypeHeader: ['application/json'],
          'set-cookie': ['JSESSIONID=S1; Path=/; HttpOnly'],
        },
      );
    }
    if (options.path == '/api/autopays/summary') {
      return ResponseBody.fromString(
        jsonEncode({
          'activeAutopaysCount': 1,
          'totalAutopaysCount': 2,
          'monthlyRecurringTotal': 649.0,
          'upcomingPaymentsCount': 1,
          'pendingRemindersCount': 1,
          'upcomingPayments': [
            {
              'id': 1,
              'merchantName': 'Netflix India',
              'amount': 649.0,
              'billingCycle': 'MONTHLY',
              'nextPaymentDate': '2026-12-28',
              'lastPaymentDate': '2026-11-28',
              'paymentMethod': 'UPI',
              'status': 'ACTIVE',
              'userId': 10,
            }
          ],
          'recentReminders': [
            {
              'id': 101,
              'autopayId': 1,
              'merchantName': 'Netflix India',
              'amount': 649.0,
              'reminderDate': '2026-12-27',
              'daysBefore': 1,
              'reminderStatus': 'PENDING',
            }
          ],
        }),
        200,
        headers: {Headers.contentTypeHeader: ['application/json']},
      );
    }
    if (options.path == '/api/autopays') {
      return ResponseBody.fromString(
        jsonEncode([
          {
            'id': 1,
            'merchantName': 'Netflix India',
            'amount': 649.0,
            'billingCycle': 'MONTHLY',
            'nextPaymentDate': '2026-12-28',
            'lastPaymentDate': '2026-11-28',
            'paymentMethod': 'UPI',
            'status': 'ACTIVE',
            'userId': 10,
          },
          {
            'id': 2,
            'merchantName': 'CultFit Pass',
            'amount': 3000.0,
            'billingCycle': 'QUARTERLY',
            'nextPaymentDate': '2026-12-30',
            'paymentMethod': 'Credit Card',
            'status': 'PAUSED',
            'userId': 10,
          }
        ]),
        200,
        headers: {Headers.contentTypeHeader: ['application/json']},
      );
    }
    if (options.path == '/api/transactions') {
      return ResponseBody.fromString(
        jsonEncode([
          {
            'id': 501,
            'autopayId': 1,
            'merchantName': 'Netflix India',
            'amount': 649.0,
            'transactionDate': '2026-11-28',
            'transactionStatus': 'SUCCESSFUL',
            'transactionReference': 'TXN-20261128-8811',
          }
        ]),
        200,
        headers: {Headers.contentTypeHeader: ['application/json']},
      );
    }
    if (options.path == '/api/reminders') {
      return ResponseBody.fromString(
        jsonEncode([
          {
            'id': 101,
            'autopayId': 1,
            'merchantName': 'Netflix India',
            'amount': 649.0,
            'reminderDate': '2026-12-27',
            'daysBefore': 1,
            'reminderStatus': 'PENDING',
          }
        ]),
        200,
        headers: {Headers.contentTypeHeader: ['application/json']},
      );
    }
    return ResponseBody.fromString(
      jsonEncode({}),
      404,
      headers: {Headers.contentTypeHeader: ['application/json']},
    );
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  testWidgets('unauthenticated startup opens Login and shows honest Forgot Password notice',
      (WidgetTester tester) async {
    final dio = Dio(BaseOptions(baseUrl: 'http://10.0.2.2:8080'));
    dio.httpClientAdapter = _TestAdapter();
    final api = ApiService.forTesting(
      dio: dio,
      cookieJar: CookieJar(),
      csrfStore: _MemCsrfStore(),
    );

    await tester.pumpWidget(AutoPayManagerApp(apiService: api));
    await tester.pumpAndSettle();

    expect(find.text('Sign In'), findsOneWidget);
    expect(find.text('Forgot password?'), findsOneWidget);

    await tester.ensureVisible(find.text('Forgot password?'));
    await tester.tap(find.text('Forgot password?'));
    await tester.pumpAndSettle();

    expect(find.text('Password Recovery Unavailable'), findsOneWidget);
    expect(
      find.text('No recovery email was sent and no password was modified.'),
      findsOneWidget,
    );
  });

  testWidgets('authenticated session loads Dashboard and bottom nav on compact Android screen',
      (WidgetTester tester) async {
    tester.view.physicalSize = const Size(360, 640);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    final dio = Dio(BaseOptions(baseUrl: 'http://10.0.2.2:8080'));
    dio.httpClientAdapter = _TestAdapter(authenticated: true);
    final api = ApiService.forTesting(
      dio: dio,
      cookieJar: CookieJar(),
      csrfStore: _MemCsrfStore(),
    );

    await tester.pumpWidget(AutoPayManagerApp(apiService: api));
    await tester.pumpAndSettle();

    expect(find.text('Welcome back, Ananya'), findsOneWidget);
    expect(find.text('₹649.00'), findsOneWidget);
    expect(find.text('Overview'), findsOneWidget);
    expect(find.text('Autopays'), findsOneWidget);
    expect(find.text('Ledger'), findsOneWidget);
    expect(find.text('Alerts'), findsOneWidget);
  });
}
