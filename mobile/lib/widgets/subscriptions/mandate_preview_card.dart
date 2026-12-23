import 'package:flutter/material.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/subscription_model.dart';
import '../common/status_badge.dart';

/// Live mandate preview card matching React AddAutopayPage.jsx.
class MandatePreviewCard extends StatelessWidget {
  final String merchantName;
  final double amount;
  final BillingCycle billingCycle;
  final String paymentMethod;
  final DateTime nextPaymentDate;
  final AutopayStatus status;

  const MandatePreviewCard({
    super.key,
    required this.merchantName,
    required this.amount,
    required this.billingCycle,
    required this.paymentMethod,
    required this.nextPaymentDate,
    this.status = AutopayStatus.active,
  });

  @override
  Widget build(BuildContext context) {
    final monthlyImpact = Formatters.toMonthlyEquivalent(amount, billingCycle);

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        gradient: AppColors.cardPreviewGradient,
        borderRadius: BorderRadius.circular(24),
        boxShadow: [
          BoxShadow(
            color: AppColors.brandPrimary.withValues(alpha: 0.2),
            blurRadius: 20,
            offset: const Offset(0, 8),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                'LIVE MANDATE PREVIEW',
                style: TextStyle(
                  fontSize: 10.5,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 0.9,
                  color: AppColors.textOnDarkMuted,
                ),
              ),
              Container(
                decoration: BoxDecoration(
                  color: Colors.white.withValues(alpha: 0.92),
                  borderRadius: BorderRadius.circular(999),
                ),
                child: StatusBadge(status: status.apiValue),
              ),
            ],
          ),
          const SizedBox(height: 14),
          Text(
            merchantName.trim().isEmpty ? 'Merchant Name' : merchantName.trim(),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 19,
              fontWeight: FontWeight.w700,
              color: Colors.white,
            ),
          ),
          const SizedBox(height: 6),
          Row(
            crossAxisAlignment: CrossAxisAlignment.baseline,
            textBaseline: TextBaseline.alphabetic,
            children: [
              Flexible(
                child: Text(
                  Formatters.formatINR(amount),
                  style: const TextStyle(
                    fontSize: 26,
                    fontWeight: FontWeight.w800,
                    color: Colors.white,
                    fontFeatures: [FontFeature.tabularFigures()],
                  ),
                ),
              ),
              const SizedBox(width: 6),
              Text(
                '/ ${Formatters.formatCycleLabel(billingCycle)}',
                style: TextStyle(
                  fontSize: 13.5,
                  color: AppColors.textOnDarkMuted,
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(
                child: _metaItem(
                  'MONTHLY IMPACT',
                  '${Formatters.formatINR(monthlyImpact)} / mo',
                ),
              ),
              Expanded(
                child: _metaItem('FUNDING SOURCE', paymentMethod),
              ),
            ],
          ),
          const SizedBox(height: 10),
          Row(
            children: [
              Expanded(
                child: _metaItem(
                  'NEXT DEBIT DATE',
                  Formatters.formatDateDisplay(nextPaymentDate),
                ),
              ),
              Expanded(
                child: _metaItem('ALERT ENGINE', '9:00 AM IST'),
              ),
            ],
          ),
        ],
      ),
    );
  }

  static Widget _metaItem(String label, String value) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          label,
          style: TextStyle(
            fontSize: 10,
            fontWeight: FontWeight.w600,
            letterSpacing: 0.6,
            color: AppColors.textOnDarkMuted.withValues(alpha: 0.8),
          ),
        ),
        const SizedBox(height: 2),
        Text(
          value,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: const TextStyle(
            fontSize: 13,
            fontWeight: FontWeight.w600,
            color: Colors.white,
          ),
        ),
      ],
    );
  }
}
