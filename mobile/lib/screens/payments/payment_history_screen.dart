import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/payment_model.dart';
import '../../providers/dashboard_provider.dart';
import '../../providers/payment_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';
import '../../widgets/subscriptions/record_payment_sheet.dart';

class PaymentHistoryScreen extends StatefulWidget {
  const PaymentHistoryScreen({super.key});

  @override
  State<PaymentHistoryScreen> createState() => _PaymentHistoryScreenState();
}

class _PaymentHistoryScreenState extends State<PaymentHistoryScreen> {
  final _searchController = TextEditingController();
  TransactionStatus? _statusFilter;
  int? _autopayFilterId;
  String _searchQuery = '';

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final pay = context.read<PaymentProvider>();
      final sub = context.read<SubscriptionProvider>();
      if (!pay.hasLoaded) pay.loadTransactions();
      if (!sub.hasLoaded) sub.loadAutopays();
    });
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _openRecordPayment() async {
    final subProvider = context.read<SubscriptionProvider>();
    if (!subProvider.hasLoaded) {
      await subProvider.loadAutopays();
    }
    if (!mounted) return;
    if (subProvider.autopays.isEmpty) {
      showAppSnackBar(
        context,
        'Add an autopay mandate first before recording payments.',
        isError: true,
      );
      return;
    }

    final initial = _autopayFilterId != null
        ? subProvider.findById(_autopayFilterId!)
        : null;

    final created = await RecordPaymentSheet.show(
      context,
      autopays: subProvider.autopays,
      initialAutopay: initial,
    );
    if (created != null && mounted) {
      showAppSnackBar(
        context,
        created.transactionStatus == TransactionStatus.successful
            ? 'Payment recorded! lastPaymentDate updated cleanly.'
            : 'Transaction logged (${created.transactionStatus.apiValue}).',
      );
      await Future.wait([
        context
            .read<PaymentProvider>()
            .loadTransactions(autopayId: _autopayFilterId),
        context.read<SubscriptionProvider>().loadAutopays(),
        context.read<DashboardProvider>().loadDashboard(force: true),
      ]);
    }
  }

  @override
  Widget build(BuildContext context) {
    final pay = context.watch<PaymentProvider>();
    final autopays = context.watch<SubscriptionProvider>().autopays;

    if (pay.isLoading && !pay.hasLoaded) {
      return const LoadingView(message: 'Loading payment history...');
    }

    if (pay.errorMessage != null && !pay.hasLoaded) {
      return ErrorStateView(
        message: pay.errorMessage!,
        onRetry: () => pay.loadTransactions(autopayId: _autopayFilterId),
      );
    }

    final query = _searchQuery.trim().toLowerCase();
    final filtered = pay.transactions.where((tx) {
      final matchesStatus =
          _statusFilter == null || tx.transactionStatus == _statusFilter;
      final matchesSearch = query.isEmpty ||
          tx.merchantName.toLowerCase().contains(query) ||
          tx.transactionReference.toLowerCase().contains(query);
      return matchesStatus && matchesSearch;
    }).toList();

    return RefreshIndicator(
      color: AppColors.brandAccent,
      onRefresh: () => pay.loadTransactions(autopayId: _autopayFilterId),
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Payment Ledger',
                      style: Theme.of(context).textTheme.headlineMedium,
                    ),
                    const SizedBox(height: 2),
                    Text(
                      'Verified debit history & manual logging',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                  ],
                ),
              ),
              ElevatedButton.icon(
                onPressed: _openRecordPayment,
                style: ElevatedButton.styleFrom(
                  padding: const EdgeInsets.symmetric(horizontal: 14),
                  minimumSize: const Size(0, 42),
                ),
                icon: const Icon(Icons.add_rounded, size: 18),
                label: const Text('Record'),
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Summary card
          Container(
            padding: const EdgeInsets.all(18),
            decoration: BoxDecoration(
              gradient: AppColors.heroGradient,
              borderRadius: BorderRadius.circular(22),
            ),
            child: Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'SUCCESSFUL VOLUME',
                        style: TextStyle(
                          fontSize: 10.5,
                          fontWeight: FontWeight.w700,
                          letterSpacing: 0.8,
                          color: AppColors.textOnDarkMuted,
                        ),
                      ),
                      const SizedBox(height: 4),
                      FittedBox(
                        fit: BoxFit.scaleDown,
                        alignment: Alignment.centerLeft,
                        child: Text(
                          Formatters.formatINR(pay.successfulVolume),
                          style: const TextStyle(
                            fontSize: 24,
                            fontWeight: FontWeight.w800,
                            color: Colors.white,
                            fontFeatures: [FontFeature.tabularFigures()],
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 12),
                _miniStat(
                  'Paid',
                  pay.countByStatus(TransactionStatus.successful),
                ),
                const SizedBox(width: 10),
                _miniStat(
                  'Pending',
                  pay.countByStatus(TransactionStatus.pending),
                ),
                const SizedBox(width: 10),
                _miniStat(
                  'Failed',
                  pay.countByStatus(TransactionStatus.failed),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),

          // Autopay dropdown filter
          if (autopays.isNotEmpty) ...[
            DropdownButtonFormField<int?>(
              initialValue: _autopayFilterId,
              isExpanded: true,
              decoration: const InputDecoration(
                labelText: 'Filter by Mandate',
                prefixIcon: Icon(Icons.filter_list_rounded, size: 20),
              ),
              items: [
                const DropdownMenuItem<int?>(
                  value: null,
                  child: Text('All Autopay Mandates'),
                ),
                ...autopays.map(
                  (ap) => DropdownMenuItem<int?>(
                    value: ap.id,
                    child: Text(
                      '${ap.merchantName} (${Formatters.formatINR(ap.amount)})',
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                ),
              ],
              onChanged: (val) {
                setState(() => _autopayFilterId = val);
                pay.loadTransactions(autopayId: val);
              },
            ),
            const SizedBox(height: 10),
          ],

          // Search box
          TextField(
            controller: _searchController,
            onChanged: (v) => setState(() => _searchQuery = v),
            decoration: InputDecoration(
              hintText: 'Search reference ID or merchant...',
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

          // Status chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                _statusChip('All', null, pay.countByStatus(null)),
                const SizedBox(width: 8),
                _statusChip(
                  'SUCCESSFUL',
                  TransactionStatus.successful,
                  pay.countByStatus(TransactionStatus.successful),
                ),
                const SizedBox(width: 8),
                _statusChip(
                  'PENDING',
                  TransactionStatus.pending,
                  pay.countByStatus(TransactionStatus.pending),
                ),
                const SizedBox(width: 8),
                _statusChip(
                  'FAILED',
                  TransactionStatus.failed,
                  pay.countByStatus(TransactionStatus.failed),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),

          if (filtered.isEmpty)
            EmptyStateView(
              icon: Icons.receipt_long_outlined,
              title: 'No Transactions Found',
              subtitle: pay.transactions.isEmpty
                  ? 'Record a payment on any mandate to build your verified ₹ history.'
                  : 'No entries match your current filter or search.',
              actionLabel:
                  pay.transactions.isEmpty && autopays.isNotEmpty
                      ? 'Record First Payment'
                      : null,
              onAction:
                  pay.transactions.isEmpty && autopays.isNotEmpty
                      ? _openRecordPayment
                      : null,
            )
          else
            ...filtered.map(
              (tx) => Container(
                margin: const EdgeInsets.only(bottom: 10),
                padding: const EdgeInsets.all(15),
                decoration: BoxDecoration(
                  color: AppColors.surfaceWhite,
                  borderRadius: BorderRadius.circular(18),
                  border: Border.all(color: AppColors.border),
                ),
                child: Row(
                  children: [
                    Container(
                      width: 40,
                      height: 40,
                      decoration: BoxDecoration(
                        color: AppColors.brandAccentSoft,
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: const Icon(
                        Icons.receipt_long_rounded,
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
                            tx.merchantName,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 14.5,
                              fontWeight: FontWeight.w700,
                              color: AppColors.textPrimary,
                            ),
                          ),
                          const SizedBox(height: 2),
                          Text(
                            '${tx.transactionReference} • ${Formatters.formatDateDisplay(tx.transactionDate)}',
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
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
                          Formatters.formatINR(tx.amount),
                          style: const TextStyle(
                            fontSize: 14.5,
                            fontWeight: FontWeight.w800,
                            color: AppColors.textPrimary,
                            fontFeatures: [FontFeature.tabularFigures()],
                          ),
                        ),
                        const SizedBox(height: 4),
                        StatusBadge(status: tx.transactionStatus.apiValue),
                      ],
                    ),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }

  Widget _statusChip(String label, TransactionStatus? value, int count) {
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

  static Widget _miniStat(String label, int count) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
      decoration: BoxDecoration(
        color: Colors.white.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(12),
      ),
      child: Column(
        children: [
          Text(
            '$count',
            style: const TextStyle(
              fontSize: 15,
              fontWeight: FontWeight.w800,
              color: Colors.white,
            ),
          ),
          Text(
            label,
            style: TextStyle(
              fontSize: 10,
              color: AppColors.textOnDarkMuted,
            ),
          ),
        ],
      ),
    );
  }
}
