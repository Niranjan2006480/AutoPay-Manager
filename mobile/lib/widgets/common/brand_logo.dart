import 'package:flutter/material.dart';

import '../../core/constants/app_constants.dart';
import '../../core/theme/app_colors.dart';

enum BrandLogoVariant { emblem, full }

/// Renders the official AutoPay Manager PNG assets reused from the React web app.
class BrandLogo extends StatelessWidget {
  final BrandLogoVariant variant;
  final double size;
  final bool onDark;

  const BrandLogo({
    super.key,
    this.variant = BrandLogoVariant.emblem,
    this.size = 40,
    this.onDark = false,
  });

  @override
  Widget build(BuildContext context) {
    final isFull = variant == BrandLogoVariant.full;
    final image = Image.asset(
      isFull ? AppConstants.fullLogoAsset : AppConstants.emblemAsset,
      height: size,
      width: isFull ? null : size,
      fit: BoxFit.contain,
      semanticLabel: AppConstants.appName,
    );

    if (!onDark) return image;

    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: isFull ? 14 : 8,
        vertical: 8,
      ),
      decoration: BoxDecoration(
        color: AppColors.surfaceWhite,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: AppColors.bgLavenderMist.withValues(alpha: 0.6),
        ),
        boxShadow: [
          BoxShadow(
            color: const Color(0xFF140A2C).withValues(alpha: 0.22),
            blurRadius: 18,
            offset: const Offset(0, 8),
          ),
        ],
      ),
      child: image,
    );
  }
}
