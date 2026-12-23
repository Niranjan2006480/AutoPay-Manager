import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../providers/auth_provider.dart';
import '../../providers/dashboard_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/payment_method_badge.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';
import '../../widgets/dashboard/dashboard_widgets.dart';

/// Mobile-first Home Dashboard displaying live data from `/api/autopays/summary`,
/// `/api/autopays`, and `/api/transactions`.
class DashboardScreen extends StatelessWidget {
  final ValueChanged<int> onNavigateTab;
  final VoidCallback onOpenAddAutopay;

  const DashboardScreen({
    super.key,
    required this.onNavigateTab,
    required this.onOpenAddAutopay,
  });

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthProvider>().user;
    final dashboard = context.watch<DashboardProvider>();
    final firstName = (user?.fullName ?? 'there').trim().split(RegExp(r'\s+')).first;

    if (dashboard.isLoading && !dashboard.hasLoaded) {
      return const LoadingView(message: 'Loading your live financial overview...');
    }

    if (dashboard.errorMessage != null && !dashboard.hasLoaded) {
      return ErrorStateView(
        message: dashboard.errorMessage!,
        onRetry: () => dashboard.loadDashboard(force: true),
      );
    }

    final summary = dashboard.summary;
    final totalMonthly = summary?.monthlyRecurringTotal ?? 0;

    return RefreshIndicator(
      color: AppColors.brandAccent,
      onRefresh: () => dashboard.loadDashboard(force: true),
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
        children: [
          if (dashboard.errorMessage != null) ...[
            AlertBanner(message: dashboard.errorMessage!, tone: BannerTone.error),
            const SizedBox(height: 12),
          ],

          // Welcome header
          Row(
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: const BoxDecoration(
                  color: AppColors.success,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 6),
              const Text(
                'FINANCIAL OVERVIEW',
                style: TextStyle(
                  fontSize: 11,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 0.9,
                  color: AppColors.brandAccent,
                ),
              ),
            ],
          ),
          const SizedBox(height: 4),
          Text(
            'Welcome back, $firstName',
            style: Theme.of(context).textTheme.headlineMedium,
          ),
          const SizedBox(height: 4),
          Text(
            'Monitor active mandates, upcoming debits, and scheduled alerts.',
            style: Theme.of(context).textTheme.bodyMedium,
          ),
          const SizedBox(height: 16),

          // Quick action pills
          Row(
            children: [
              Expanded(
                child: ElevatedButton.icon(
                  onPressed: onOpenAddAutopay,
                  icon: const Icon(Icons.add_circle_outline_rounded, size: 18),
                  label: const Text('New Mandate'),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: () => onNavigateTab(3),
                  icon: const Icon(Icons.receipt_long_rounded, size: 18),
                  label: const Text('Payments'),
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),

          // Hero Monthly Recurring Load card
          HeroMonthlyCard(
            monthlyTotal: totalMonthly,
            paidTransactionsCount: dashboard.successfulTransactionsCount,
            activeCount: summary?.activeAutopaysCount ?? 0,
          ),
          const SizedBox(height: 12),

          // Compact KPI Grid
          Row(
            children: [
              Expanded(
                child: KpiMetricCard(
                  label: 'Upcoming Debits',
                  value: '${summary?.upcomingPaymentsCount ?? 0}',
                  caption: 'Scheduled from today',
                  icon: Icons.event_repeat_rounded,
                  iconBg: const Color(0xFFE5F3F7),
                  iconColor: const Color(0xFF0F6B7A),
                  onTap: () => Navigator.of(context).pushNamed(AppRoutes.calendar),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: KpiMetricCard(
                  label: 'Active Mandates',
                  value: '${summary?.activeAutopaysCount ?? 0}',
                  caption: 'Of ${summary?.totalAutopaysCount ?? 0} total saved',
                  icon: Icons.check_circle_outline_rounded,
                  iconBg: AppColors.successBg,
                  iconColor: AppColors.success,
                  onTap: () => onNavigateTab(1),
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
          KpiMetricCard(
            label: 'Pending Reminders',
            value: '${summary?.pendingRemindersCount ?? 0}',
            caption: 'Processed daily at 9:00 AM IST',
            icon: Icons.notifications_active_outlined,
            iconBg: AppColors.warningBg,
            iconColor: AppColors.warning,
            onTap: () => onNavigateTab(4),
          ),
          const SizedBox(height: 14),

          // Cycle & Payment Method breakdowns
          BreakdownBarCard(
            title: 'Monthly Burn by Cycle',
            subtitle: 'Normalized ₹/month distribution',
            entries: dashboard.cycleBreakdown,
            totalMonthly: totalMonthly,
            barColor: AppColors.brandAccent,
            emptyMessage:
                'No active mandates yet. Add a mandate to visualize cycle allocation.',
          ),
          const SizedBox(height: 12),

          BreakdownBarCard(
            title: 'Funding Channel Exposure',
            subtitle: 'Monthly commitment by payment method',
            entries: dashboard.methodBreakdown,
            totalMonthly: totalMonthly,
            barColor: AppColors.success,
            emptyMessage: 'No active payment channels found yet.',
          ),
          const SizedBox(height: 14),

          // Upcoming Active Payments list
          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'Upcoming Payments',
                              style: Theme.of(context).textTheme.titleMedium,
                            ),
                            const SizedBox(height: 2),
                            Text(
                              'Active mandates due today or later',
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ],
                        ),
                      ),
                      TextButton(
                        onPressed: () => onNavigateTab(1),
                        child: const Text('See All'),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  if (summary == null || summary.upcomingPayments.isEmpty)
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 14),
                      child: Text(
                        'No upcoming active payments found.',
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    )
                  else
                    ...summary.upcomingPayments.map((ap) {
                      return InkWell(
                        borderRadius: BorderRadius.circular(14),
                        onTap: () async {
                          final changed = await Navigator.of(context).pushNamed(
                            AppRoutes.autopayDetail,
                            arguments: ap.id,
                          );
                          if (changed == true && context.mounted) {
                            dashboard.loadDashboard(force: true);
                          }
                        },
                        child: Padding(
                          padding: const EdgeInsets.symmetric(vertical: 10),
                          child: Row(
                            children: [
                              Container(
                                width: 40,
                                height: 40,
                                alignment: Alignment.center,
                                decoration: BoxDecoration(
                                  color: AppColors.brandAccentSoft,
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                child: Text(
                                  ap.merchantName.isNotEmpty
                                      ? ap.merchantName[0].toUpperCase()
                                      : 'A',
                                  style: const TextStyle(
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
                                      ap.merchantName,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w700,
                                        color: AppColors.textPrimary,
                                        fontSize: 14,
                                      ),
                                    ),
                                    const SizedBox(height: 3),
                                    Wrap(
                                      spacing: 6,
                                      runSpacing: 4,
                                      crossAxisAlignment: WrapCrossAlignment.center,
                                      children: [
                                        Text(
                                          Formatters.formatDateDisplay(
                                            ap.nextPaymentDate,
                                          ),
                                          style: const TextStyle(
                                            fontSize: 12,
                                            color: AppColors.textSecondary,
                                          ),
                                        ),
                                        PaymentMethodBadge(
                                          method: ap.paymentMethod,
                                        ),
                                      ],
                                    ),
                                  ],
                                ),
                              ),
                              const SizedBox(width: 8),
                              Column(
                                crossAxisAlignment: CrossAxisAlignment.end,
                                children: [
                                  Text(
                                    Formatters.formatINR(ap.amount),
                                    style: const TextStyle(
                                      fontSize: 14,
                                      fontWeight: FontWeight.w800,
                                      color: AppColors.textPrimary,
                                      fontFeatures: [FontFeature.tabularFigures()],
                                    ),
                                  ),
                                  Text(
                                    Formatters.formatCycleLabel(ap.billingCycle),
                                    style: const TextStyle(
                                      fontSize: 11,
                                      color: AppColors.textSecondary,
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      );
                    }),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),

          // Scheduled Alert Queue (Recent Reminders)
          Card(
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'Scheduled Alert Queue',
                              style: Theme.of(context).textTheme.titleMedium,
                            ),
                            const SizedBox(height: 2),
                            Text(
                              'Earliest reminders across mandates',
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ],
                        ),
                      ),
                      TextButton(
                        onPressed: () => onNavigateTab(4),
                        child: const Text('View All'),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  if (summary == null || summary.recentReminders.isEmpty)
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 14),
                      child: Text(
                        'No scheduled reminders yet.',
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    )
                  else
                    ...summary.recentReminders.map((rem) {
                      return Container(
                        margin: const EdgeInsets.only(bottom: 8),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: AppColors.surfaceSubtle,
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: AppColors.border),
                        ),
                        child: Row(
                          children: [
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    rem.merchantName,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: const TextStyle(
                                      fontSize: 13.5,
                                      fontWeight: FontWeight.w700,
                                      color: AppColors.textPrimary,
                                    ),
                                  ),
                                  const SizedBox(height: 3),
                                  Text(
                                    '${Formatters.formatDateDisplay(rem.reminderDate)} • ${rem.timingLabel} • ${Formatters.formatINR(rem.amount)}',
                                    style: const TextStyle(
                                      fontSize: 12,
                                      color: AppColors.textSecondary,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                            const SizedBox(width: 8),
                            StatusBadge(status: rem.reminderStatus.apiValue),
                          ],
                        ),
                      );
                    }),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
