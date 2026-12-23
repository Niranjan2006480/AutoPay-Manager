import 'package:flutter/foundation.dart';

import '../core/errors/api_exception.dart';
import '../models/notification_model.dart';
import '../services/notification_service.dart';

/// Manages scheduled payment reminders (`PENDING`, `SENT`, `CANCELLED`).
class NotificationProvider extends ChangeNotifier {
  final NotificationService _service;

  List<NotificationModel> _reminders = const [];
  bool _isLoading = false;
  bool _hasLoaded = false;
  int? _busyReminderId;
  String? _errorMessage;

  NotificationProvider(this._service);

  List<NotificationModel> get reminders => _reminders;
  bool get isLoading => _isLoading;
  bool get hasLoaded => _hasLoaded;
  int? get busyReminderId => _busyReminderId;
  String? get errorMessage => _errorMessage;

  int get pendingCount =>
      _reminders.where((r) => r.reminderStatus == ReminderStatus.pending).length;

  int countByStatus(ReminderStatus? status) {
    if (status == null) return _reminders.length;
    return _reminders.where((r) => r.reminderStatus == status).length;
  }

  Future<void> loadReminders() async {
    if (_isLoading) return;
    _isLoading = true;
    _errorMessage = null;
    notifyListeners();

    try {
      _reminders = await _service.getReminders();
      _hasLoaded = true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
    } finally {
      _isLoading = false;
      notifyListeners();
    }
  }

  Future<List<NotificationModel>> fetchForAutopay(int autopayId) async {
    try {
      return await _service.getRemindersByAutopay(autopayId);
    } on ApiException catch (e) {
      _errorMessage = e.message;
      notifyListeners();
      return const [];
    }
  }

  Future<NotificationModel?> markSent(int id) async {
    return _runAction(id, () => _service.markReminderSent(id));
  }

  Future<NotificationModel?> cancelReminder(int id) async {
    return _runAction(id, () => _service.cancelReminder(id));
  }

  Future<NotificationModel?> _runAction(
    int id,
    Future<NotificationModel> Function() action,
  ) async {
    if (_busyReminderId != null) return null;
    _busyReminderId = id;
    _errorMessage = null;
    notifyListeners();

    try {
      final updated = await action();
      final index = _reminders.indexWhere((r) => r.id == id);
      if (index >= 0) {
        final copy = List<NotificationModel>.from(_reminders);
        copy[index] = updated;
        _reminders = copy;
      }
      return updated;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      return null;
    } finally {
      _busyReminderId = null;
      notifyListeners();
    }
  }

  void clear() {
    _reminders = const [];
    _hasLoaded = false;
    _errorMessage = null;
    _busyReminderId = null;
    _isLoading = false;
    notifyListeners();
  }
}
