package com.autopaymanager.controller;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.AutopayStatus;
import com.autopaymanager.entity.BillingCycle;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.UserSessionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Form view for registering new autopay recurring payments linked to the logged-in user.
 */
@Route(value = "autopays/new", layout = MainLayout.class)
@PageTitle("Add Autopay | Autopay Manager")
public class AddAutopayView extends VerticalLayout implements BeforeEnterObserver {

    private final AutopayService autopayService;
    private final UserSessionService userSessionService;

    private final TextField merchantNameField = new TextField("Merchant Name");
    private final TextField amountField = new TextField("Amount ($)");
    private final ComboBox<BillingCycle> billingCycleCombo = new ComboBox<>("Billing Cycle");
    private final DatePicker nextPaymentDatePicker = new DatePicker("Next Payment Date");
    private final DatePicker lastPaymentDatePicker = new DatePicker("Last Payment Date (Optional)");
    private final ComboBox<String> paymentMethodCombo = new ComboBox<>("Payment Method");

    public AddAutopayView(AutopayService autopayService, UserSessionService userSessionService) {
        this.autopayService = autopayService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("background-color", "#f8fafc");

        createHeaderSection();
        createFormSection();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!userSessionService.isLoggedIn()) {
            event.forwardTo(LoginView.class);
        }
    }

    private void createHeaderSection() {
        H2 heading = new H2("Create New Autopay");
        heading.getStyle().set("margin", "0").set("color", "#0f172a");

        Paragraph description = new Paragraph("Set up recurring mandates, billing intervals, and reminder schedules.");
        description.getStyle().set("color", "#64748b").set("margin-top", "0.25rem");

        Button backButton = new Button("Back to List", VaadinIcon.ARROW_LEFT.create(), e ->
                UI.getCurrent().navigate(AutopayView.class));
        backButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        HorizontalLayout topBar = new HorizontalLayout(
                new VerticalLayout(heading, description),
                backButton
        );
        topBar.setWidthFull();
        topBar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        topBar.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

        add(topBar);
    }

    private void createFormSection() {
        Div formCard = new Div();
        formCard.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "2rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)")
                .set("max-width", "800px")
                .set("width", "100%");

        merchantNameField.setPlaceholder("e.g. Netflix, Spotify, Electric Utility");
        merchantNameField.setRequired(true);
        merchantNameField.setClearButtonVisible(true);

        amountField.setPlaceholder("e.g. 19.99");
        amountField.setRequired(true);
        amountField.setClearButtonVisible(true);

        billingCycleCombo.setItems(BillingCycle.values());
        billingCycleCombo.setItemLabelGenerator(Enum::name);
        billingCycleCombo.setPlaceholder("Select frequency");
        billingCycleCombo.setRequired(true);

        nextPaymentDatePicker.setPlaceholder("Select upcoming payment date");
        nextPaymentDatePicker.setMin(LocalDate.now());
        nextPaymentDatePicker.setRequired(true);

        lastPaymentDatePicker.setPlaceholder("Select past date if already billed");

        paymentMethodCombo.setItems("UPI", "Credit Card", "Debit Card", "Bank Account", "Other");
        paymentMethodCombo.setPlaceholder("Select payment mode");
        paymentMethodCombo.setRequired(true);

        FormLayout formLayout = new FormLayout();
        formLayout.add(
                merchantNameField,
                amountField,
                billingCycleCombo,
                paymentMethodCombo,
                nextPaymentDatePicker,
                lastPaymentDatePicker
        );
        formLayout.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("500px", 2)
        );

        Button saveButton = new Button("Save Autopay", VaadinIcon.CHECK.create(), e -> handleSave());
        saveButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button clearButton = new Button("Clear Form", e -> handleClear());
        clearButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        HorizontalLayout actions = new HorizontalLayout(saveButton, clearButton);
        actions.setSpacing(true);
        actions.getStyle().set("margin-top", "1.5rem");

        formCard.add(formLayout, actions);
        add(formCard);
    }

    private void handleSave() {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId == null) {
            showError("User session expired. Please sign in again.");
            UI.getCurrent().navigate(LoginView.class);
            return;
        }

        String merchant = merchantNameField.getValue();
        String amountText = amountField.getValue();
        BillingCycle cycle = billingCycleCombo.getValue();
        LocalDate nextDate = nextPaymentDatePicker.getValue();
        LocalDate lastDate = lastPaymentDatePicker.getValue();
        String method = paymentMethodCombo.getValue();

        // Basic field validations
        if (merchant == null || merchant.trim().isEmpty()) {
            showError("Merchant Name is required.");
            merchantNameField.focus();
            return;
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountText.trim());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Amount must be greater than zero.");
                amountField.focus();
                return;
            }
        } catch (Exception ex) {
            showError("Please enter a valid numeric amount (e.g. 29.99).");
            amountField.focus();
            return;
        }

        if (cycle == null) {
            showError("Please select a Billing Cycle.");
            billingCycleCombo.focus();
            return;
        }

        if (nextDate == null) {
            showError("Please select a Next Payment Date.");
            nextPaymentDatePicker.focus();
            return;
        }

        if (method == null || method.trim().isEmpty()) {
            showError("Please select a Payment Method.");
            paymentMethodCombo.focus();
            return;
        }

        try {
            Autopay autopay = new Autopay();
            autopay.setMerchantName(merchant.trim());
            autopay.setAmount(amount);
            autopay.setBillingCycle(cycle);
            autopay.setNextPaymentDate(nextDate);
            autopay.setLastPaymentDate(lastDate);
            autopay.setPaymentMethod(method.trim());
            autopay.setStatus(AutopayStatus.ACTIVE);

            // Delegate saving, user assignment, and automatic reminder generation to AutopayService
            autopayService.addAutopay(userId, autopay);

            Notification notification = Notification.show("Autopay for " + autopay.getMerchantName() + " created successfully!", 3500, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);

            handleClear();
            UI.getCurrent().navigate(AutopayView.class);

        } catch (Exception ex) {
            showError("Failed to save autopay: " + ex.getMessage());
        }
    }

    private void handleClear() {
        merchantNameField.clear();
        amountField.clear();
        billingCycleCombo.clear();
        nextPaymentDatePicker.clear();
        lastPaymentDatePicker.clear();
        paymentMethodCombo.clear();
    }

    private void showError(String message) {
        Notification notification = Notification.show(message, 3500, Notification.Position.MIDDLE);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
