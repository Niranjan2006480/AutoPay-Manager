import 'package:flutter/foundation.dart';

import '../core/errors/api_exception.dart';
import '../models/user_model.dart';
import '../services/auth_service.dart';

enum AuthStatus { initializing, authenticated, unauthenticated }

/// Manages user identity, HttpSession restoration, login/register/logout, and session expiry.
class AuthProvider extends ChangeNotifier {
  final AuthService _authService;

  AuthStatus _status = AuthStatus.initializing;
  UserModel? _user;
  String? _errorMessage;
  Map<String, String> _fieldErrors = const {};
  bool _isBusy = false;
  bool _sessionExpiredNotice = false;

  AuthProvider(this._authService);

  AuthStatus get status => _status;
  UserModel? get user => _user;
  bool get isAuthenticated => _status == AuthStatus.authenticated && _user != null;
  bool get isBusy => _isBusy;
  String? get errorMessage => _errorMessage;
  Map<String, String> get fieldErrors => _fieldErrors;
  bool get sessionExpiredNotice => _sessionExpiredNotice;

  void clearErrors() {
    _errorMessage = null;
    _fieldErrors = const {};
    notifyListeners();
  }

  void consumeSessionExpiredNotice() {
    if (_sessionExpiredNotice) {
      _sessionExpiredNotice = false;
      notifyListeners();
    }
  }

  /// Checks if an existing `JSESSIONID` cookie still maps to a valid server `HttpSession`.
  Future<void> restoreSession() async {
    _status = AuthStatus.initializing;
    _errorMessage = null;
    notifyListeners();

    try {
      // First ensure CSRF token + session cookie are initialized/synced.
      // Calling getCurrentUser first lets us keep an existing valid JSESSIONID cookie
      // untouched before issuing a fresh CSRF call if needed.
      final currentUser =
          await _authService.getCurrentUser(suppressSessionExpired: true);
      await _authService.initializeCsrf();
      _user = currentUser;
      _status = AuthStatus.authenticated;
    } on ApiException {
      // Session missing or expired after 30m idle timeout; initialize fresh anonymous CSRF token.
      _user = null;
      _status = AuthStatus.unauthenticated;
      try {
        await _authService.initializeCsrf();
      } catch (_) {
        // Offline or unreachable backend during splash; Login screen will retry on submit.
      }
    } catch (_) {
      _user = null;
      _status = AuthStatus.unauthenticated;
    } finally {
      notifyListeners();
    }
  }

  Future<bool> login({required String email, required String password}) async {
    if (_isBusy) return false;
    _isBusy = true;
    _errorMessage = null;
    _fieldErrors = const {};
    _sessionExpiredNotice = false;
    notifyListeners();

    try {
      final response = await _authService.login(email: email, password: password);
      _user = response.user;
      _status = AuthStatus.authenticated;
      return true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      _fieldErrors = e.validationErrors;
      return false;
    } finally {
      _isBusy = false;
      notifyListeners();
    }
  }

  Future<bool> register({
    required String fullName,
    required String email,
    required String password,
  }) async {
    if (_isBusy) return false;
    _isBusy = true;
    _errorMessage = null;
    _fieldErrors = const {};
    _sessionExpiredNotice = false;
    notifyListeners();

    try {
      final response = await _authService.register(
        fullName: fullName,
        email: email,
        password: password,
      );
      _user = response.user;
      _status = AuthStatus.authenticated;
      return true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      _fieldErrors = e.validationErrors;
      return false;
    } finally {
      _isBusy = false;
      notifyListeners();
    }
  }

  Future<UserModel?> refreshProfile() async {
    try {
      final fresh = await _authService.getCurrentUser();
      _user = fresh;
      notifyListeners();
      return fresh;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      notifyListeners();
      return null;
    }
  }

  Future<bool> updateFullName(String fullName) async {
    if (_isBusy) return false;
    _isBusy = true;
    _errorMessage = null;
    _fieldErrors = const {};
    notifyListeners();

    try {
      final updated = await _authService.updateProfile(fullName: fullName);
      _user = updated;
      return true;
    } on ApiException catch (e) {
      _errorMessage = e.message;
      _fieldErrors = e.validationErrors;
      return false;
    } finally {
      _isBusy = false;
      notifyListeners();
    }
  }

  Future<void> logout() async {
    if (_isBusy) return;
    _isBusy = true;
    notifyListeners();
    try {
      await _authService.logout();
    } finally {
      _user = null;
      _errorMessage = null;
      _fieldErrors = const {};
      _sessionExpiredNotice = false;
      _status = AuthStatus.unauthenticated;
      _isBusy = false;
      notifyListeners();
    }
  }

  /// Called by [ApiService.onSessionExpired] when any protected API returns HTTP 401.
  void handleSessionExpired() {
    if (_status == AuthStatus.unauthenticated && _user == null) return;
    _user = null;
    _errorMessage = null;
    _fieldErrors = const {};
    _sessionExpiredNotice = true;
    _status = AuthStatus.unauthenticated;
    notifyListeners();
  }
}
