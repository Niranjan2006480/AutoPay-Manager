import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';
import '../../widgets/common/brand_logo.dart';
import '../../widgets/common/state_views.dart';

/// Honest informational notice — backend does NOT implement password reset endpoints yet.
/// Per project rules, no fake/mock recovery flow is presented.
class ForgotPasswordScreen extends StatelessWidget {
  const ForgotPasswordScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Password Recovery')),
      body: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(20),
          child: Card(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Center(
                    child: BrandLogo(
                      variant: BrandLogoVariant.emblem,
                      size: 64,
                    ),
                  ),
                  const SizedBox(height: 18),
                  Text(
                    'Password Recovery Unavailable',
                    textAlign: TextAlign.center,
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                  const SizedBox(height: 10),
                  Text(
                    'The AutoPay Manager backend does not currently provide forgot-password '
                    'or email password-reset endpoints. Both the web platform and Android app '
                    'share the same authentication server.',
                    textAlign: TextAlign.center,
                    style: Theme.of(context).textTheme.bodyMedium,
                  ),
                  const SizedBox(height: 18),
                  const AlertBanner(
                    tone: BannerTone.info,
                    message:
                        'If you are locked out of your account, please contact your system '
                        'administrator to regain access. Self-service reset will become '
                        'available once backend email/reset APIs are added.',
                  ),
                  const SizedBox(height: 22),
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: AppColors.surfaceSubtle,
                      borderRadius: BorderRadius.circular(14),
                      border: Border.all(color: AppColors.border),
                    ),
                    child: const Row(
                      children: [
                        Icon(
                          Icons.shield_outlined,
                          size: 20,
                          color: AppColors.brandAccent,
                        ),
                        SizedBox(width: 10),
                        Expanded(
                          child: Text(
                            'No recovery email was sent and no password was modified.',
                            style: TextStyle(
                              fontSize: 12.5,
                              fontWeight: FontWeight.w500,
                              color: AppColors.textSecondary,
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 22),
                  ElevatedButton.icon(
                    onPressed: () => Navigator.of(context).pop(),
                    icon: const Icon(Icons.arrow_back_rounded, size: 18),
                    label: const Text('Back to Sign In'),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
