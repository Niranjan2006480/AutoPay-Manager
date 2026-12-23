import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';

/// Semantic pill badge matching React's `StatusBadge.jsx`.
class StatusBadge extends StatelessWidget {
  final String status;

  const StatusBadge({super.key, required this.status});

  @override
  Widget build(BuildContext context) {
    final normalized = status.toUpperCase();
    final (bg, border, fg) = _colorsFor(normalized);

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4.5),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: border),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(
              color: fg,
              shape: BoxShape.circle,
            ),
          ),
          const SizedBox(width: 5),
          Text(
            normalized.isEmpty ? '—' : normalized,
            style: TextStyle(
              fontSize: 10.5,
              fontWeight: FontWeight.w700,
              letterSpacing: 0.4,
              color: fg,
            ),
          ),
        ],
      ),
    );
  }

  (Color, Color, Color) _colorsFor(String status) {
    switch (status) {
      case 'ACTIVE':
      case 'SENT':
      case 'SUCCESSFUL':
      case 'SCHEDULED':
        return (
          AppColors.successBg,
          AppColors.successBorder,
          AppColors.successText,
        );
      case 'PAUSED':
        return (
          AppColors.warningBg,
          AppColors.warningBorder,
          AppColors.warningText,
        );
      case 'CANCELLED':
      case 'FAILED':
        return (
          AppColors.errorBg,
          AppColors.errorBorder,
          AppColors.errorText,
        );
      case 'PENDING':
        return (
          AppColors.infoBg,
          AppColors.infoBorder,
          AppColors.infoText,
        );
      default:
        return (
          AppColors.surfaceSubtle,
          AppColors.borderStrong,
          AppColors.textSecondary,
        );
    }
  }
}
