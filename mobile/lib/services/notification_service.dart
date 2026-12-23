import '../core/constants/app_constants.dart';
import '../models/notification_model.dart';
import 'api_service.dart';

/// Communicates with `/api/reminders/**` endpoints.
class NotificationService {
  final ApiService _api;

  NotificationService(this._api);

  Future<List<NotificationModel>> getReminders() async {
    final data = await _api.get(AppConstants.remindersPath);
    if (data is! List) return const [];
    return data
        .map(
          (item) => NotificationModel.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList();
  }

  Future<List<NotificationModel>> getRemindersByAutopay(int autopayId) async {
    final data =
        await _api.get('${AppConstants.remindersPath}/autopay/$autopayId');
    if (data is! List) return const [];
    return data
        .map(
          (item) => NotificationModel.fromJson(
            Map<String, dynamic>.from(item as Map),
          ),
        )
        .toList();
  }

  Future<NotificationModel> markReminderSent(int id) async {
    final data = await _api.patch('${AppConstants.remindersPath}/$id/sent');
    return NotificationModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<NotificationModel> cancelReminder(int id) async {
    final data = await _api.patch('${AppConstants.remindersPath}/$id/cancel');
    return NotificationModel.fromJson(Map<String, dynamic>.from(data as Map));
  }
}
