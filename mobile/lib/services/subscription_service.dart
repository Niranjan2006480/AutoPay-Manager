import '../core/constants/app_constants.dart';
import '../models/subscription_model.dart';
import 'api_service.dart';

/// Communicates with `/api/autopays/**` endpoints without duplicating backend business logic.
class SubscriptionService {
  final ApiService _api;

  SubscriptionService(this._api);

  Future<AutopaySummaryModel> getDashboardSummary() async {
    final data = await _api.get(AppConstants.autopaysSummaryPath);
    return AutopaySummaryModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<List<SubscriptionModel>> getAutopays() async {
    final data = await _api.get(AppConstants.autopaysPath);
    if (data is! List) return const [];
    return data
        .map(
          (item) => SubscriptionModel.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList();
  }

  Future<SubscriptionModel> getAutopayById(int id) async {
    final data = await _api.get('${AppConstants.autopaysPath}/$id');
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<SubscriptionModel> createAutopay(AutopayRequestPayload payload) async {
    final data = await _api.post(
      AppConstants.autopaysPath,
      body: payload.toCreateJson(),
    );
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<SubscriptionModel> updateAutopay(
    int id,
    AutopayRequestPayload payload,
  ) async {
    final data = await _api.put(
      '${AppConstants.autopaysPath}/$id',
      body: payload.toUpdateJson(),
    );
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<SubscriptionModel> pauseAutopay(int id) async {
    final data = await _api.patch('${AppConstants.autopaysPath}/$id/pause');
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<SubscriptionModel> resumeAutopay(int id) async {
    final data = await _api.patch('${AppConstants.autopaysPath}/$id/resume');
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  /// Permanent soft cancellation (`status=CANCELLED`); preserves DB row and transaction history.
  Future<SubscriptionModel> cancelAutopay(int id) async {
    final data = await _api.delete('${AppConstants.autopaysPath}/$id');
    return SubscriptionModel.fromJson(Map<String, dynamic>.from(data as Map));
  }
}
