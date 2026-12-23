import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/config/api_config.dart';
import '../../core/constants/app_constants.dart';
import '../../core/theme/app_colors.dart';
import '../../providers/auth_provider.dart';
import '../../providers/dashboard_provider.dart';
import '../../providers/notification_provider.dart';
import '../../providers/payment_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/state_views.dart';

/// Account settings & transparent environment/limitation overview.
class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  Future<void> _signOut(BuildContext context) async {
    final confirmed = await showConfirmDialog(
      context,
      title: 'Sign Out?',
      message:
          'Your session cookie and security token will be cleared from this device.',
      confirmLabel: 'Sign Out',
      isDestructive: true,
    );
    if (!confirmed || !context.mounted) return;

    final auth = context.read<AuthProvider>();
    context.read<DashboardProvider>().clear();
    context.read<SubscriptionProvider>().clear();
    context.read<PaymentProvider>().clear();
    context.read<NotificationProvider>().clear();
    await auth.logout();
    if (context.mounted) {
      Navigator.of(context).popUntil((route) => route.isFirst);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Account Settings')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
        children: [
          Card(
            child: Column(
              children: [
                ListTile(
                  leading: const Icon(
                    Icons.person_outline_rounded,
                    color: AppColors.brandAccent,
                  ),
                  title: const Text(
                    'Edit Profile',
                    style: TextStyle(fontWeight: FontWeight.w600),
                  ),
                  subtitle: const Text('Update your full name'),
                  trailing: const Icon(Icons.chevron_right_rounded),
                  onTap: () =>
                      Navigator.of(context).pushNamed(AppRoutes.profile),
                ),
                const Divider(),
                ListTile(
                  leading: const Icon(
                    Icons.lock_reset_rounded,
                    color: AppColors.textSecondary,
                  ),
                  title: const Text(
                    'Password Recovery',
                    style: TextStyle(fontWeight: FontWeight.w600),
                  ),
                  subtitle: const Text('Unavailable in current backend'),
                  trailing: const Icon(Icons.chevron_right_rounded),
                  onTap: () =>
                      Navigator.of(context).pushNamed(AppRoutes.forgotPassword),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),

          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Security & Session',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 12),
                  _infoRow(
                    'Authentication',
                    'HttpSession + JSESSIONID cookie',
                  ),
                  _infoRow('CSRF Protection', 'X-CSRF-TOKEN (Keystore stored)'),
                  _infoRow(
                    'Idle Timeout',
                    '${AppConstants.sessionTimeoutMinutes} minutes',
                  ),
                  _infoRow('Reminder Engine', 'Daily 9:00 AM IST (server)'),
                  if (!kReleaseMode) ...[
                    const Divider(height: 20),
                    _infoRow('Environment', ApiConfig.environmentLabel),
                    _infoRow('Backend URL', ApiConfig.baseUrl),
                  ],
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),

          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Not Yet Supported by Backend',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  const Text(
                    '• Self-service forgot / reset password\n'
                    '• Change password & email address update\n'
                    '• Account deletion\n'
                    '• Receipt / file uploads\n'
                    '• Server-sent push notifications (FCM)\n'
                    '• Server-side pagination on list endpoints',
                    style: TextStyle(
                      fontSize: 13,
                      height: 1.55,
                      color: AppColors.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),

          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'About',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  _infoRow('Application', AppConstants.appName),
                  _infoRow('Version', AppConstants.appVersion),
                  _infoRow('Theme', 'Light Mode (matches web)'),
                ],
              ),
            ),
          ),
          const SizedBox(height: 18),

          OutlinedButton.icon(
            onPressed: () => _signOut(context),
            style: OutlinedButton.styleFrom(
              foregroundColor: AppColors.error,
              side: const BorderSide(color: AppColors.errorBorder),
              backgroundColor: AppColors.errorBg,
            ),
            icon: const Icon(Icons.logout_rounded, size: 18),
            label: const Text('Sign Out'),
          ),
        ],
      ),
    );
  }

  static Widget _infoRow(String label, String value) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 5),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Expanded(
            flex: 4,
            child: Text(
              label,
              style: const TextStyle(
                fontSize: 13,
                color: AppColors.textSecondary,
              ),
            ),
          ),
          const SizedBox(width: 8),
          Expanded(
            flex: 6,
            child: Text(
              value,
              textAlign: TextAlign.right,
              style: const TextStyle(
                fontSize: 13,
                fontWeight: FontWeight.w600,
                color: AppColors.textPrimary,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
