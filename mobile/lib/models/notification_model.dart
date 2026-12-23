/// Matches com.autopaymanager.entity.ReminderStatus.
enum ReminderStatus {
  pending('PENDING'),
  sent('SENT'),
  cancelled('CANCELLED');

  final String apiValue;
  const ReminderStatus(this.apiValue);

  static ReminderStatus fromApi(String? raw) {
    final normalized = (raw ?? '').toUpperCase();
    for (final value in ReminderStatus.values) {
      if (value.apiValue == normalized) return value;
    }
    return ReminderStatus.pending;
  }
}

/// Matches com.autopaymanager.dto.response.ReminderResponse.
class NotificationModel {
  final int id;
  final int autopayId;
  final String merchantName;
  final double amount;
  final String reminderDate;
  final int daysBefore;
  final ReminderStatus reminderStatus;
  final String? createdAt;

  const NotificationModel({
    required this.id,
    required this.autopayId,
    required this.merchantName,
    required this.amount,
    required this.reminderDate,
    required this.daysBefore,
    required this.reminderStatus,
    this.createdAt,
  });

  String get timingLabel =>
      daysBefore == 0 ? 'Payment Day' : '$daysBefore day(s) before';

  factory NotificationModel.fromJson(Map<String, dynamic> json) {
    return NotificationModel(
      id: (json['id'] as num).toInt(),
      autopayId: (json['autopayId'] as num?)?.toInt() ?? 0,
      merchantName: (json['merchantName'] ?? '').toString(),
      amount: json['amount'] is num
          ? (json['amount'] as num).toDouble()
          : double.tryParse(json['amount']?.toString() ?? '') ?? 0.0,
      reminderDate: (json['reminderDate'] ?? '').toString(),
      daysBefore: (json['daysBefore'] as num?)?.toInt() ?? 0,
      reminderStatus:
          ReminderStatus.fromApi(json['reminderStatus']?.toString()),
      createdAt: json['createdAt']?.toString(),
    );
  }
}
