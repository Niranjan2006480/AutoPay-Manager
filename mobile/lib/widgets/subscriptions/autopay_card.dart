import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/subscription_model.dart';
import '../common/payment_method_badge.dart';
import '../common/status_badge.dart';

/// Mobile-first subscription card replacing the desktop table row.
class AutopayCard extends StatelessWidget {
  final SubscriptionModel autopay;
  final VoidCallback onTap;

  const AutopayCard({
    super.key,
    required this.autopay,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final initial = autopay.merchantName.trim().isNotEmpty
        ? autopay.merchantName.trim()[0].toUpperCase()
        : 'A';
    final monthlyEq = Formatters.toMonthlyEquivalent(
      autopay.amount,
      autopay.billingCycle,
    );

    return Material(
      color: AppColors.surfaceWhite,
      borderRadius: BorderRadius.circular(20),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(20),
        child: Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: AppColors.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Container(
                    width: 44,
                    height: 44,
                    alignment: Alignment.center,
                    decoration: BoxDecoration(
                      color: AppColors.brandAccentSoft,
                      borderRadius: BorderRadius.circular(14),
                    ),
                    child: Text(
                      initial,
                      style: const TextStyle(
                        fontSize: 18,
                        fontWeight: FontWeight.w800,
                        color: AppColors.brandPrimary,
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          autopay.merchantName,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: Theme.of(context).textTheme.titleMedium,
                        ),
                        const SizedBox(height: 2),
                        Text(
                          '${Formatters.formatCycleLabel(autopay.billingCycle)} • Next ${Formatters.formatDateDisplay(autopay.nextPaymentDate)}',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(width: 8),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      Text(
                        Formatters.formatINR(autopay.amount),
                        style: const TextStyle(
                          fontSize: 15.5,
                          fontWeight: FontWeight.w800,
                          color: AppColors.textPrimary,
                          fontFeatures: [FontFeature.tabularFigures()],
                        ),
                      ),
                      if (autopay.billingCycle != BillingCycle.monthly)
                        Text(
                          '≈ ${Formatters.formatINR(monthlyEq)}/mo',
                          style: const TextStyle(
                            fontSize: 11,
                            color: AppColors.textSecondary,
                            fontFeatures: [FontFeature.tabularFigures()],
                          ),
                        ),
                    ],
                  ),
                ],
              ),
              const SizedBox(height: 12),
              Row(
                children: [
                  Flexible(
                    child: PaymentMethodBadge(method: autopay.paymentMethod),
                  ),
                  const Spacer(),
                  StatusBadge(status: autopay.status.apiValue),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
