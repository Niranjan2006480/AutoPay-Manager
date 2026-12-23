import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';

import 'core/constants/app_constants.dart';
import 'core/theme/app_theme.dart';
import 'models/subscription_model.dart';
import 'providers/auth_provider.dart';
import 'providers/dashboard_provider.dart';
import 'providers/notification_provider.dart';
import 'providers/payment_provider.dart';
import 'providers/subscription_provider.dart';
import 'routes/app_routes.dart';
import 'screens/auth/forgot_password_screen.dart';
import 'screens/auth/login_screen.dart';
import 'screens/auth/register_screen.dart';
import 'screens/calendar/recurring_calendar_screen.dart';
import 'screens/home_shell.dart';
import 'screens/profile/profile_screen.dart';
import 'screens/settings/settings_screen.dart';
import 'screens/splash/splash_screen.dart';
import 'screens/subscriptions/add_edit_autopay_screen.dart';
import 'screens/subscriptions/autopay_detail_screen.dart';
import 'services/api_service.dart';
import 'services/auth_service.dart';
import 'services/notification_service.dart';
import 'services/payment_service.dart';
import 'services/subscription_service.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await SystemChrome.setPreferredOrientations([
    DeviceOrientation.portraitUp,
    DeviceOrientation.portraitDown,
  ]);

  final apiService = await ApiService.create();
  runApp(AutoPayManagerApp(apiService: apiService));
}

class AutoPayManagerApp extends StatefulWidget {
  final ApiService apiService;

  const AutoPayManagerApp({super.key, required this.apiService});

  @override
  State<AutoPayManagerApp> createState() => _AutoPayManagerAppState();
}

class _AutoPayManagerAppState extends State<AutoPayManagerApp> {
  late final AuthService _authService;
  late final SubscriptionService _subscriptionService;
  late final PaymentService _paymentService;
  late final NotificationService _notificationService;

  late final AuthProvider _authProvider;
  late final DashboardProvider _dashboardProvider;
  late final SubscriptionProvider _subscriptionProvider;
  late final PaymentProvider _paymentProvider;
  late final NotificationProvider _notificationProvider;

  @override
  void initState() {
    super.initState();
    _authService = AuthService(widget.apiService);
    _subscriptionService = SubscriptionService(widget.apiService);
    _paymentService = PaymentService(widget.apiService);
    _notificationService = NotificationService(widget.apiService);

    _authProvider = AuthProvider(_authService);
    _dashboardProvider = DashboardProvider(_subscriptionService, _paymentService);
    _subscriptionProvider = SubscriptionProvider(_subscriptionService);
    _paymentProvider = PaymentProvider(_paymentService);
    _notificationProvider = NotificationProvider(_notificationService);

    widget.apiService.onSessionExpired = () {
      _dashboardProvider.clear();
      _subscriptionProvider.clear();
      _paymentProvider.clear();
      _notificationProvider.clear();
      _authProvider.handleSessionExpired();
    };
  }

  @override
  Widget build(BuildContext context) {
    return MultiProvider(
      providers: [
        ChangeNotifierProvider.value(value: _authProvider),
        ChangeNotifierProvider.value(value: _dashboardProvider),
        ChangeNotifierProvider.value(value: _subscriptionProvider),
        ChangeNotifierProvider.value(value: _paymentProvider),
        ChangeNotifierProvider.value(value: _notificationProvider),
      ],
      child: MaterialApp(
        title: AppConstants.appName,
        debugShowCheckedModeBanner: false,
        theme: AppTheme.light,
        home: const _AuthGate(),
        onGenerateRoute: _onGenerateRoute,
      ),
    );
  }

  Route<dynamic> _onGenerateRoute(RouteSettings settings) {
    switch (settings.name) {
      case AppRoutes.login:
        return MaterialPageRoute(builder: (_) => const LoginScreen());
      case AppRoutes.register:
        return MaterialPageRoute(builder: (_) => const RegisterScreen());
      case AppRoutes.forgotPassword:
        return MaterialPageRoute(builder: (_) => const ForgotPasswordScreen());
      case AppRoutes.home:
        return MaterialPageRoute(builder: (_) => const HomeShell());
      case AppRoutes.autopayForm:
        final existing = settings.arguments is SubscriptionModel
            ? settings.arguments as SubscriptionModel
            : null;
        return MaterialPageRoute<bool>(
          builder: (_) => AddEditAutopayScreen(existing: existing),
        );
      case AppRoutes.autopayDetail:
        final id = settings.arguments as int;
        return MaterialPageRoute<bool>(
          builder: (_) => AutopayDetailScreen(autopayId: id),
        );
      case AppRoutes.calendar:
        return MaterialPageRoute(
          builder: (_) => const RecurringCalendarScreen(),
        );
      case AppRoutes.profile:
        return MaterialPageRoute(builder: (_) => const ProfileScreen());
      case AppRoutes.settings:
        return MaterialPageRoute(builder: (_) => const SettingsScreen());
      default:
        return MaterialPageRoute(builder: (_) => const _AuthGate());
    }
  }
}

/// Switches reactively between Splash, Login, and authenticated HomeShell.
class _AuthGate extends StatelessWidget {
  const _AuthGate();

  @override
  Widget build(BuildContext context) {
    final status = context.watch<AuthProvider>().status;
    return switch (status) {
      AuthStatus.initializing => const SplashScreen(),
      AuthStatus.authenticated => const HomeShell(),
      AuthStatus.unauthenticated => const LoginScreen(),
    };
  }
}
