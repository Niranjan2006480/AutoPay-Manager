import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/subscription_model.dart';
import '../../providers/dashboard_provider.dart';
import '../../providers/notification_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/subscriptions/autopay_card.dart';

class AutopaysListScreen extends StatefulWidget {
  final VoidCallback onOpenAddAutopay;

  const AutopaysListScreen({
    super.key,
    required this.onOpenAddAutopay,
  });

  @override
  State<AutopaysListScreen> createState() => _AutopaysListScreenState();
}

class _AutopaysListScreenState extends State<AutopaysListScreen> {
  final _searchController = TextEditingController();
  AutopayStatus? _statusFilter; // null == ALL
  String _searchQuery = '';

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final provider = context.read<SubscriptionProvider>();
      if (!provider.hasLoaded) {
        provider.loadAutopays();
      }
    });
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _openDetail(SubscriptionModel ap) async {
    final changed = await Navigator.of(context).pushNamed(
      AppRoutes.autopayDetail,
      arguments: ap.id,
    );
    if (changed == true && mounted) {
      await Future.wait([
        context.read<SubscriptionProvider>().loadAutopays(),
        context.read<DashboardProvider>().loadDashboard(force: true),
        context.read<NotificationProvider>().loadReminders(),
      ]);
    }
  }

  @override
  Widget build(BuildContext context) {
    final provider = context.watch<SubscriptionProvider>();

    if (provider.isLoading && !provider.hasLoaded) {
      return const LoadingView(message: 'Loading mandates...');
    }

    if (provider.errorMessage != null && !provider.hasLoaded) {
      return ErrorStateView(
        message: provider.errorMessage!,
        onRetry: provider.loadAutopays,
      );
    }

    final query = _searchQuery.trim().toLowerCase();
    final filtered = provider.autopays.where((ap) {
      final matchesStatus =
          _statusFilter == null || ap.status == _statusFilter;
      final matchesSearch = query.isEmpty ||
          ap.merchantName.toLowerCase().contains(query) ||
          ap.paymentMethod.toLowerCase().contains(query) ||
          ap.billingCycle.apiValue.toLowerCase().contains(query);
      return matchesStatus && matchesSearch;
    }).toList();

    final visibleActiveMonthly = filtered
        .where((ap) => ap.status == AutopayStatus.active)
        .fold<double>(
          0,
          (sum, ap) =>
              sum + Formatters.toMonthlyEquivalent(ap.amount, ap.billingCycle),
        );

    return RefreshIndicator(
      color: AppColors.brandAccent,
      onRefresh: provider.loadAutopays,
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
                      'My Autopays',
                      style: Theme.of(context).textTheme.headlineMedium,
                    ),
                    const SizedBox(height: 2),
                    Text(
                      'Active monthly shown: ${Formatters.formatINR(visibleActiveMonthly)}/mo',
                      style: const TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w600,
                        color: AppColors.brandAccent,
                        fontFeatures: [FontFeature.tabularFigures()],
                      ),
                    ),
                  ],
                ),
              ),
              IconButton.filledTonal(
                tooltip: 'Add Autopay',
                onPressed: widget.onOpenAddAutopay,
                style: IconButton.styleFrom(
                  backgroundColor: AppColors.brandAccentSoft,
                  foregroundColor: AppColors.brandAccent,
                ),
                icon: const Icon(Icons.add_rounded),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Search box
          TextField(
            controller: _searchController,
            onChanged: (v) => setState(() => _searchQuery = v),
            decoration: InputDecoration(
              hintText: 'Search merchant or payment mode...',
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

          // Horizontal status filter chips
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Row(
              children: [
                _FilterChip(
                  label: 'All',
                  count: provider.countByStatus(null),
                  selected: _statusFilter == null,
                  onTap: () => setState(() => _statusFilter = null),
                ),
                const SizedBox(width: 8),
                _FilterChip(
                  label: 'ACTIVE',
                  count: provider.countByStatus(AutopayStatus.active),
                  selected: _statusFilter == AutopayStatus.active,
                  onTap: () =>
                      setState(() => _statusFilter = AutopayStatus.active),
                ),
                const SizedBox(width: 8),
                _FilterChip(
                  label: 'PAUSED',
                  count: provider.countByStatus(AutopayStatus.paused),
                  selected: _statusFilter == AutopayStatus.paused,
                  onTap: () =>
                      setState(() => _statusFilter = AutopayStatus.paused),
                ),
                const SizedBox(width: 8),
                _FilterChip(
                  label: 'CANCELLED',
                  count: provider.countByStatus(AutopayStatus.cancelled),
                  selected: _statusFilter == AutopayStatus.cancelled,
                  onTap: () =>
                      setState(() => _statusFilter = AutopayStatus.cancelled),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),

          if (filtered.isEmpty)
            EmptyStateView(
              icon: Icons.credit_card_off_outlined,
              title: 'No Mandates Found',
              subtitle: provider.autopays.isEmpty
                  ? 'Create your first recurring subscription or utility mandate to start tracking ₹ debits.'
                  : 'No mandates match your current filter or search query.',
              actionLabel:
                  provider.autopays.isEmpty ? 'Add Your First Autopay' : null,
              onAction:
                  provider.autopays.isEmpty ? widget.onOpenAddAutopay : null,
            )
          else
            ...filtered.map(
              (ap) => Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: AutopayCard(
                  autopay: ap,
                  onTap: () => _openDetail(ap),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class _FilterChip extends StatelessWidget {
  final String label;
  final int count;
  final bool selected;
  final VoidCallback onTap;

  const _FilterChip({
    required this.label,
    required this.count,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    return ChoiceChip(
      selected: selected,
      onSelected: (_) => onTap(),
      label: Text('$label ($count)'),
      showCheckmark: false,
      backgroundColor: AppColors.surfaceWhite,
      selectedColor: AppColors.brandAccent,
      side: BorderSide(
        color: selected ? AppColors.brandAccent : AppColors.borderStrong,
      ),
      labelStyle: TextStyle(
        fontSize: 12.5,
        fontWeight: FontWeight.w600,
        color: selected ? Colors.white : AppColors.textPrimary,
      ),
      shape: const StadiumBorder(),
    );
  }
}
