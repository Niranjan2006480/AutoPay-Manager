import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/notification_model.dart';
import '../../models/payment_model.dart';
import '../../models/subscription_model.dart';
import '../../providers/notification_provider.dart';
import '../../providers/payment_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/payment_method_badge.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';
import '../../widgets/subscriptions/record_payment_sheet.dart';

/// Dedicated mobile subscription detail view powered by:
/// - `GET /api/autopays/{id}`
/// - `GET /api/transactions/autopay/{id}`
/// - `GET /api/reminders/autopay/{id}`
/// Plus Edit, Pause, Resume, Record Payment, and Permanent Cancel actions.
class AutopayDetailScreen extends StatefulWidget {
  final int autopayId;

  const AutopayDetailScreen({super.key, required this.autopayId});

  @override
  State<AutopayDetailScreen> createState() => _AutopayDetailScreenState();
}

class _AutopayDetailScreenState extends State<AutopayDetailScreen> {
  SubscriptionModel? _autopay;
  List<PaymentModel> _transactions = const [];
  List<NotificationModel> _reminders = const [];
  bool _loading = true;
  bool _hasChanged = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _loadAll());
  }

  Future<void> _loadAll() async {
    setState(() {
      _loading = true;
      _error = null;
    });

    final subProvider = context.read<SubscriptionProvider>();
    final payProvider = context.read<PaymentProvider>();
    final remProvider = context.read<NotificationProvider>();

    final results = await Future.wait<dynamic>([
      subProvider.fetchById(widget.autopayId),
      payProvider.fetchForAutopay(widget.autopayId),
      remProvider.fetchForAutopay(widget.autopayId),
    ]);

    if (!mounted) return;
    final ap = results[0] as SubscriptionModel?;
    setState(() {
      _autopay = ap;
      _transactions = results[1] as List<PaymentModel>;
      _reminders = results[2] as List<NotificationModel>;
      _error = ap == null ? (subProvider.errorMessage ?? 'Mandate not found.') : null;
      _loading = false;
    });
  }

  Future<void> _pause() async {
    final ap = _autopay;
    if (ap == null) return;
    final updated = await context.read<SubscriptionProvider>().pauseAutopay(ap.id);
    if (!mounted) return;
    if (updated != null) {
      _hasChanged = true;
      showAppSnackBar(
        context,
        '${updated.merchantName} paused and pending reminders suspended.',
      );
      await _loadAll();
    } else {
      showAppSnackBar(
        context,
        context.read<SubscriptionProvider>().errorMessage ?? 'Failed to pause.',
        isError: true,
      );
    }
  }

  Future<void> _resume() async {
    final ap = _autopay;
    if (ap == null) return;
    final updated = await context.read<SubscriptionProvider>().resumeAutopay(ap.id);
    if (!mounted) return;
    if (updated != null) {
      _hasChanged = true;
      showAppSnackBar(
        context,
        '${updated.merchantName} resumed and fresh reminders generated.',
      );
      await _loadAll();
    } else {
      showAppSnackBar(
        context,
        context.read<SubscriptionProvider>().errorMessage ?? 'Failed to resume.',
        isError: true,
      );
    }
  }

  Future<void> _cancel() async {
    final ap = _autopay;
    if (ap == null) return;
    final confirmed = await showConfirmDialog(
      context,
      title: 'Cancel Mandate Permanently?',
      message:
          'Are you sure you want to cancel ${ap.merchantName} (${Formatters.formatINR(ap.amount)})?',
      note:
          'Cancellation is permanent: cancelled mandates cannot be resumed, all pending reminders are cancelled, and existing transaction history is preserved.',
      confirmLabel: 'Yes, Cancel',
      cancelLabel: 'Keep Mandate',
      isDestructive: true,
    );
    if (!confirmed || !mounted) return;

    final updated = await context.read<SubscriptionProvider>().cancelAutopay(ap.id);
    if (!mounted) return;
    if (updated != null) {
      _hasChanged = true;
      showAppSnackBar(context, '${updated.merchantName} permanently cancelled.');
      await _loadAll();
    } else {
      showAppSnackBar(
        context,
        context.read<SubscriptionProvider>().errorMessage ?? 'Failed to cancel.',
        isError: true,
      );
    }
  }

  Future<void> _edit() async {
    final ap = _autopay;
    if (ap == null) return;
    final updated = await Navigator.of(context).pushNamed(
      AppRoutes.autopayForm,
      arguments: ap,
    );
    if (updated == true && mounted) {
      _hasChanged = true;
      await _loadAll();
    }
  }

  Future<void> _recordPayment() async {
    final ap = _autopay;
    if (ap == null) return;
    final created = await RecordPaymentSheet.show(
      context,
      autopays: [ap],
      initialAutopay: ap,
    );
    if (created != null && mounted) {
      _hasChanged = true;
      showAppSnackBar(
        context,
        created.transactionStatus == TransactionStatus.successful
            ? 'Payment recorded! lastPaymentDate updated.'
            : 'Transaction recorded (${created.transactionStatus.apiValue}).',
      );
      await _loadAll();
    }
  }

  @override
  Widget build(BuildContext context) {
    final isBusy = context.watch<SubscriptionProvider>().busyAutopayId == widget.autopayId;

    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) {
          Navigator.of(context).pop(_hasChanged);
        }
      },
      child: Scaffold(
        appBar: AppBar(
          title: Text(_autopay?.merchantName ?? 'Mandate Details'),
          leading: BackButton(
            onPressed: () => Navigator.of(context).pop(_hasChanged),
          ),
          actions: [
            if (_autopay != null && _autopay!.status != AutopayStatus.cancelled)
              IconButton(
                tooltip: 'Edit Mandate',
                onPressed: isBusy ? null : _edit,
                icon: const Icon(Icons.edit_outlined),
              ),
          ],
        ),
        body: _loading
            ? const LoadingView(message: 'Loading mandate details...')
            : _error != null || _autopay == null
                ? ErrorStateView(
                    message: _error ?? 'Mandate not found.',
                    onRetry: _loadAll,
                  )
                : RefreshIndicator(
                    color: AppColors.brandAccent,
                    onRefresh: _loadAll,
                    child: ListView(
                      physics: const AlwaysScrollableScrollPhysics(),
                      padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                      children: [
                        // Header summary card
                        Container(
                          padding: const EdgeInsets.all(20),
                          decoration: BoxDecoration(
                            gradient: AppColors.cardPreviewGradient,
                            borderRadius: BorderRadius.circular(24),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                                children: [
                                  Text(
                                    'MANDATE #${_autopay!.id}',
                                    style: TextStyle(
                                      fontSize: 11,
                                      fontWeight: FontWeight.w700,
                                      letterSpacing: 0.9,
                                      color: AppColors.textOnDarkMuted,
                                    ),
                                  ),
                                  Container(
                                    decoration: BoxDecoration(
                                      color: Colors.white.withValues(alpha: 0.95),
                                      borderRadius: BorderRadius.circular(999),
                                    ),
                                    child: StatusBadge(
                                      status: _autopay!.status.apiValue,
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 12),
                              Text(
                                _autopay!.merchantName,
                                style: const TextStyle(
                                  fontSize: 22,
                                  fontWeight: FontWeight.w800,
                                  color: Colors.white,
                                ),
                              ),
                              const SizedBox(height: 6),
                              Text(
                                '${Formatters.formatINR(_autopay!.amount)} / ${Formatters.formatCycleLabel(_autopay!.billingCycle)}',
                                style: const TextStyle(
                                  fontSize: 20,
                                  fontWeight: FontWeight.w700,
                                  color: Colors.white,
                                  fontFeatures: [FontFeature.tabularFigures()],
                                ),
                              ),
                              if (_autopay!.billingCycle != BillingCycle.monthly)
                                Padding(
                                  padding: const EdgeInsets.only(top: 4),
                                  child: Text(
                                    '≈ ${Formatters.formatINR(Formatters.toMonthlyEquivalent(_autopay!.amount, _autopay!.billingCycle))}/month normalized',
                                    style: TextStyle(
                                      fontSize: 12.5,
                                      color: AppColors.textOnDarkMuted,
                                    ),
                                  ),
                                ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 14),

                        // Action Buttons
                        if (_autopay!.status != AutopayStatus.cancelled) ...[
                          Row(
                            children: [
                              if (_autopay!.status == AutopayStatus.active)
                                Expanded(
                                  child: OutlinedButton.icon(
                                    onPressed: isBusy ? null : _pause,
                                    icon: const Icon(Icons.pause_rounded, size: 18),
                                    label: const Text('Pause'),
                                  ),
                                ),
                              if (_autopay!.status == AutopayStatus.paused)
                                Expanded(
                                  child: ElevatedButton.icon(
                                    onPressed: isBusy ? null : _resume,
                                    icon: const Icon(Icons.play_arrow_rounded, size: 18),
                                    label: const Text('Resume'),
                                  ),
                                ),
                              const SizedBox(width: 10),
                              Expanded(
                                child: ElevatedButton.icon(
                                  onPressed: isBusy ? null : _recordPayment,
                                  icon: const Icon(
                                    Icons.receipt_long_rounded,
                                    size: 18,
                                  ),
                                  label: const Text('Record Pay'),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 10),
                          OutlinedButton.icon(
                            onPressed: isBusy ? null : _cancel,
                            style: OutlinedButton.styleFrom(
                              foregroundColor: AppColors.error,
                              side: const BorderSide(color: AppColors.errorBorder),
                              backgroundColor: AppColors.errorBg,
                            ),
                            icon: const Icon(Icons.delete_outline_rounded, size: 18),
                            label: const Text('Cancel Mandate Permanently'),
                          ),
                          const SizedBox(height: 16),
                        ] else ...[
                          const AlertBanner(
                            tone: BannerTone.warning,
                            message:
                                'This mandate is permanently cancelled. It cannot be edited or resumed, and its payment history is preserved below.',
                          ),
                          const SizedBox(height: 16),
                        ],

                        // Metadata Details Card
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(18),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Schedule & Channel',
                                  style: Theme.of(context).textTheme.titleMedium,
                                ),
                                const SizedBox(height: 12),
                                _detailRow(
                                  'Next Payment Date',
                                  Formatters.formatDateDisplay(
                                    _autopay!.nextPaymentDate,
                                  ),
                                ),
                                _detailRow(
                                  'Last Payment Date',
                                  _autopay!.lastPaymentDate != null
                                      ? Formatters.formatDateDisplay(
                                          _autopay!.lastPaymentDate,
                                        )
                                      : 'No payment logged',
                                ),
                                _detailRow(
                                  'Billing Cycle',
                                  Formatters.formatCycleLabel(
                                    _autopay!.billingCycle,
                                  ),
                                ),
                                Padding(
                                  padding: const EdgeInsets.symmetric(vertical: 6),
                                  child: Row(
                                    mainAxisAlignment:
                                        MainAxisAlignment.spaceBetween,
                                    children: [
                                      const Text(
                                        'Payment Method',
                                        style: TextStyle(
                                          fontSize: 13.5,
                                          color: AppColors.textSecondary,
                                        ),
                                      ),
                                      PaymentMethodBadge(
                                        method: _autopay!.paymentMethod,
                                      ),
                                    ],
                                  ),
                                ),
                                _detailRow(
                                  'Created',
                                  Formatters.formatDateDisplay(
                                    _autopay!.createdAt,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(height: 14),

                        // Linked Reminders
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(18),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Scheduled Reminders (${_reminders.length})',
                                  style: Theme.of(context).textTheme.titleMedium,
                                ),
                                const SizedBox(height: 10),
                                if (_reminders.isEmpty)
                                  Text(
                                    'No reminders scheduled for this mandate.',
                                    style: Theme.of(context).textTheme.bodySmall,
                                  )
                                else
                                  ..._reminders.map(
                                    (rem) => Padding(
                                      padding: const EdgeInsets.only(bottom: 8),
                                      child: Row(
                                        children: [
                                          const Icon(
                                            Icons.notifications_none_rounded,
                                            size: 18,
                                            color: AppColors.brandAccent,
                                          ),
                                          const SizedBox(width: 10),
                                          Expanded(
                                            child: Column(
                                              crossAxisAlignment:
                                                  CrossAxisAlignment.start,
                                              children: [
                                                Text(
                                                  Formatters.formatDateDisplay(
                                                    rem.reminderDate,
                                                  ),
                                                  style: const TextStyle(
                                                    fontWeight: FontWeight.w600,
                                                    color: AppColors.textPrimary,
                                                    fontSize: 13.5,
                                                  ),
                                                ),
                                                Text(
                                                  rem.timingLabel,
                                                  style: const TextStyle(
                                                    fontSize: 12,
                                                    color: AppColors.textSecondary,
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                          StatusBadge(
                                            status: rem.reminderStatus.apiValue,
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                              ],
                            ),
                          ),
                        ),
                        const SizedBox(height: 14),

                        // Linked Payment History
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(18),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Payment History (${_transactions.length})',
                                  style: Theme.of(context).textTheme.titleMedium,
                                ),
                                const SizedBox(height: 10),
                                if (_transactions.isEmpty)
                                  Text(
                                    'No transactions recorded for this mandate yet.',
                                    style: Theme.of(context).textTheme.bodySmall,
                                  )
                                else
                                  ..._transactions.map(
                                    (tx) => Padding(
                                      padding: const EdgeInsets.only(bottom: 10),
                                      child: Row(
                                        children: [
                                          Expanded(
                                            child: Column(
                                              crossAxisAlignment:
                                                  CrossAxisAlignment.start,
                                              children: [
                                                Text(
                                                  tx.transactionReference,
                                                  style: const TextStyle(
                                                    fontWeight: FontWeight.w700,
                                                    fontSize: 13,
                                                    color: AppColors.textPrimary,
                                                  ),
                                                ),
                                                Text(
                                                  Formatters.formatDateDisplay(
                                                    tx.transactionDate,
                                                  ),
                                                  style: const TextStyle(
                                                    fontSize: 12,
                                                    color: AppColors.textSecondary,
                                                  ),
                                                ),
                                              ],
                                            ),
                                          ),
                                          Column(
                                            crossAxisAlignment:
                                                CrossAxisAlignment.end,
                                            children: [
                                              Text(
                                                Formatters.formatINR(tx.amount),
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
                                              StatusBadge(
                                                status:
                                                    tx.transactionStatus.apiValue,
                                              ),
                                            ],
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                              ],
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
      ),
    );
  }

  static Widget _detailRow(String label, String value) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            label,
            style: const TextStyle(
              fontSize: 13.5,
              color: AppColors.textSecondary,
            ),
          ),
          Text(
            value,
            style: const TextStyle(
              fontSize: 13.5,
              fontWeight: FontWeight.w600,
              color: AppColors.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}
