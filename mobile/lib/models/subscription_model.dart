import 'notification_model.dart';

/// Matches com.autopaymanager.entity.AutopayStatus.
enum AutopayStatus {
  active('ACTIVE'),
  paused('PAUSED'),
  cancelled('CANCELLED');

  final String apiValue;
  const AutopayStatus(this.apiValue);

  static AutopayStatus fromApi(String? raw) {
    final normalized = (raw ?? '').toUpperCase();
    for (final value in AutopayStatus.values) {
      if (value.apiValue == normalized) return value;
    }
    return AutopayStatus.active;
  }
}

/// Matches com.autopaymanager.entity.BillingCycle.
enum BillingCycle {
  weekly('WEEKLY'),
  monthly('MONTHLY'),
  quarterly('QUARTERLY'),
  yearly('YEARLY');

  final String apiValue;
  const BillingCycle(this.apiValue);

  static BillingCycle fromApi(String? raw) {
    final normalized = (raw ?? '').toUpperCase();
    for (final value in BillingCycle.values) {
      if (value.apiValue == normalized) return value;
    }
    return BillingCycle.monthly;
  }
}

/// Matches com.autopaymanager.dto.response.AutopayResponse.
class SubscriptionModel {
  final int id;
  final String merchantName;
  final double amount;
  final BillingCycle billingCycle;
  final String nextPaymentDate;
  final String? lastPaymentDate;
  final String paymentMethod;
  final AutopayStatus status;
  final String? createdAt;
  final int? userId;

  const SubscriptionModel({
    required this.id,
    required this.merchantName,
    required this.amount,
    required this.billingCycle,
    required this.nextPaymentDate,
    this.lastPaymentDate,
    required this.paymentMethod,
    required this.status,
    this.createdAt,
    this.userId,
  });

  factory SubscriptionModel.fromJson(Map<String, dynamic> json) {
    return SubscriptionModel(
      id: (json['id'] as num).toInt(),
      merchantName: (json['merchantName'] ?? '').toString(),
      amount: _parseDouble(json['amount']),
      billingCycle: BillingCycle.fromApi(json['billingCycle']?.toString()),
      nextPaymentDate: (json['nextPaymentDate'] ?? '').toString(),
      lastPaymentDate: json['lastPaymentDate']?.toString(),
      paymentMethod: (json['paymentMethod'] ?? 'Other').toString(),
      status: AutopayStatus.fromApi(json['status']?.toString()),
      createdAt: json['createdAt']?.toString(),
      userId: (json['userId'] as num?)?.toInt(),
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'merchantName': merchantName,
        'amount': amount,
        'billingCycle': billingCycle.apiValue,
        'nextPaymentDate': nextPaymentDate,
        'lastPaymentDate': lastPaymentDate,
        'paymentMethod': paymentMethod,
        'status': status.apiValue,
        if (createdAt != null) 'createdAt': createdAt,
        if (userId != null) 'userId': userId,
      };
}

/// Matches com.autopaymanager.dto.response.AutopaySummaryResponse.
class AutopaySummaryModel {
  final int activeAutopaysCount;
  final int totalAutopaysCount;
  final double monthlyRecurringTotal;
  final int upcomingPaymentsCount;
  final int pendingRemindersCount;
  final List<SubscriptionModel> upcomingPayments;
  final List<NotificationModel> recentReminders;

  const AutopaySummaryModel({
    required this.activeAutopaysCount,
    required this.totalAutopaysCount,
    required this.monthlyRecurringTotal,
    required this.upcomingPaymentsCount,
    required this.pendingRemindersCount,
    required this.upcomingPayments,
    required this.recentReminders,
  });

  factory AutopaySummaryModel.fromJson(Map<String, dynamic> json) {
    final upcomingRaw = json['upcomingPayments'];
    final remindersRaw = json['recentReminders'];

    return AutopaySummaryModel(
      activeAutopaysCount: (json['activeAutopaysCount'] as num?)?.toInt() ?? 0,
      totalAutopaysCount: (json['totalAutopaysCount'] as num?)?.toInt() ?? 0,
      monthlyRecurringTotal: _parseDouble(json['monthlyRecurringTotal']),
      upcomingPaymentsCount:
          (json['upcomingPaymentsCount'] as num?)?.toInt() ?? 0,
      pendingRemindersCount:
          (json['pendingRemindersCount'] as num?)?.toInt() ?? 0,
      upcomingPayments: upcomingRaw is List
          ? upcomingRaw
              .map(
                (item) => SubscriptionModel.fromJson(
                  Map<String, dynamic>.from(item as Map),
                ),
              )
              .toList()
          : const [],
      recentReminders: remindersRaw is List
          ? remindersRaw
              .map(
                (item) => NotificationModel.fromJson(
                  Map<String, dynamic>.from(item as Map),
                ),
              )
              .toList()
          : const [],
    );
  }
}

/// Request payload for POST /api/autopays and PUT /api/autopays/{id}.
class AutopayRequestPayload {
  final String merchantName;
  final double amount;
  final BillingCycle billingCycle;
  final String nextPaymentDate;
  final String? lastPaymentDate;
  final String paymentMethod;

  const AutopayRequestPayload({
    required this.merchantName,
    required this.amount,
    required this.billingCycle,
    required this.nextPaymentDate,
    this.lastPaymentDate,
    required this.paymentMethod,
  });

  Map<String, dynamic> toCreateJson() => {
        'merchantName': merchantName.trim(),
        'amount': amount,
        'billingCycle': billingCycle.apiValue,
        'nextPaymentDate': nextPaymentDate,
        'lastPaymentDate':
            (lastPaymentDate == null || lastPaymentDate!.trim().isEmpty)
                ? null
                : lastPaymentDate,
        'paymentMethod': paymentMethod.trim(),
      };

  Map<String, dynamic> toUpdateJson() => {
        'merchantName': merchantName.trim(),
        'amount': amount,
        'billingCycle': billingCycle.apiValue,
        'nextPaymentDate': nextPaymentDate,
        'paymentMethod': paymentMethod.trim(),
      };
}

double _parseDouble(dynamic value) {
  if (value is num) return value.toDouble();
  if (value is String) return double.tryParse(value) ?? 0.0;
  return 0.0;
}
