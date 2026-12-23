import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:table_calendar/table_calendar.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/notification_model.dart';
import '../../models/subscription_model.dart';
import '../../providers/notification_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';

class _CalendarEvent {
  final String title;
  final String subtitle;
  final double amount;
  final String status;
  final int autopayId;
  final bool isReminder;

  const _CalendarEvent({
    required this.title,
    required this.subtitle,
    required this.amount,
    required this.status,
    required this.autopayId,
    required this.isReminder,
  });
}

/// Read-only recurring payment calendar derived strictly from live backend records
/// (`GET /api/autopays` `nextPaymentDate` and `GET /api/reminders` `reminderDate`).
class RecurringCalendarScreen extends StatefulWidget {
  const RecurringCalendarScreen({super.key});

  @override
  State<RecurringCalendarScreen> createState() =>
      _RecurringCalendarScreenState();
}

class _RecurringCalendarScreenState extends State<RecurringCalendarScreen> {
  DateTime _focusedDay = DateTime.now();
  DateTime _selectedDay = DateTime.now();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _loadData());
  }

  Future<void> _loadData() async {
    await Future.wait([
      context.read<SubscriptionProvider>().loadAutopays(),
      context.read<NotificationProvider>().loadReminders(),
    ]);
  }

  DateTime _dateOnly(DateTime d) => DateTime(d.year, d.month, d.day);

  Map<DateTime, List<_CalendarEvent>> _buildEvents(
    List<SubscriptionModel> autopays,
    List<NotificationModel> reminders,
  ) {
    final map = <DateTime, List<_CalendarEvent>>{};

    for (final ap in autopays) {
      if (ap.status == AutopayStatus.cancelled) continue;
      final date = Formatters.parseIsoDate(ap.nextPaymentDate);
      if (date == null) continue;
      final key = _dateOnly(date);
      map.putIfAbsent(key, () => []).add(
            _CalendarEvent(
              title: ap.merchantName,
              subtitle:
                  'Debit due • ${Formatters.formatCycleLabel(ap.billingCycle)} (${ap.paymentMethod})',
              amount: ap.amount,
              status: ap.status.apiValue,
              autopayId: ap.id,
              isReminder: false,
            ),
          );
    }

    for (final rem in reminders) {
      if (rem.reminderStatus == ReminderStatus.cancelled) continue;
      final date = Formatters.parseIsoDate(rem.reminderDate);
      if (date == null) continue;
      final key = _dateOnly(date);
      map.putIfAbsent(key, () => []).add(
            _CalendarEvent(
              title: rem.merchantName,
              subtitle: 'Reminder • ${rem.timingLabel}',
              amount: rem.amount,
              status: rem.reminderStatus.apiValue,
              autopayId: rem.autopayId,
              isReminder: true,
            ),
          );
    }

    return map;
  }

  @override
  Widget build(BuildContext context) {
    final subProvider = context.watch<SubscriptionProvider>();
    final remProvider = context.watch<NotificationProvider>();
    final isLoading = (subProvider.isLoading && !subProvider.hasLoaded) ||
        (remProvider.isLoading && !remProvider.hasLoaded);

    final eventsMap = _buildEvents(subProvider.autopays, remProvider.reminders);
    final selectedEvents = eventsMap[_dateOnly(_selectedDay)] ?? const [];

    return Scaffold(
      appBar: AppBar(title: const Text('Recurring Calendar')),
      body: isLoading
          ? const LoadingView(message: 'Loading live payment dates...')
          : RefreshIndicator(
              color: AppColors.brandAccent,
              onRefresh: _loadData,
              child: ListView(
                physics: const AlwaysScrollableScrollPhysics(),
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
                children: [
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(10),
                      child: TableCalendar<_CalendarEvent>(
                        firstDay: DateTime.now().subtract(
                          const Duration(days: 365),
                        ),
                        lastDay: DateTime.now().add(
                          const Duration(days: 365 * 2),
                        ),
                        focusedDay: _focusedDay,
                        selectedDayPredicate: (day) =>
                            isSameDay(day, _selectedDay),
                        eventLoader: (day) =>
                            eventsMap[_dateOnly(day)] ?? const [],
                        onDaySelected: (selected, focused) {
                          setState(() {
                            _selectedDay = selected;
                            _focusedDay = focused;
                          });
                        },
                        onPageChanged: (focused) => _focusedDay = focused,
                        headerStyle: const HeaderStyle(
                          formatButtonVisible: false,
                          titleCentered: true,
                          titleTextStyle: TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w700,
                            color: AppColors.textPrimary,
                          ),
                        ),
                        calendarStyle: CalendarStyle(
                          todayDecoration: BoxDecoration(
                            color: AppColors.brandAccentSoft,
                            shape: BoxShape.circle,
                          ),
                          todayTextStyle: const TextStyle(
                            color: AppColors.brandPrimary,
                            fontWeight: FontWeight.w700,
                          ),
                          selectedDecoration: const BoxDecoration(
                            color: AppColors.brandAccent,
                            shape: BoxShape.circle,
                          ),
                          markerDecoration: const BoxDecoration(
                            color: AppColors.brandPrimary,
                            shape: BoxShape.circle,
                          ),
                          markersMaxCount: 3,
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                  const AlertBanner(
                    tone: BannerTone.info,
                    message:
                        'Shows scheduled nextPaymentDate debits and reminderDate alerts directly from your backend records.',
                  ),
                  const SizedBox(height: 16),
                  Text(
                    Formatters.formatDateDisplay(_selectedDay),
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  if (selectedEvents.isEmpty)
                    const Card(
                      child: Padding(
                        padding: EdgeInsets.all(20),
                        child: Text(
                          'No scheduled debits or reminders on this date.',
                          style: TextStyle(color: AppColors.textSecondary),
                        ),
                      ),
                    )
                  else
                    ...selectedEvents.map(
                      (ev) => Container(
                        margin: const EdgeInsets.only(bottom: 10),
                        child: Material(
                          color: AppColors.surfaceWhite,
                          borderRadius: BorderRadius.circular(18),
                          child: InkWell(
                            borderRadius: BorderRadius.circular(18),
                            onTap: () => Navigator.of(context).pushNamed(
                              AppRoutes.autopayDetail,
                              arguments: ev.autopayId,
                            ),
                            child: Container(
                              padding: const EdgeInsets.all(14),
                              decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(18),
                                border: Border.all(color: AppColors.border),
                              ),
                              child: Row(
                                children: [
                                  Container(
                                    width: 38,
                                    height: 38,
                                    decoration: BoxDecoration(
                                      color: ev.isReminder
                                          ? AppColors.warningBg
                                          : AppColors.brandAccentSoft,
                                      borderRadius: BorderRadius.circular(12),
                                    ),
                                    child: Icon(
                                      ev.isReminder
                                          ? Icons.notifications_active_outlined
                                          : Icons.event_repeat_rounded,
                                      size: 20,
                                      color: ev.isReminder
                                          ? AppColors.warningText
                                          : AppColors.brandAccent,
                                    ),
                                  ),
                                  const SizedBox(width: 12),
                                  Expanded(
                                    child: Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          ev.title,
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                          style: const TextStyle(
                                            fontWeight: FontWeight.w700,
                                            fontSize: 14,
                                            color: AppColors.textPrimary,
                                          ),
                                        ),
                                        Text(
                                          ev.subtitle,
                                          style: const TextStyle(
                                            fontSize: 12,
                                            color: AppColors.textSecondary,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 8),
                                  Column(
                                    crossAxisAlignment: CrossAxisAlignment.end,
                                    children: [
                                      Text(
                                        Formatters.formatINR(ev.amount),
                                        style: const TextStyle(
                                          fontWeight: FontWeight.w800,
                                          fontSize: 13.5,
                                          color: AppColors.textPrimary,
                                          fontFeatures: [
                                            FontFeature.tabularFigures(),
                                          ],
                                        ),
                                      ),
                                      const SizedBox(height: 3),
                                      StatusBadge(status: ev.status),
                                    ],
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                ],
              ),
            ),
    );
  }
}
