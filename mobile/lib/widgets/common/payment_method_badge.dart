import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';

/// Compact funding channel chip matching React's `PaymentMethodBadge.jsx`.
class PaymentMethodBadge extends StatelessWidget {
  final String method;

  const PaymentMethodBadge({super.key, required this.method});

  @override
  Widget build(BuildContext context) {
    final lower = method.toLowerCase();
    IconData icon = Icons.account_balance_wallet_outlined;
    Color bg = AppColors.surfaceSubtle;
    Color fg = AppColors.textSecondary;

    if (lower.contains('upi')) {
      icon = Icons.smartphone_rounded;
      bg = AppColors.brandAccentSoft;
      fg = AppColors.infoText;
    } else if (lower.contains('credit')) {
      icon = Icons.credit_card_rounded;
      bg = const Color(0xFFE8F1FC);
      fg = const Color(0xFF1F4E8C);
    } else if (lower.contains('debit')) {
      icon = Icons.credit_score_rounded;
      bg = AppColors.successBg;
      fg = AppColors.successText;
    } else if (lower.contains('bank')) {
      icon = Icons.account_balance_rounded;
      bg = AppColors.warningBg;
      fg = AppColors.warningText;
    }

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 13, color: fg),
          const SizedBox(width: 4),
          Flexible(
            child: Text(
              method.isEmpty ? 'Other' : method,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 11.5,
                fontWeight: FontWeight.w600,
                color: fg,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
