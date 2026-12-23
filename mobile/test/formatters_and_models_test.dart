import 'package:autopay_manager_mobile/core/utils/formatters.dart';
import 'package:autopay_manager_mobile/models/notification_model.dart';
import 'package:autopay_manager_mobile/models/payment_model.dart';
import 'package:autopay_manager_mobile/models/subscription_model.dart';
import 'package:autopay_manager_mobile/models/user_model.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Formatters', () {
    test('formats INR with en_IN grouping', () {
      expect(Formatters.formatINR(0), '₹0.00');
      expect(Formatters.formatINR(649), '₹649.00');
      expect(Formatters.formatINR(125000.5), '₹1,25,000.50');
    });

    test('computes monthly equivalent matching AutopayService', () {
      expect(Formatters.toMonthlyEquivalent(100, BillingCycle.monthly), 100);
      expect(
        Formatters.toMonthlyEquivalent(3000, BillingCycle.quarterly),
        1000,
      );
      expect(Formatters.toMonthlyEquivalent(1200, BillingCycle.yearly), 100);
      expect(
        Formatters.toMonthlyEquivalent(120, BillingCycle.weekly),
        closeTo(520.0, 0.001),
      );
    });

    test('parses ISO dates without timezone shift', () {
      final parsed = Formatters.parseIsoDate('2026-12-25');
      expect(parsed, DateTime(2026, 12, 25));
      expect(Formatters.formatDateDisplay('2026-12-25'), '25 Dec 2026');
    });

    test('generates TXN reference format', () {
      final ref = Formatters.generateTransactionReference(DateTime(2026, 12, 5));
      expect(ref, matches(RegExp(r'^TXN-20261205-\d{4}$')));
    });

    test('previews 7d, 1d, and 0d reminder milestones', () {
      final future = DateTime.now().add(const Duration(days: 30));
      final milestones = Formatters.previewReminderMilestones(future);
      expect(milestones.length, 3);
      expect(milestones.map((m) => m.daysBefore).toList(), [7, 1, 0]);
      expect(milestones.every((m) => !m.isPast), isTrue);
    });
  });

  group('Model JSON parsing', () {
    test('parses UserModel and AuthResponseModel', () {
      final auth = AuthResponseModel.fromJson({
        'message': 'Login successful',
        'csrfToken': 'rotated-token-123',
        'user': {
          'id': 10,
          'fullName': 'Ananya Sharma',
          'email': 'ananya@example.com',
          'createdAt': '2026-11-01T10:00:00',
        },
      });

      expect(auth.message, 'Login successful');
      expect(auth.csrfToken, 'rotated-token-123');
      expect(auth.user.id, 10);
      expect(auth.user.fullName, 'Ananya Sharma');
      expect(UserModel.fromJson(auth.user.toJson()).email, 'ananya@example.com');
    });

    test('parses SubscriptionModel & AutopaySummaryModel', () {
      final summary = AutopaySummaryModel.fromJson({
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
            'nextPaymentDate': '2026-12-20',
            'lastPaymentDate': '2026-11-20',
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
            'reminderDate': '2026-12-13',
            'daysBefore': 7,
            'reminderStatus': 'PENDING',
          }
        ],
      });

      expect(summary.activeAutopaysCount, 1);
      expect(summary.monthlyRecurringTotal, 649.0);
      expect(summary.upcomingPayments.first.billingCycle, BillingCycle.monthly);
      expect(summary.upcomingPayments.first.status, AutopayStatus.active);
      expect(summary.recentReminders.first.reminderStatus, ReminderStatus.pending);
      expect(summary.recentReminders.first.timingLabel, '7 day(s) before');
    });

    test('parses PaymentModel and CreatePaymentPayload', () {
      final payment = PaymentModel.fromJson({
        'id': 501,
        'autopayId': 1,
        'merchantName': 'Netflix India',
        'amount': 649.0,
        'transactionDate': '2026-11-20',
        'transactionStatus': 'SUCCESSFUL',
        'transactionReference': 'TXN-20261120-8811',
      });

      expect(payment.transactionStatus, TransactionStatus.successful);
      final payload = const CreatePaymentPayload(
        autopayId: 1,
        amount: 649,
        transactionDate: '2026-11-20',
        transactionStatus: TransactionStatus.successful,
        transactionReference: 'TXN-1234',
      ).toJson();
      expect(payload['transactionStatus'], 'SUCCESSFUL');
    });
  });
}
