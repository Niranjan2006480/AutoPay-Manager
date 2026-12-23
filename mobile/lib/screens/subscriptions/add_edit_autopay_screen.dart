import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/constants/app_constants.dart';
import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/subscription_model.dart';
import '../../providers/subscription_provider.dart';
import '../../widgets/common/state_views.dart';
import '../../widgets/common/status_badge.dart';
import '../../widgets/subscriptions/mandate_preview_card.dart';

/// Shared Create / Edit Autopay screen calling `POST /api/autopays` or `PUT /api/autopays/{id}`.
class AddEditAutopayScreen extends StatefulWidget {
  final SubscriptionModel? existing;

  const AddEditAutopayScreen({super.key, this.existing});

  bool get isEditing => existing != null;

  @override
  State<AddEditAutopayScreen> createState() => _AddEditAutopayScreenState();
}

class _AddEditAutopayScreenState extends State<AddEditAutopayScreen> {
  final _formKey = GlobalKey<FormState>();
  late TextEditingController _merchantController;
  late TextEditingController _amountController;
  late BillingCycle _billingCycle;
  late String _paymentMethod;
  late DateTime _nextPaymentDate;
  DateTime? _lastPaymentDate;

  @override
  void initState() {
    super.initState();
    final ap = widget.existing;
    _merchantController = TextEditingController(text: ap?.merchantName ?? '');
    _amountController = TextEditingController(
      text: ap != null ? ap.amount.toStringAsFixed(2) : '',
    );
    _billingCycle = ap?.billingCycle ?? BillingCycle.monthly;
    _paymentMethod = ap?.paymentMethod ?? AppConstants.paymentMethods.first;
    _nextPaymentDate =
        Formatters.parseIsoDate(ap?.nextPaymentDate) ?? DateTime.now();
    _lastPaymentDate = Formatters.parseIsoDate(ap?.lastPaymentDate);

    _merchantController.addListener(_refreshPreview);
    _amountController.addListener(_refreshPreview);
  }

  void _refreshPreview() => setState(() {});

  @override
  void dispose() {
    _merchantController.dispose();
    _amountController.dispose();
    super.dispose();
  }

  List<String> get _methodOptions {
    if (AppConstants.paymentMethods.contains(_paymentMethod)) {
      return AppConstants.paymentMethods;
    }
    return [_paymentMethod, ...AppConstants.paymentMethods];
  }

  Future<void> _pickNextDate() async {
    final now = DateTime.now();
    final firstDate = widget.isEditing
        ? DateTime(2020)
        : DateTime(now.year, now.month, now.day);
    final initial =
        _nextPaymentDate.isBefore(firstDate) ? firstDate : _nextPaymentDate;
    final picked = await showDatePicker(
      context: context,
      initialDate: initial,
      firstDate: firstDate,
      lastDate: DateTime(now.year + 10),
    );
    if (picked != null) {
      setState(() => _nextPaymentDate = picked);
    }
  }

  Future<void> _pickLastDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _lastPaymentDate ?? DateTime.now(),
      firstDate: DateTime(2020),
      lastDate: DateTime.now().add(const Duration(days: 30)),
    );
    if (picked != null) {
      setState(() => _lastPaymentDate = picked);
    }
  }

  Future<void> _submit() async {
    FocusScope.of(context).unfocus();
    if (!_formKey.currentState!.validate()) return;

    final amount = double.parse(_amountController.text.trim());
    final payload = AutopayRequestPayload(
      merchantName: _merchantController.text.trim(),
      amount: amount,
      billingCycle: _billingCycle,
      nextPaymentDate: Formatters.toIsoDate(_nextPaymentDate),
      lastPaymentDate: _lastPaymentDate != null
          ? Formatters.toIsoDate(_lastPaymentDate!)
          : null,
      paymentMethod: _paymentMethod,
    );

    final provider = context.read<SubscriptionProvider>();
    final result = widget.isEditing
        ? await provider.updateAutopay(widget.existing!.id, payload)
        : await provider.createAutopay(payload);

    if (!mounted) return;
    if (result != null) {
      showAppSnackBar(
        context,
        widget.isEditing
            ? '${result.merchantName} updated successfully.'
            : 'Mandate created with automated reminders!',
      );
      Navigator.of(context).pop(true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final provider = context.watch<SubscriptionProvider>();
    final parsedAmount = double.tryParse(_amountController.text.trim()) ?? 0.0;
    final milestones = Formatters.previewReminderMilestones(_nextPaymentDate);

    return Scaffold(
      appBar: AppBar(
        title: Text(widget.isEditing ? 'Edit Mandate' : 'New Autopay Mandate'),
      ),
      body: SafeArea(
        child: SingleChildScrollView(
          keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              // Live Mandate Preview
              MandatePreviewCard(
                merchantName: _merchantController.text,
                amount: parsedAmount,
                billingCycle: _billingCycle,
                paymentMethod: _paymentMethod,
                nextPaymentDate: _nextPaymentDate,
                status: widget.existing?.status ?? AutopayStatus.active,
              ),
              const SizedBox(height: 16),

              Card(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Form(
                    key: _formKey,
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        Text(
                          'Mandate Details',
                          style: Theme.of(context).textTheme.titleMedium,
                        ),
                        const SizedBox(height: 14),

                        if (provider.errorMessage != null) ...[
                          AlertBanner(
                            message: provider.errorMessage!,
                            tone: BannerTone.error,
                          ),
                          const SizedBox(height: 14),
                        ],

                        TextFormField(
                          controller: _merchantController,
                          textCapitalization: TextCapitalization.words,
                          textInputAction: TextInputAction.next,
                          decoration: InputDecoration(
                            labelText: 'Merchant / Provider Name',
                            hintText: 'e.g. JioFiber, Netflix India, LIC',
                            errorText: provider.fieldErrors['merchantName'],
                          ),
                          validator: (v) {
                            if (v == null || v.trim().isEmpty) {
                              return 'Merchant name is required';
                            }
                            if (v.trim().length > 255) {
                              return 'Must not exceed 255 characters';
                            }
                            return null;
                          },
                        ),
                        const SizedBox(height: 14),

                        TextFormField(
                          controller: _amountController,
                          keyboardType: const TextInputType.numberWithOptions(
                            decimal: true,
                          ),
                          textInputAction: TextInputAction.next,
                          decoration: InputDecoration(
                            labelText: 'Recurring Amount (₹)',
                            hintText: 'e.g. 999.00',
                            prefixIcon: const Icon(
                              Icons.currency_rupee_rounded,
                              size: 18,
                            ),
                            errorText: provider.fieldErrors['amount'],
                          ),
                          validator: (v) {
                            final parsed = double.tryParse((v ?? '').trim());
                            if (parsed == null || parsed <= 0) {
                              return 'Amount must be greater than ₹0.00';
                            }
                            if (parsed >= 100000000) {
                              return 'Amount exceeds max allowed limit';
                            }
                            return null;
                          },
                        ),
                        const SizedBox(height: 14),

                        DropdownButtonFormField<BillingCycle>(
                          initialValue: _billingCycle,
                          decoration: InputDecoration(
                            labelText: 'Billing Cycle',
                            errorText: provider.fieldErrors['billingCycle'],
                          ),
                          items: BillingCycle.values
                              .map(
                                (cycle) => DropdownMenuItem(
                                  value: cycle,
                                  child: Text(Formatters.formatCycleLabel(cycle)),
                                ),
                              )
                              .toList(),
                          onChanged: (val) {
                            if (val != null) setState(() => _billingCycle = val);
                          },
                        ),
                        const SizedBox(height: 14),

                        DropdownButtonFormField<String>(
                          initialValue: _paymentMethod,
                          decoration: InputDecoration(
                            labelText: 'Payment Method',
                            errorText: provider.fieldErrors['paymentMethod'],
                          ),
                          items: _methodOptions
                              .map(
                                (mode) => DropdownMenuItem(
                                  value: mode,
                                  child: Text(mode),
                                ),
                              )
                              .toList(),
                          onChanged: (val) {
                            if (val != null) {
                              setState(() => _paymentMethod = val);
                            }
                          },
                        ),
                        const SizedBox(height: 14),

                        InkWell(
                          onTap: _pickNextDate,
                          borderRadius: BorderRadius.circular(14),
                          child: InputDecorator(
                            decoration: InputDecoration(
                              labelText: 'Next Payment Date',
                              errorText: provider.fieldErrors['nextPaymentDate'],
                            ),
                            child: Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Text(
                                  Formatters.formatDateDisplay(_nextPaymentDate),
                                  style: const TextStyle(
                                    fontSize: 14.5,
                                    color: AppColors.textPrimary,
                                  ),
                                ),
                                const Icon(
                                  Icons.calendar_today_rounded,
                                  size: 18,
                                  color: AppColors.brandAccent,
                                ),
                              ],
                            ),
                          ),
                        ),

                        if (!widget.isEditing) ...[
                          const SizedBox(height: 14),
                          InkWell(
                            onTap: _pickLastDate,
                            borderRadius: BorderRadius.circular(14),
                            child: InputDecorator(
                              decoration: InputDecoration(
                                labelText: 'Last Payment Date (Optional)',
                                helperText:
                                    'Leave blank if not billed yet.',
                                suffixIcon: _lastPaymentDate != null
                                    ? IconButton(
                                        onPressed: () =>
                                            setState(() => _lastPaymentDate = null),
                                        icon: const Icon(
                                          Icons.close_rounded,
                                          size: 18,
                                        ),
                                      )
                                    : null,
                              ),
                              child: Text(
                                _lastPaymentDate != null
                                    ? Formatters.formatDateDisplay(
                                        _lastPaymentDate,
                                      )
                                    : 'Not set',
                                style: TextStyle(
                                  fontSize: 14.5,
                                  color: _lastPaymentDate != null
                                      ? AppColors.textPrimary
                                      : AppColors.textSecondary,
                                ),
                              ),
                            ),
                          ),
                        ],
                        const SizedBox(height: 20),

                        ElevatedButton.icon(
                          onPressed: provider.isSaving ? null : _submit,
                          icon: provider.isSaving
                              ? const SizedBox(
                                  width: 18,
                                  height: 18,
                                  child: CircularProgressIndicator(
                                    strokeWidth: 2.2,
                                    color: Colors.white,
                                  ),
                                )
                              : const Icon(Icons.check_rounded, size: 20),
                          label: Text(
                            provider.isSaving
                                ? 'Saving...'
                                : widget.isEditing
                                    ? 'Save Changes'
                                    : 'Save Autopay Mandate',
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 14),

              // Auto-Generated Reminders preview card
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(18),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      const Row(
                        children: [
                          Icon(
                            Icons.notifications_active_outlined,
                            size: 18,
                            color: AppColors.brandAccent,
                          ),
                          SizedBox(width: 8),
                          Expanded(
                            child: Text(
                              'Auto-Generated Reminders',
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w700,
                                color: AppColors.textPrimary,
                              ),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 3),
                      Text(
                        widget.isEditing
                            ? 'Changing next payment date regenerates pending reminders.'
                            : 'Backend skips dates in the past automatically.',
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                      const SizedBox(height: 12),
                      ...milestones.map(
                        (m) => Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: Row(
                            children: [
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      m.label,
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w600,
                                        fontSize: 13.5,
                                        color: AppColors.textPrimary,
                                      ),
                                    ),
                                    Text(
                                      Formatters.formatDateDisplay(m.date),
                                      style: const TextStyle(
                                        fontSize: 12,
                                        color: AppColors.textSecondary,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                              StatusBadge(
                                status: m.isPast ? 'SKIPPED' : 'SCHEDULED',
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
}
