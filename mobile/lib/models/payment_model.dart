/// Matches com.autopaymanager.entity.TransactionStatus.
enum TransactionStatus {
  successful('SUCCESSFUL'),
  failed('FAILED'),
  pending('PENDING');

  final String apiValue;
  const TransactionStatus(this.apiValue);

  static TransactionStatus fromApi(String? raw) {
    final normalized = (raw ?? '').toUpperCase();
    for (final value in TransactionStatus.values) {
      if (value.apiValue == normalized) return value;
    }
    return TransactionStatus.pending;
  }
}

/// Matches com.autopaymanager.dto.response.PaymentTransactionResponse.
class PaymentModel {
  final int id;
  final int autopayId;
  final String merchantName;
  final double amount;
  final String transactionDate;
  final TransactionStatus transactionStatus;
  final String transactionReference;

  const PaymentModel({
    required this.id,
    required this.autopayId,
    required this.merchantName,
    required this.amount,
    required this.transactionDate,
    required this.transactionStatus,
    required this.transactionReference,
  });

  factory PaymentModel.fromJson(Map<String, dynamic> json) {
    return PaymentModel(
      id: (json['id'] as num).toInt(),
      autopayId: (json['autopayId'] as num?)?.toInt() ?? 0,
      merchantName: (json['merchantName'] ?? '').toString(),
      amount: json['amount'] is num
          ? (json['amount'] as num).toDouble()
          : double.tryParse(json['amount']?.toString() ?? '') ?? 0.0,
      transactionDate: (json['transactionDate'] ?? '').toString(),
      transactionStatus:
          TransactionStatus.fromApi(json['transactionStatus']?.toString()),
      transactionReference: (json['transactionReference'] ?? '').toString(),
    );
  }
}

/// Request payload for POST /api/transactions.
class CreatePaymentPayload {
  final int autopayId;
  final double amount;
  final String transactionDate;
  final TransactionStatus transactionStatus;
  final String transactionReference;

  const CreatePaymentPayload({
    required this.autopayId,
    required this.amount,
    required this.transactionDate,
    required this.transactionStatus,
    required this.transactionReference,
  });

  Map<String, dynamic> toJson() => {
        'autopayId': autopayId,
        'amount': amount,
        'transactionDate': transactionDate,
        'transactionStatus': transactionStatus.apiValue,
        'transactionReference': transactionReference.trim(),
      };
}
