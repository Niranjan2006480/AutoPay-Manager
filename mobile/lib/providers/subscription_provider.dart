import 'package:flutter/foundation.dart';

import '../core/errors/api_exception.dart';
import '../models/subscription_model.dart';
import '../services/subscription_service.dart';

/// Manages autopay list, filters, CRUD mutations, and pause/resume/cancel lifecycle.
class SubscriptionProvider extends ChangeNotifier {
  final SubscriptionService _service;

  List<SubscriptionModel> _autopays = const [];
  bool _isLoading = false;
  bool _isSaving = false;
  bool _hasLoaded = false;
  int? _busyAutopayId;
  String? _errorMessage;
  Map<String, String> _fieldErrors = const {};

  SubscriptionProvider(this._service);

  List<SubscriptionModel> get autopays => _autopays;
  bool get isLoading => _isLoading;
  bool get isSaving => _isSaving;
  bool get hasLoaded => _hasLoaded;
  int? get busyAutopayId => _busyAutopayId;
  String? get errorMessage => _errorMessage;
  Map<String, String> get fieldErrors => _fieldErrors;

  int countByStatus(AutopayStatus? status) {
    if (status == null) return _autopays.length;
    return _autopays.where((a) => a.status == status).length;
  }

  SubscriptionModel? findById(int id) {
    for (final ap in _autopays) {
      if (ap.id == id) return ap;
    }
    return null;
  }

  Future<void> loadAutopays() async {
    if (_isLoading) return;
    _isLoading = true;
    _errorMessage = null;
    notifyListeners();

    try {
      _autopays = await _service.getAutopays();
      _hasLoaded = true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
    } finally {
      _isLoading = false;
      notifyListeners();
    }
  }

  Future<SubscriptionModel?> fetchById(int id) async {
    _errorMessage = null;
    try {
      final ap = await _service.getAutopayById(id);
      _upsertLocal(ap);
      notifyListeners();
      return ap;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      notifyListeners();
      return null;
    }
  }

  Future<SubscriptionModel?> createAutopay(AutopayRequestPayload payload) async {
    if (_isSaving) return null;
    _isSaving = true;
    _errorMessage = null;
    _fieldErrors = const {};
    notifyListeners();

    try {
      final created = await _service.createAutopay(payload);
      _autopays = [created, ..._autopays];
      return created;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      _fieldErrors = e.validationErrors;
      return null;
    } finally {
      _isSaving = false;
      notifyListeners();
    }
  }

  Future<SubscriptionModel?> updateAutopay(
    int id,
    AutopayRequestPayload payload,
  ) async {
    if (_isSaving) return null;
    _isSaving = true;
    _errorMessage = null;
    _fieldErrors = const {};
    notifyListeners();

    try {
      final updated = await _service.updateAutopay(id, payload);
      _upsertLocal(updated);
      return updated;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      _fieldErrors = e.validationErrors;
      return null;
    } finally {
      _isSaving = false;
      notifyListeners();
    }
  }

  Future<SubscriptionModel?> pauseAutopay(int id) async {
    return _runLifecycleAction(id, () => _service.pauseAutopay(id));
  }

  Future<SubscriptionModel?> resumeAutopay(int id) async {
    return _runLifecycleAction(id, () => _service.resumeAutopay(id));
  }

  Future<SubscriptionModel?> cancelAutopay(int id) async {
    return _runLifecycleAction(id, () => _service.cancelAutopay(id));
  }

  Future<SubscriptionModel?> _runLifecycleAction(
    int id,
    Future<SubscriptionModel> Function() action,
  ) async {
    if (_busyAutopayId != null) return null;
    _busyAutopayId = id;
    _errorMessage = null;
    notifyListeners();

    try {
      final updated = await action();
      _upsertLocal(updated);
      return updated;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      return null;
    } finally {
      _busyAutopayId = null;
      notifyListeners();
    }
  }

  void _upsertLocal(SubscriptionModel item) {
    final index = _autopays.indexWhere((a) => a.id == item.id);
    if (index >= 0) {
      final copy = List<SubscriptionModel>.from(_autopays);
      copy[index] = item;
      _autopays = copy;
    } else {
      _autopays = [item, ..._autopays];
    }
  }

  void clear() {
    _autopays = const [];
    _hasLoaded = false;
    _errorMessage = null;
    _fieldErrors = const {};
    _busyAutopayId = null;
    _isLoading = false;
    _isSaving = false;
    notifyListeners();
  }
}
