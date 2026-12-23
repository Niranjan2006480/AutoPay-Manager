import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../providers/auth_provider.dart';
import '../../providers/dashboard_provider.dart';
import '../../providers/notification_provider.dart';
import '../../providers/payment_provider.dart';
import '../../providers/subscription_provider.dart';
import '../../routes/app_routes.dart';
import '../../widgets/common/brand_logo.dart';
import '../../widgets/common/offline_banner.dart';
import '../../widgets/common/state_views.dart';
import 'dashboard/dashboard_screen.dart';
import 'notifications/reminders_screen.dart';
import 'payments/payment_history_screen.dart';
import 'subscriptions/autopays_list_screen.dart';

/// Authenticated main navigation shell using a mobile-first bottom NavigationBar.
class HomeShell extends StatefulWidget {
  const HomeShell({super.key});

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int _selectedIndex = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      // Load dashboard & pending reminder badge on entry.
      context.read<DashboardProvider>().loadDashboard();
      context.read<NotificationProvider>().loadReminders();
    });
  }

  void _selectTab(int index) {
    if (index == 2) {
      // Center "Add" destination opens the dedicated Create Mandate screen.
      _openAddAutopay();
      return;
    }
    setState(() => _selectedIndex = index);

    // Lazy refresh tab data on first open so screens stay fresh without duplicate burst calls.
    if (index == 1 && !context.read<SubscriptionProvider>().hasLoaded) {
      context.read<SubscriptionProvider>().loadAutopays();
    } else if (index == 3 && !context.read<PaymentProvider>().hasLoaded) {
      context.read<PaymentProvider>().loadTransactions();
    } else if (index == 4 && !context.read<NotificationProvider>().hasLoaded) {
      context.read<NotificationProvider>().loadReminders();
    }
  }

  Future<void> _openAddAutopay() async {
    final created = await Navigator.of(context).pushNamed(AppRoutes.autopayForm);
    if (created == true && mounted) {
      await Future.wait([
        context.read<DashboardProvider>().loadDashboard(force: true),
        context.read<SubscriptionProvider>().loadAutopays(),
        context.read<NotificationProvider>().loadReminders(),
      ]);
    }
  }

  Future<void> _confirmLogout() async {
    final confirmed = await showConfirmDialog(
      context,
      title: 'Sign Out?',
      message: 'Your session cookie and security token will be cleared from this device.',
      confirmLabel: 'Sign Out',
      isDestructive: true,
    );
    if (!confirmed || !mounted) return;

    final auth = context.read<AuthProvider>();
    context.read<DashboardProvider>().clear();
    context.read<SubscriptionProvider>().clear();
    context.read<PaymentProvider>().clear();
    context.read<NotificationProvider>().clear();
    await auth.logout();
  }

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthProvider>().user;
    final pendingReminders = context.watch<NotificationProvider>().pendingCount;
    final initials = Formatters.initialsFromName(user?.fullName);

    final effectiveTabIndex = switch (_selectedIndex) {
      0 => 0,
      1 => 1,
      3 => 2,
      4 => 3,
      _ => 0,
    };

    return Scaffold(
      appBar: AppBar(
        titleSpacing: 16,
        title: const Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            BrandLogo(variant: BrandLogoVariant.emblem, size: 32),
            SizedBox(width: 10),
            Flexible(
              child: Text(
                'AutoPay Manager',
                overflow: TextOverflow.ellipsis,
                style: TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
              ),
            ),
          ],
        ),
        actions: [
          IconButton(
            tooltip: 'Recurring Calendar',
            onPressed: () =>
                Navigator.of(context).pushNamed(AppRoutes.calendar),
            icon: const Icon(Icons.calendar_month_rounded),
          ),
          PopupMenuButton<String>(
            tooltip: 'Account Menu',
            offset: const Offset(0, 48),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(18),
            ),
            onSelected: (value) {
              if (value == 'profile') {
                Navigator.of(context).pushNamed(AppRoutes.profile);
              } else if (value == 'settings') {
                Navigator.of(context).pushNamed(AppRoutes.settings);
              } else if (value == 'logout') {
                _confirmLogout();
              }
            },
            itemBuilder: (ctx) => [
              PopupMenuItem<String>(
                enabled: false,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      user?.fullName ?? 'User',
                      style: const TextStyle(
                        fontWeight: FontWeight.w700,
                        color: AppColors.textPrimary,
                        fontSize: 14,
                      ),
                    ),
                    Text(
                      user?.email ?? '',
                      style: const TextStyle(
                        color: AppColors.textSecondary,
                        fontSize: 12,
                      ),
                    ),
                  ],
                ),
              ),
              const PopupMenuDivider(),
              const PopupMenuItem<String>(
                value: 'profile',
                child: ListTile(
                  dense: true,
                  contentPadding: EdgeInsets.zero,
                  leading: Icon(Icons.person_outline_rounded, size: 20),
                  title: Text('Profile'),
                ),
              ),
              const PopupMenuItem<String>(
                value: 'settings',
                child: ListTile(
                  dense: true,
                  contentPadding: EdgeInsets.zero,
                  leading: Icon(Icons.settings_outlined, size: 20),
                  title: Text('Account Settings'),
                ),
              ),
              const PopupMenuDivider(),
              const PopupMenuItem<String>(
                value: 'logout',
                child: ListTile(
                  dense: true,
                  contentPadding: EdgeInsets.zero,
                  leading: Icon(
                    Icons.logout_rounded,
                    size: 20,
                    color: AppColors.error,
                  ),
                  title: Text(
                    'Sign Out',
                    style: TextStyle(color: AppColors.error),
                  ),
                ),
              ),
            ],
            child: Padding(
              padding: const EdgeInsets.only(right: 14, left: 4),
              child: CircleAvatar(
                radius: 17,
                backgroundColor: AppColors.brandPrimary,
                child: Text(
                  initials,
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w700,
                    color: Colors.white,
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
      body: Column(
        children: [
          const OfflineBanner(),
          Expanded(
            child: IndexedStack(
              index: effectiveTabIndex,
              children: [
                DashboardScreen(
                  onNavigateTab: _selectTab,
                  onOpenAddAutopay: _openAddAutopay,
                ),
                AutopaysListScreen(onOpenAddAutopay: _openAddAutopay),
                const PaymentHistoryScreen(),
                const RemindersScreen(),
              ],
            ),
          ),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _selectedIndex,
        onDestinationSelected: _selectTab,
        destinations: [
          const NavigationDestination(
            icon: Icon(Icons.grid_view_rounded),
            selectedIcon: Icon(Icons.grid_view_rounded),
            label: 'Overview',
          ),
          const NavigationDestination(
            icon: Icon(Icons.credit_card_outlined),
            selectedIcon: Icon(Icons.credit_card_rounded),
            label: 'Autopays',
          ),
          const NavigationDestination(
            icon: Icon(
              Icons.add_circle_outline_rounded,
              color: AppColors.brandAccent,
              size: 26,
            ),
            selectedIcon: Icon(
              Icons.add_circle_rounded,
              color: AppColors.brandAccent,
              size: 26,
            ),
            label: 'New',
          ),
          const NavigationDestination(
            icon: Icon(Icons.receipt_long_outlined),
            selectedIcon: Icon(Icons.receipt_long_rounded),
            label: 'Ledger',
          ),
          NavigationDestination(
            icon: Badge(
              isLabelVisible: pendingReminders > 0,
              backgroundColor: AppColors.error,
              label: Text(
                pendingReminders > 9 ? '9+' : '$pendingReminders',
                style: const TextStyle(fontSize: 10),
              ),
              child: const Icon(Icons.notifications_outlined),
            ),
            selectedIcon: Badge(
              isLabelVisible: pendingReminders > 0,
              backgroundColor: AppColors.error,
              label: Text(
                pendingReminders > 9 ? '9+' : '$pendingReminders',
                style: const TextStyle(fontSize: 10),
              ),
              child: const Icon(Icons.notifications_rounded),
            ),
            label: 'Alerts',
          ),
        ],
      ),
    );
  }
}
