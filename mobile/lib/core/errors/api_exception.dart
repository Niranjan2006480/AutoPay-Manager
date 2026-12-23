import 'package:dio/dio.dart';

/// Structured API exception matching Spring Boot's ErrorResponse payload.
class ApiException implements Exception {
  final String message;
  final int? statusCode;
  final Map<String, String> validationErrors;
  final bool isNetworkError;
  final bool isTimeout;

  const ApiException({
    required this.message,
    this.statusCode,
    this.validationErrors = const {},
    this.isNetworkError = false,
    this.isTimeout = false,
  });

  bool get isUnauthorized => statusCode == 401;
  bool get isForbidden => statusCode == 403;
  bool get isCsrfError =>
      statusCode == 403 && message.toLowerCase().contains('csrf');
  bool get isConflict => statusCode == 409;
  bool get isNotFound => statusCode == 404;

  factory ApiException.fromDioException(DioException error) {
    if (error.type == DioExceptionType.connectionTimeout ||
        error.type == DioExceptionType.sendTimeout ||
        error.type == DioExceptionType.receiveTimeout) {
      return const ApiException(
        message: 'Request timed out. Please check your connection and try again.',
        isNetworkError: true,
        isTimeout: true,
      );
    }

    if (error.type == DioExceptionType.connectionError) {
      return const ApiException(
        message:
            'Unable to reach AutoPay Manager server. Verify the backend is running and your network is connected.',
        isNetworkError: true,
      );
    }

    final response = error.response;
    if (response != null) {
      final status = response.statusCode;
      final data = response.data;
      if (data is Map<String, dynamic>) {
        final rawErrors = data['validationErrors'];
        final Map<String, String> fieldErrors = {};
        if (rawErrors is Map) {
          rawErrors.forEach((key, value) {
            if (key != null && value != null) {
              fieldErrors[key.toString()] = value.toString();
            }
          });
        }
        final msg = data['message']?.toString();
        return ApiException(
          message: (msg != null && msg.isNotEmpty)
              ? msg
              : _defaultStatusMessage(status),
          statusCode: status,
          validationErrors: fieldErrors,
        );
      }

      if (data is String && data.trim().isNotEmpty) {
        return ApiException(message: data.trim(), statusCode: status);
      }

      return ApiException(
        message: _defaultStatusMessage(status),
        statusCode: status,
      );
    }

    if (error.type == DioExceptionType.cancel) {
      return const ApiException(message: 'Request was cancelled.');
    }

    return const ApiException(
      message: 'A network error occurred. Please try again.',
      isNetworkError: true,
    );
  }

  static String _defaultStatusMessage(int? status) {
    switch (status) {
      case 400:
        return 'Please review the submitted details and try again.';
      case 401:
        return 'Your session has expired. Please sign in again.';
      case 403:
        return 'Access denied. You do not have permission for this action.';
      case 404:
        return 'The requested record was not found.';
      case 409:
        return 'This action conflicts with the current record state.';
      case 500:
      case 502:
      case 503:
        return 'Server error. Please try again shortly.';
      default:
        return 'Request failed${status != null ? ' ($status)' : ''}.';
    }
  }

  @override
  String toString() => message;
}
