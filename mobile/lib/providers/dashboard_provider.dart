import 'package:flutter/foundation.dart';

import '../core/errors/api_exception.dart';
import '../core/utils/formatters.dart';
import '../models/payment_model.dart';
import '../models/subscription_model.dart';
import '../services/payment_service.dart';
import '../services/subscription_service.dart';

class BreakdownEntry {
  final String label;
  final int count;
  final double monthlyValue;

  const BreakdownEntry({
    required this.label,
    required this.count,
    required this.monthlyValue,
  });
}

/// Loads live dashboard data matching React DashboardPage.jsx:
/// `GET /api/autopays/summary`, `GET /api/autopays`, and `GET /api/transactions`.
class DashboardProvider extends ChangeNotifier {
  final SubscriptionService _subscriptionService;
  final PaymentService _paymentService;

  AutopaySummaryModel? _summary;
  List<SubscriptionModel> _autopays = const [];
  List<PaymentModel> _transactions = const [];
  bool _isLoading = false;
  bool _hasLoaded = false;
  String? _errorMessage;

  DashboardProvider(this._subscriptionService, this._paymentService);

  AutopaySummaryModel? get summary => _summary;
  List<SubscriptionModel> get autopays => _autopays;
  List<PaymentModel> get transactions => _transactions;
  bool get isLoading => _isLoading;
  bool get hasLoaded => _hasLoaded;
  String? get errorMessage => _errorMessage;

  int get successfulTransactionsCount => _transactions
      .where((t) => t.transactionStatus == TransactionStatus.successful)
      .length;

  /// Breakdown by billing cycle across ACTIVE autopays (normalized to monthly ₹).
  List<BreakdownEntry> get cycleBreakdown {
    final active =
        _autopays.where((a) => a.status == AutopayStatus.active).toList();
    final entries = <BreakdownEntry>[];
    for (final cycle in BillingCycle.values) {
      final items = active.where((a) => a.billingCycle == cycle).toList();
      if (items.isEmpty) continue;
      final monthly = items.fold<double>(
        0,
        (sum, item) =>
            sum + Formatters.toMonthlyEquivalent(item.amount, item.billingCycle),
      );
      entries.add(
        BreakdownEntry(
          label: Formatters.formatCycleLabel(cycle),
          count: items.length,
          monthlyValue: monthly,
        ),
      );
    }
    return entries;
  }

  /// Breakdown by funding channel across ACTIVE autopays, sorted descending.
  List<BreakdownEntry> get methodBreakdown {
    final active =
        _autopays.where((a) => a.status == AutopayStatus.active).toList();
    final map = <String, ({int count, double value})>{};
    for (final ap in active) {
      final key = ap.paymentMethod.isEmpty ? 'Other' : ap.paymentMethod;
      final current = map[key] ?? (count: 0, value: 0.0);
      map[key] = (
        count: current.count + 1,
        value: current.value +
            Formatters.toMonthlyEquivalent(ap.amount, ap.billingCycle),
      );
    }
    final list = map.entries
        .map(
          (e) => BreakdownEntry(
            label: e.key,
            count: e.value.count,
            monthlyValue: e.value.value,
          ),
        )
        .toList();
    list.sort((a, b) => b.monthlyValue.compareTo(a.monthlyValue));
    return list;
  }

  Future<void> loadDashboard({bool force = false}) async {
    if (_isLoading && !force) return;
    _isLoading = true;
    _errorMessage = null;
    notifyListeners();

    try {
      final results = await Future.wait<dynamic>([
        _subscriptionService.getDashboardSummary(),
        _subscriptionService.getAutopays(),
        _paymentService.getAllTransactions(),
      ]);
      _summary = results[0] as AutopaySummaryModel;
      _autopays = results[1] as List<SubscriptionModel>;
      _transactions = results[2] as List<PaymentModel>;
      _hasLoaded = true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
    } finally {
      _isLoading = false;
      notifyListeners();
    }
  }

  void clear() {
    _summary = null;
    _autopays = const [];
    _transactions = const [];
    _hasLoaded = false;
    _errorMessage = null;
    _isLoading = false;
    notifyListeners();
  }
}
