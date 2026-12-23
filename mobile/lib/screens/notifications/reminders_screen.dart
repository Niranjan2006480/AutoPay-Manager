import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/notification_model.dart';
import '../../providers/dashboard_provider.dart';
import '../../providers/notification_provider.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';

class RemindersScreen extends StatefulWidget {
  const RemindersScreen({super.key});

  @override
  State<RemindersScreen> createState() => _RemindersScreenState();
}

class _RemindersScreenState extends State<RemindersScreen> {
  final _searchController = TextEditingController();
  ReminderStatus? _statusFilter = ReminderStatus.pending;
  String _searchQuery = '';

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final provider = context.read<NotificationProvider>();
      if (!provider.hasLoaded) provider.loadReminders();
    });
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _markSent(NotificationModel rem) async {
    final updated = await context.read<NotificationProvider>().markSent(rem.id);
    if (!mounted) return;
    if (updated != null) {
      showAppSnackBar(
        context,
        'Reminder for ${rem.merchantName} marked as SENT.',
      );
      context.read<DashboardProvider>().loadDashboard(force: true);
    } else {
      showAppSnackBar(
        context,
        context.read<NotificationProvider>().errorMessage ??
            'Could not mark reminder as sent.',
        isError: true,
      );
    }
  }

  Future<void> _cancelReminder(NotificationModel rem) async {
    final updated =
        await context.read<NotificationProvider>().cancelReminder(rem.id);
    if (!mounted) return;
    if (updated != null) {
      showAppSnackBar(
        context,
        'Reminder for ${rem.merchantName} cancelled.',
      );
      context.read<DashboardProvider>().loadDashboard(force: true);
    } else {
      showAppSnackBar(
        context,
        context.read<NotificationProvider>().errorMessage ??
            'Could not cancel reminder.',
        isError: true,
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final provider = context.watch<NotificationProvider>();

    if (provider.isLoading && !provider.hasLoaded) {
      return const LoadingView(message: 'Loading reminder alerts...');
    }

    if (provider.errorMessage != null && !provider.hasLoaded) {
      return ErrorStateView(
        message: provider.errorMessage!,
        onRetry: provider.loadReminders,
      );
    }

    final query = _searchQuery.trim().toLowerCase();
    final filtered = provider.reminders.where((rem) {
      final matchesStatus =
          _statusFilter == null || rem.reminderStatus == _statusFilter;
      final matchesSearch =
          query.isEmpty || rem.merchantName.toLowerCase().contains(query);
      return matchesStatus && matchesSearch;
    }).toList();

    return RefreshIndicator(
      color: AppColors.brandAccent,
      onRefresh: provider.loadReminders,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
        children: [
          Text(
            'Payment Reminders',
            style: Theme.of(context).textTheme.headlineMedium,
          ),
          const SizedBox(height: 2),
          Text(
            'Pre-debit alerts scheduled 7d, 1d, and payment day',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: 12),

          const AlertBanner(
            tone: BannerTone.info,
            icon: Icons.schedule_rounded,
            message:
                'Daily 9:00 AM IST Scheduler (Asia/Kolkata): due PENDING alerts move to SENT for ACTIVE mandates or CANCELLED if paused/cancelled. Server push (FCM) is not yet available.',
          ),
          const SizedBox(height: 12),

          TextField(
            controller: _searchController,
            onChanged: (v) => setState(() => _searchQuery = v),
            decoration: InputDecoration(
              hintText: 'Filter by merchant name...',
              prefixIcon: const Icon(Icons.search_rounded, size: 20),
              suffixIcon: _searchQuery.isNotEmpty
                  ? IconButton(
                      onPressed: () {
                        _searchController.clear();
                        setState(() => _searchQuery = '');
                      },
                      icon: const Icon(Icons.close_rounded, size: 18),
                    )
                  : null,
            ),
          ),
          const SizedBox(height: 12),

          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                _chip(
                  'Upcoming',
                  ReminderStatus.pending,
                  provider.countByStatus(ReminderStatus.pending),
                ),
                const SizedBox(width: 8),
                _chip(
                  'Sent',
                  ReminderStatus.sent,
                  provider.countByStatus(ReminderStatus.sent),
                ),
                const SizedBox(width: 8),
                _chip(
                  'Cancelled',
                  ReminderStatus.cancelled,
                  provider.countByStatus(ReminderStatus.cancelled),
                ),
                const SizedBox(width: 8),
                _chip('All', null, provider.countByStatus(null)),
              ],
            ),
          ),
          const SizedBox(height: 14),

          if (filtered.isEmpty)
            EmptyStateView(
              icon: Icons.notifications_off_outlined,
              title: 'No Reminders Found',
              subtitle: _statusFilter == ReminderStatus.pending
                  ? 'No pending reminders right now. Active mandates generate 7d, 1d, and due-day alerts automatically.'
                  : 'No reminders match the selected filter.',
            )
          else
            ...filtered.map((rem) {
              final isBusy = provider.busyReminderId == rem.id;
              return Container(
                margin: const EdgeInsets.only(bottom: 10),
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: AppColors.surfaceWhite,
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
                          width: 40,
                          height: 40,
                          decoration: BoxDecoration(
                            color: AppColors.brandAccentSoft,
                            borderRadius: BorderRadius.circular(12),
                          ),
                          child: const Icon(
                            Icons.notifications_active_outlined,
                            size: 20,
                            color: AppColors.brandAccent,
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                rem.merchantName,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 15,
                                  fontWeight: FontWeight.w700,
                                  color: AppColors.textPrimary,
                                ),
                              ),
                              const SizedBox(height: 2),
                              Text(
                                '${Formatters.formatDateDisplay(rem.reminderDate)} • ${rem.timingLabel}',
                                style: const TextStyle(
                                  fontSize: 12.5,
                                  color: AppColors.textSecondary,
                                ),
                              ),
                            ],
                          ),
                        ),
                        Column(
                          crossAxisAlignment: CrossAxisAlignment.end,
                          children: [
                            Text(
                              Formatters.formatINR(rem.amount),
                              style: const TextStyle(
                                fontSize: 14.5,
                                fontWeight: FontWeight.w800,
                                color: AppColors.textPrimary,
                                fontFeatures: [FontFeature.tabularFigures()],
                              ),
                            ),
                            const SizedBox(height: 4),
                            StatusBadge(status: rem.reminderStatus.apiValue),
                          ],
                        ),
                      ],
                    ),
                    if (rem.reminderStatus == ReminderStatus.pending) ...[
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          Expanded(
                            child: OutlinedButton.icon(
                              onPressed: isBusy ? null : () => _markSent(rem),
                              style: OutlinedButton.styleFrom(
                                minimumSize: const Size(0, 40),
                                foregroundColor: AppColors.successText,
                                side: const BorderSide(
                                  color: AppColors.successBorder,
                                ),
                                backgroundColor: AppColors.successBg,
                              ),
                              icon: const Icon(
                                Icons.check_circle_outline_rounded,
                                size: 17,
                              ),
                              label: const Text('Mark Sent'),
                            ),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: OutlinedButton.icon(
                              onPressed:
                                  isBusy ? null : () => _cancelReminder(rem),
                              style: OutlinedButton.styleFrom(
                                minimumSize: const Size(0, 40),
                                foregroundColor: AppColors.errorText,
                                side: const BorderSide(
                                  color: AppColors.errorBorder,
                                ),
                                backgroundColor: AppColors.errorBg,
                              ),
                              icon: const Icon(
                                Icons.cancel_outlined,
                                size: 17,
                              ),
                              label: const Text('Cancel'),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ],
                ),
              );
            }),
        ],
      ),
    );
  }

  Widget _chip(String label, ReminderStatus? value, int count) {
    final selected = _statusFilter == value;
    return ChoiceChip(
      selected: selected,
      onSelected: (_) => setState(() => _statusFilter = value),
      label: Text('$label ($count)'),
      showCheckmark: false,
      backgroundColor: AppColors.surfaceWhite,
      selectedColor: AppColors.brandAccent,
      side: BorderSide(
        color: selected ? AppColors.brandAccent : AppColors.borderStrong,
      ),
      labelStyle: TextStyle(
        fontSize: 12,
        fontWeight: FontWeight.w600,
        color: selected ? Colors.white : AppColors.textPrimary,
      ),
      shape: const StadiumBorder(),
    );
  }
}
