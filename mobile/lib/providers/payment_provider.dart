import 'package:flutter/foundation.dart';

import '../core/errors/api_exception.dart';
import '../models/payment_model.dart';
import '../services/payment_service.dart';

/// Manages payment transaction history, autopay-scoped queries, and manual payment logging.
class PaymentProvider extends ChangeNotifier {
  final PaymentService _service;

  List<PaymentModel> _transactions = const [];
  int? _activeAutopayFilter;
  bool _isLoading = false;
  bool _isSaving = false;
  bool _hasLoaded = false;
  String? _errorMessage;
  Map<String, String> _fieldErrors = const {};

  PaymentProvider(this._service);

  List<PaymentModel> get transactions => _transactions;
  int? get activeAutopayFilter => _activeAutopayFilter;
  bool get isLoading => _isLoading;
  bool get isSaving => _isSaving;
  bool get hasLoaded => _hasLoaded;
  String? get errorMessage => _errorMessage;
  Map<String, String> get fieldErrors => _fieldErrors;

  double get successfulVolume => _transactions
      .where((t) => t.transactionStatus == TransactionStatus.successful)
      .fold<double>(0, (sum, t) => sum + t.amount);

  int countByStatus(TransactionStatus? status) {
    if (status == null) return _transactions.length;
    return _transactions.where((t) => t.transactionStatus == status).length;
  }

  Future<void> loadTransactions({int? autopayId}) async {
    _isLoading = true;
    _errorMessage = null;
    _activeAutopayFilter = autopayId;
    notifyListeners();

    try {
      _transactions = autopayId != null
          ? await _service.getTransactionsByAutopay(autopayId)
          : await _service.getAllTransactions();
      _hasLoaded = true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
    } finally {
      _isLoading = false;
      notifyListeners();
    }
  }

  Future<List<PaymentModel>> fetchForAutopay(int autopayId) async {
    try {
      return await _service.getTransactionsByAutopay(autopayId);
    } on ApiException catch (e) {
      _errorMessage = e.message;
      notifyListeners();
      return const [];
    }
  }

  Future<PaymentModel?> recordPayment(CreatePaymentPayload payload) async {
    if (_isSaving) return null;
    _isSaving = true;
    _errorMessage = null;
    _fieldErrors = const {};
    notifyListeners();

    try {
      final created = await _service.createTransaction(payload);
      // Prepend locally if it matches the active filter, keeping newest first.
      if (_activeAutopayFilter == null ||
          _activeAutopayFilter == created.autopayId) {
        _transactions = [created, ..._transactions];
      }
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

  void clear() {
    _transactions = const [];
    _activeAutopayFilter = null;
    _hasLoaded = false;
    _errorMessage = null;
    _fieldErrors = const {};
    _isLoading = false;
    _isSaving = false;
    notifyListeners();
  }
}
