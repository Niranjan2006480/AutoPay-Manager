import '../core/constants/app_constants.dart';
import '../models/payment_model.dart';
import 'api_service.dart';

/// Communicates with `/api/transactions/**` endpoints.
class PaymentService {
  final ApiService _api;

  PaymentService(this._api);

  Future<List<PaymentModel>> getAllTransactions() async {
    final data = await _api.get(AppConstants.transactionsPath);
    if (data is! List) return const [];
    return data
        .map(
          (item) => PaymentModel.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList();
  }

  Future<List<PaymentModel>> getTransactionsByAutopay(int autopayId) async {
    final data =
        await _api.get('${AppConstants.transactionsPath}/autopay/$autopayId');
    if (data is! List) return const [];
    return data
        .map(
          (item) => PaymentModel.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList();
  }

  Future<PaymentModel> getTransactionById(int transactionId) async {
    final data =
        await _api.get('${AppConstants.transactionsPath}/$transactionId');
    return PaymentModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<PaymentModel> createTransaction(CreatePaymentPayload payload) async {
    final data = await _api.post(
      AppConstants.transactionsPath,
      body: payload.toJson(),
    );
    return PaymentModel.fromJson(Map<String, dynamic>.from(data as Map));
  }
}
