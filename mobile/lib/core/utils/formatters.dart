import 'dart:math';
import 'package:intl/intl.dart';
import '../../models/subscription_model.dart';

/// Display and date formatting helpers matching frontend/src/utils/formatters.js.
class Formatters {
  Formatters._();

  static final NumberFormat _inr = NumberFormat.currency(
    locale: 'en_IN',
    symbol: '₹',
    decimalDigits: 2,
  );

  static final DateFormat _displayDate = DateFormat('dd MMM yyyy');
  static final DateFormat _isoDate = DateFormat('yyyy-MM-dd');

  /// Formats numeric amount in Indian Rupees (e.g. ₹1,299.00).
  static String formatINR(num? value) {
    if (value == null || value.isNaN) return '₹0.00';
    return _inr.format(value);
  }

  /// Formats a [DateTime] for backend JSON payloads (`YYYY-MM-DD`).
  static String toIsoDate(DateTime date) => _isoDate.format(date);

  /// Parses an ISO date or datetime string (`YYYY-MM-DD` or `YYYY-MM-DDTHH:mm:ss`)
  /// safely as a local calendar date without timezone drift.
  static DateTime? parseIsoDate(String? raw) {
    if (raw == null || raw.trim().isEmpty) return null;
    final datePart = raw.split('T').first;
    final parts = datePart.split('-');
    if (parts.length == 3) {
      final y = int.tryParse(parts[0]);
      final m = int.tryParse(parts[1]);
      final d = int.tryParse(parts[2]);
      if (y != null && m != null && d != null) {
        return DateTime(y, m, d);
      }
    }
    return DateTime.tryParse(raw);
  }

  /// Formats a date or ISO string as `20 Dec 2026`.
  static String formatDateDisplay(dynamic value) {
    if (value == null) return '—';
    final DateTime? date = value is DateTime ? value : parseIsoDate(value.toString());
    if (date == null) return value.toString();
    return _displayDate.format(date);
  }

  /// Returns normalized monthly equivalent matching AutopayService.convertToMonthlyAmount.
  /// Used strictly for visual preview/breakdown charts; official total comes from backend summary API.
  static double toMonthlyEquivalent(double amount, BillingCycle cycle) {
    if (amount <= 0) return 0;
    switch (cycle) {
      case BillingCycle.weekly:
        return (amount * 52) / 12;
      case BillingCycle.quarterly:
        return amount / 3;
      case BillingCycle.yearly:
        return amount / 12;
      case BillingCycle.monthly:
        return amount;
    }
  }

  static String formatCycleLabel(BillingCycle cycle) {
    switch (cycle) {
      case BillingCycle.weekly:
        return 'Weekly';
      case BillingCycle.monthly:
        return 'Monthly';
      case BillingCycle.quarterly:
        return 'Quarterly';
      case BillingCycle.yearly:
        return 'Yearly';
    }
  }

  static String generateTransactionReference([DateTime? now]) {
    final dt = now ?? DateTime.now();
    final y = dt.year.toString();
    final m = dt.month.toString().padLeft(2, '0');
    final d = dt.day.toString().padLeft(2, '0');
    final rand = 1000 + Random().nextInt(9000);
    return 'TXN-$y$m$d-$rand';
  }

  /// Preview reminder milestone dates (7d, 1d, 0d) matching ReminderService.createDefaultReminders.
  static List<ReminderMilestonePreview> previewReminderMilestones(DateTime nextPaymentDate) {
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final target = DateTime(nextPaymentDate.year, nextPaymentDate.month, nextPaymentDate.day);

    const offsets = [
      (daysBefore: 7, label: '7 days before'),
      (daysBefore: 1, label: '1 day before'),
      (daysBefore: 0, label: 'Payment day'),
    ];

    return offsets.map((entry) {
      final date = target.subtract(Duration(days: entry.daysBefore));
      return ReminderMilestonePreview(
        daysBefore: entry.daysBefore,
        label: entry.label,
        date: date,
        isPast: date.isBefore(today),
      );
    }).toList();
  }

  static String initialsFromName(String? fullName) {
    final trimmed = (fullName ?? '').trim();
    if (trimmed.isEmpty) return 'U';
    final parts = trimmed.split(RegExp(r'\s+'));
    return parts.map((p) => p[0]).take(2).join().toUpperCase();
  }
}

class ReminderMilestonePreview {
  final int daysBefore;
  final String label;
  final DateTime date;
  final bool isPast;

  const ReminderMilestonePreview({
    required this.daysBefore,
    required this.label,
    required this.date,
    required this.isPast,
  });
}
