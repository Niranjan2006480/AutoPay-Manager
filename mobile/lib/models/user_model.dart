/// Public user profile model matching com.autopaymanager.dto.response.UserResponse.
class UserModel {
  final int id;
  final String fullName;
  final String email;
  final String? createdAt;

  const UserModel({
    required this.id,
    required this.fullName,
    required this.email,
    this.createdAt,
  });

  factory UserModel.fromJson(Map<String, dynamic> json) {
    return UserModel(
      id: (json['id'] as num).toInt(),
      fullName: (json['fullName'] ?? '').toString(),
      email: (json['email'] ?? '').toString(),
      createdAt: json['createdAt']?.toString(),
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'fullName': fullName,
        'email': email,
        if (createdAt != null) 'createdAt': createdAt,
      };

  UserModel copyWith({
    int? id,
    String? fullName,
    String? email,
    String? createdAt,
  }) {
    return UserModel(
      id: id ?? this.id,
      fullName: fullName ?? this.fullName,
      email: email ?? this.email,
      createdAt: createdAt ?? this.createdAt,
    );
  }
}

/// Auth response matching com.autopaymanager.dto.response.AuthResponse.
class AuthResponseModel {
  final String message;
  final UserModel user;
  final String? csrfToken;

  const AuthResponseModel({
    required this.message,
    required this.user,
    this.csrfToken,
  });

  factory AuthResponseModel.fromJson(Map<String, dynamic> json) {
    return AuthResponseModel(
      message: (json['message'] ?? '').toString(),
      user: UserModel.fromJson(
        Map<String, dynamic>.from(json['user'] as Map),
      ),
      csrfToken: json['csrfToken']?.toString(),
    );
  }
}
