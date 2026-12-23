import 'package:flutter/material.dart';
import 'package:provider/provider.dart';

import '../../core/theme/app_colors.dart';
import '../../core/utils/formatters.dart';
import '../../models/payment_model.dart';
import '../../models/subscription_model.dart';
import '../../providers/payment_provider.dart';
import '../common/state_views.dart';

/// Bottom sheet for recording a payment transaction via `POST /api/transactions`.
class RecordPaymentSheet extends StatefulWidget {
  final List<SubscriptionModel> autopays;
  final SubscriptionModel? initialAutopay;

  const RecordPaymentSheet({
    super.key,
    required this.autopays,
    this.initialAutopay,
  });

  static Future<PaymentModel?> show(
    BuildContext context, {
    required List<SubscriptionModel> autopays,
    SubscriptionModel? initialAutopay,
  }) {
    return showModalBottomSheet<PaymentModel>(
      context: context,
      isScrollControlled: true,
      builder: (_) => RecordPaymentSheet(
        autopays: autopays,
        initialAutopay: initialAutopay,
      ),
    );
  }

  @override
  State<RecordPaymentSheet> createState() => _RecordPaymentSheetState();
}

class _RecordPaymentSheetState extends State<RecordPaymentSheet> {
  final _formKey = GlobalKey<FormState>();
  late int? _selectedAutopayId;
  late TextEditingController _amountController;
  late TextEditingController _refController;
  late DateTime _transactionDate;
  TransactionStatus _status = TransactionStatus.successful;
  String? _localError;

  @override
  void initState() {
    super.initState();
    final initial = widget.initialAutopay ??
        (widget.autopays.isNotEmpty ? widget.autopays.first : null);
    _selectedAutopayId = initial?.id;
    _amountController = TextEditingController(
      text: initial != null ? initial.amount.toStringAsFixed(2) : '',
    );
    _refController = TextEditingController(
      text: Formatters.generateTransactionReference(),
    );
    _transactionDate = DateTime.now();
  }

  @override
  void dispose() {
    _amountController.dispose();
    _refController.dispose();
    super.dispose();
  }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _transactionDate,
      firstDate: DateTime(2020),
      lastDate: DateTime.now().add(const Duration(days: 365)),
    );
    if (picked != null) {
      setState(() => _transactionDate = picked);
    }
  }

  Future<void> _submit() async {
    setState(() => _localError = null);
    if (!_formKey.currentState!.validate()) return;
    if (_selectedAutopayId == null) {
      setState(() => _localError = 'Please select an autopay mandate.');
      return;
    }

    final amount = double.tryParse(_amountController.text.trim());
    if (amount == null || amount <= 0) {
      setState(() => _localError = 'Amount must be greater than ₹0.00.');
      return;
    }

    final provider = context.read<PaymentProvider>();
    final created = await provider.recordPayment(
      CreatePaymentPayload(
        autopayId: _selectedAutopayId!,
        amount: amount,
        transactionDate: Formatters.toIsoDate(_transactionDate),
        transactionStatus: _status,
        transactionReference: _refController.text.trim(),
      ),
    );

    if (!mounted) return;
    if (created != null) {
      Navigator.of(context).pop(created);
    } else {
      setState(() => _localError = provider.errorMessage);
    }
  }

  @override
  Widget build(BuildContext context) {
    final bottomInset = MediaQuery.of(context).viewInsets.bottom;
    final isSaving = context.watch<PaymentProvider>().isSaving;

    return Padding(
      padding: EdgeInsets.fromLTRB(20, 4, 20, bottomInset + 24),
      child: SingleChildScrollView(
        child: Form(
          key: _formKey,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Record Payment',
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: 4),
              Text(
                'Logs a payment transaction in the shared backend database.',
                style: Theme.of(context).textTheme.bodySmall,
              ),
              const SizedBox(height: 16),
              if (_localError != null) ...[
                AlertBanner(message: _localError!, tone: BannerTone.error),
                const SizedBox(height: 14),
              ],
              DropdownButtonFormField<int>(
                initialValue: _selectedAutopayId,
                decoration: const InputDecoration(labelText: 'Autopay Mandate'),
                isExpanded: true,
                items: widget.autopays
                    .map(
                      (ap) => DropdownMenuItem<int>(
                        value: ap.id,
                        child: Text(
                          '${ap.merchantName} — ${Formatters.formatINR(ap.amount)} (${ap.status.apiValue})',
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    )
                    .toList(),
                onChanged: widget.initialAutopay != null
                    ? null
                    : (val) {
                        setState(() {
                          _selectedAutopayId = val;
                          final chosen =
                              widget.autopays.where((a) => a.id == val).firstOrNull;
                          if (chosen != null) {
                            _amountController.text =
                                chosen.amount.toStringAsFixed(2);
                          }
                        });
                      },
              ),
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: TextFormField(
                      controller: _amountController,
                      keyboardType:
                          const TextInputType.numberWithOptions(decimal: true),
                      decoration:
                          const InputDecoration(labelText: 'Amount (₹)'),
                      validator: (v) {
                        final parsed = double.tryParse((v ?? '').trim());
                        if (parsed == null || parsed <= 0) {
                          return 'Enter > 0';
                        }
                        return null;
                      },
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: InkWell(
                      onTap: _pickDate,
                      borderRadius: BorderRadius.circular(14),
                      child: InputDecorator(
                        decoration:
                            const InputDecoration(labelText: 'Payment Date'),
                        child: Row(
                          mainAxisAlignment: MainAxisAlignment.spaceBetween,
                          children: [
                            Flexible(
                              child: Text(
                                Formatters.formatDateDisplay(_transactionDate),
                                overflow: TextOverflow.ellipsis,
                                style: const TextStyle(
                                  fontSize: 13.5,
                                  color: AppColors.textPrimary,
                                ),
                              ),
                            ),
                            const Icon(
                              Icons.calendar_today_rounded,
                              size: 16,
                              color: AppColors.brandAccent,
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              DropdownButtonFormField<TransactionStatus>(
                initialValue: _status,
                decoration: const InputDecoration(labelText: 'Payment Status'),
                items: TransactionStatus.values
                    .map(
                      (s) => DropdownMenuItem(
                        value: s,
                        child: Text(s.apiValue),
                      ),
                    )
                    .toList(),
                onChanged: (val) {
                  if (val != null) setState(() => _status = val);
                },
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _refController,
                decoration: InputDecoration(
                  labelText: 'Transaction Reference',
                  suffixIcon: IconButton(
                    tooltip: 'Generate new reference',
                    onPressed: () {
                      setState(() {
                        _refController.text =
                            Formatters.generateTransactionReference();
                      });
                    },
                    icon: const Icon(Icons.refresh_rounded, size: 20),
                  ),
                ),
                validator: (v) => (v == null || v.trim().isEmpty)
                    ? 'Reference is required'
                    : null,
              ),
              const SizedBox(height: 14),
              const AlertBanner(
                tone: BannerTone.info,
                message:
                    'Backend rule: recording a SUCCESSFUL payment updates only lastPaymentDate. nextPaymentDate stays unchanged.',
              ),
              const SizedBox(height: 18),
              SizedBox(
                width: double.infinity,
                child: ElevatedButton.icon(
                  onPressed: isSaving ? null : _submit,
                  icon: isSaving
                      ? const SizedBox(
                          width: 18,
                          height: 18,
                          child: CircularProgressIndicator(
                            strokeWidth: 2,
                            color: Colors.white,
                          ),
                        )
                      : const Icon(Icons.receipt_long_rounded, size: 18),
                  label: Text(isSaving ? 'Recording...' : 'Save Payment'),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
