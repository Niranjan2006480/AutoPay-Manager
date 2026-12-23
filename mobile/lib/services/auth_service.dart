import '../core/constants/app_constants.dart';
import '../models/user_model.dart';
import 'api_service.dart';

/// Handles CSRF initialization, session restoration, registration, login, logout, and profile updates.
class AuthService {
  final ApiService _api;

  AuthService(this._api);

  Future<String> initializeCsrf() => _api.fetchCsrfToken();

  Future<AuthResponseModel> login({
    required String email,
    required String password,
  }) async {
    final data = await _api.post(
      AppConstants.loginPath,
      body: {
        'email': email.trim(),
        'password': password,
      },
      suppressSessionExpired: true,
    );
    return AuthResponseModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<AuthResponseModel> register({
    required String fullName,
    required String email,
    required String password,
  }) async {
    final data = await _api.post(
      AppConstants.registerPath,
      body: {
        'fullName': fullName.trim(),
        'email': email.trim().toLowerCase(),
        'password': password,
      },
      suppressSessionExpired: true,
    );
    return AuthResponseModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<void> logout() async {
    try {
      await _api.post(
        AppConstants.logoutPath,
        suppressSessionExpired: true,
      );
    } finally {
      // Always wipe local cookies and CSRF token even if server session already expired.
      await _api.clearSession();
    }
  }

  Future<UserModel> getCurrentUser({bool suppressSessionExpired = false}) async {
    final data = await _api.get(
      AppConstants.currentUserPath,
      suppressSessionExpired: suppressSessionExpired,
    );
    return UserModel.fromJson(Map<String, dynamic>.from(data as Map));
  }

  Future<UserModel> updateProfile({required String fullName}) async {
    final data = await _api.put(
      AppConstants.currentUserPath,
      body: {'fullName': fullName.trim()},
    );
    return UserModel.fromJson(Map<String, dynamic>.from(data as Map));
  }
}
