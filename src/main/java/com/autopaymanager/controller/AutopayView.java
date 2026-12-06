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
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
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
import java.util.List;

/**
 * View displaying the list of autopays for the currently logged-in user in a Vaadin Grid.
 * Supports Edit, Pause, Resume, and Cancel actions with ownership verification and confirmation.
 */
@Route(value = "autopays", layout = MainLayout.class)
@PageTitle("My Autopays | Autopay Manager")
public class AutopayView extends VerticalLayout implements BeforeEnterObserver {

    private final AutopayService autopayService;
    private final UserSessionService userSessionService;

    private final Grid<Autopay> autopayGrid = new Grid<>(Autopay.class, false);
    private final Div emptyState = new Div();

    public AutopayView(AutopayService autopayService, UserSessionService userSessionService) {
        this.autopayService = autopayService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("background-color", "#f8fafc");

        createHeaderSection();
        createGridSection();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!userSessionService.isLoggedIn()) {
            event.forwardTo(LoginView.class);
        } else {
            refreshGrid();
        }
    }

    private void createHeaderSection() {
        H2 heading = new H2("My Autopays");
        heading.getStyle().set("margin", "0").set("color", "#0f172a");

        Paragraph description = new Paragraph("View and manage all active, paused, and cancelled recurring bill payments.");
        description.getStyle().set("color", "#64748b").set("margin-top", "0.25rem");

        Button addAutopayButton = new Button("Add Autopay", VaadinIcon.PLUS.create(), e ->
                UI.getCurrent().navigate(AddAutopayView.class));
        addAutopayButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout topBar = new HorizontalLayout(
                new VerticalLayout(heading, description),
                addAutopayButton
        );
        topBar.setWidthFull();
        topBar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        topBar.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

        add(topBar);
    }

    private void createGridSection() {
        autopayGrid.addColumn(Autopay::getMerchantName)
                .setHeader("Merchant Name")
                .setAutoWidth(true)
                .setFlexGrow(1);

        autopayGrid.addColumn(a -> a.getAmount() != null ? "$" + a.getAmount().toPlainString() : "-")
                .setHeader("Amount")
                .setAutoWidth(true);

        autopayGrid.addColumn(Autopay::getBillingCycle)
                .setHeader("Billing Cycle")
                .setAutoWidth(true);

        autopayGrid.addColumn(Autopay::getNextPaymentDate)
                .setHeader("Next Payment Date")
                .setAutoWidth(true);

        autopayGrid.addColumn(Autopay::getPaymentMethod)
                .setHeader("Payment Method")
                .setAutoWidth(true);

        // Status Column with visual badge
        autopayGrid.addComponentColumn(autopay -> {
            Span badge = new Span(autopay.getStatus() != null ? autopay.getStatus().name() : "-");
            badge.getStyle()
                    .set("padding", "0.25rem 0.5rem")
                    .set("border-radius", "0.375rem")
                    .set("font-size", "0.75rem")
                    .set("font-weight", "600");

            if (autopay.getStatus() == AutopayStatus.ACTIVE) {
                badge.getStyle().set("background-color", "#dcfce7").set("color", "#15803d");
            } else if (autopay.getStatus() == AutopayStatus.PAUSED) {
                badge.getStyle().set("background-color", "#fef3c7").set("color", "#b45309");
            } else if (autopay.getStatus() == AutopayStatus.CANCELLED) {
                badge.getStyle().set("background-color", "#fee2e2").set("color", "#b91c1c");
            }

            return badge;
        }).setHeader("Status").setAutoWidth(true);

        // Actions Column: Edit, Pause/Resume, Cancel
        autopayGrid.addComponentColumn(autopay -> {
            HorizontalLayout actions = new HorizontalLayout();
            actions.setSpacing(true);
            actions.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

            // Cancelled autopays cannot be edited, paused, or resumed
            if (autopay.getStatus() == AutopayStatus.CANCELLED) {
                Span cancelledText = new Span("No actions available");
                cancelledText.getStyle()
                        .set("color", "#94a3b8")
                        .set("font-size", "0.8rem")
                        .set("font-style", "italic");
                actions.add(cancelledText);
                return actions;
            }

            // Edit button (for ACTIVE or PAUSED)
            Button editBtn = new Button("Edit", VaadinIcon.EDIT.create(), e -> openEditDialog(autopay));
            editBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);

            // Pause / Resume toggle button
            if (autopay.getStatus() == AutopayStatus.ACTIVE) {
                Button pauseBtn = new Button("Pause", VaadinIcon.PAUSE.create(), e -> handlePause(autopay));
                pauseBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_TERTIARY);
                actions.add(pauseBtn);
            } else if (autopay.getStatus() == AutopayStatus.PAUSED) {
                Button resumeBtn = new Button("Resume", VaadinIcon.PLAY.create(), e -> handleResume(autopay));
                resumeBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_SUCCESS, ButtonVariant.LUMO_TERTIARY);
                actions.add(resumeBtn);
            }

            actions.add(editBtn);

            // Cancel button (with confirmation)
            Button cancelBtn = new Button("Cancel", VaadinIcon.CLOSE_CIRCLE.create(), e -> openCancelConfirmDialog(autopay));
            cancelBtn.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            actions.add(cancelBtn);

            return actions;
        }).setHeader("Actions").setAutoWidth(true);

        // Friendly empty state display
        emptyState.getStyle()
                .set("padding", "3rem")
                .set("text-align", "center")
                .set("color", "#64748b");

        Span icon = new Span(VaadinIcon.CREDIT_CARD.create());
        icon.getStyle().set("font-size", "2.5rem").set("color", "#94a3b8");

        H2 emptyTitle = new H2("No Autopays Registered Yet");
        emptyTitle.getStyle().set("font-size", "1.15rem").set("margin-top", "0.75rem").set("color", "#1e293b");

        Paragraph emptyText = new Paragraph("Keep track of Netflix, electricity, insurance, and other subscriptions in one place.");
        emptyText.getStyle().set("color", "#94a3b8").set("margin-bottom", "1rem");

        Button startBtn = new Button("Add Your First Autopay", VaadinIcon.PLUS.create(), e ->
                UI.getCurrent().navigate(AddAutopayView.class));
        startBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        emptyState.add(icon, emptyTitle, emptyText, startBtn);

        autopayGrid.getStyle()
                .set("background-color", "#ffffff")
                .set("border-radius", "0.5rem")
                .set("border", "1px solid #e2e8f0");

        VerticalLayout cardContainer = new VerticalLayout(autopayGrid, emptyState);
        cardContainer.setSizeFull();
        cardContainer.setPadding(true);
        cardContainer.getStyle()
                .set("background-color", "#ffffff")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)");

        add(cardContainer);
    }

    private void refreshGrid() {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId != null) {
            List<Autopay> autopays = autopayService.getAutopaysByUserId(userId);
            autopayGrid.setItems(autopays);

            boolean hasData = !autopays.isEmpty();
            autopayGrid.setVisible(hasData);
            emptyState.setVisible(!hasData);
        }
    }

    private void handlePause(Autopay autopay) {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId == null) {
            UI.getCurrent().navigate(LoginView.class);
            return;
        }

        try {
            autopayService.pauseAutopay(autopay.getId(), userId);
            Notification notification = Notification.show("Autopay for " + autopay.getMerchantName() + " has been paused. Pending reminders suspended.", 3500, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_PRIMARY);
            refreshGrid();
        } catch (Exception ex) {
            Notification.show("Error: " + ex.getMessage(), 3500, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    private void handleResume(Autopay autopay) {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId == null) {
            UI.getCurrent().navigate(LoginView.class);
            return;
        }

        try {
            autopayService.resumeAutopay(autopay.getId(), userId);
            Notification notification = Notification.show("Autopay for " + autopay.getMerchantName() + " resumed to ACTIVE. Reminders regenerated.", 3500, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
            refreshGrid();
        } catch (Exception ex) {
            Notification.show("Error: " + ex.getMessage(), 3500, Notification.Position.MIDDLE)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }

    private void openCancelConfirmDialog(Autopay autopay) {
        Dialog confirmDialog = new Dialog();
        confirmDialog.setHeaderTitle("Cancel Subscription");

        Paragraph warning = new Paragraph("Are you sure you want to cancel the autopay subscription for "
                + autopay.getMerchantName() + " ($" + (autopay.getAmount() != null ? autopay.getAmount().toPlainString() : "0.00") + ")? "
                + "This action is permanent and cancels all pending reminders. Existing payment history will be preserved.");
        warning.getStyle().set("color", "#475569");

        Button confirmBtn = new Button("Yes, Cancel Autopay", e -> {
            Long userId = userSessionService.getLoggedInUserId();
            if (userId == null) {
                Notification.show("Session expired. Please sign in.", 3000, Notification.Position.MIDDLE);
                UI.getCurrent().navigate(LoginView.class);
                confirmDialog.close();
                return;
            }

            try {
                autopayService.cancelAutopay(autopay.getId(), userId);

                Notification notification = Notification.show("Autopay for " + autopay.getMerchantName() + " has been cancelled.", 3500, Notification.Position.TOP_CENTER);
                notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);

                confirmDialog.close();
                refreshGrid();
            } catch (Exception ex) {
                Notification.show("Error: " + ex.getMessage(), 4000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
                confirmDialog.close();
            }
        });
        confirmBtn.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_PRIMARY);

        Button keepBtn = new Button("Keep Autopay", e -> confirmDialog.close());
        keepBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        confirmDialog.getFooter().add(keepBtn, confirmBtn);
        confirmDialog.add(warning);
        confirmDialog.open();
    }

    private void openEditDialog(Autopay autopay) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Edit Autopay - " + autopay.getMerchantName());

        TextField merchantField = new TextField("Merchant Name");
        merchantField.setValue(autopay.getMerchantName() != null ? autopay.getMerchantName() : "");
        merchantField.setWidthFull();

        TextField amountField = new TextField("Amount ($)");
        amountField.setValue(autopay.getAmount() != null ? autopay.getAmount().toPlainString() : "");
        amountField.setWidthFull();

        ComboBox<BillingCycle> cycleCombo = new ComboBox<>("Billing Cycle");
        cycleCombo.setItems(BillingCycle.values());
        cycleCombo.setValue(autopay.getBillingCycle());
        cycleCombo.setWidthFull();

        DatePicker nextDatePicker = new DatePicker("Next Payment Date");
        nextDatePicker.setValue(autopay.getNextPaymentDate());
        nextDatePicker.setWidthFull();

        ComboBox<String> methodCombo = new ComboBox<>("Payment Method");
        methodCombo.setItems("UPI", "Credit Card", "Debit Card", "Bank Account", "Other");
        methodCombo.setValue(autopay.getPaymentMethod());
        methodCombo.setWidthFull();

        FormLayout form = new FormLayout(merchantField, amountField, cycleCombo, methodCombo, nextDatePicker);
        form.setWidthFull();

        Button saveBtn = new Button("Save Changes", VaadinIcon.CHECK.create(), e -> {
            Long userId = userSessionService.getLoggedInUserId();
            if (userId == null) {
                Notification.show("Session expired. Please sign in.", 3000, Notification.Position.MIDDLE);
                UI.getCurrent().navigate(LoginView.class);
                dialog.close();
                return;
            }

            String merchant = merchantField.getValue();
            String amountText = amountField.getValue();
            BillingCycle cycle = cycleCombo.getValue();
            LocalDate nextDate = nextDatePicker.getValue();
            String method = methodCombo.getValue();

            if (merchant == null || merchant.isBlank()) {
                Notification.show("Merchant Name is required.", 3000, Notification.Position.MIDDLE);
                return;
            }

            BigDecimal amount;
            try {
                amount = new BigDecimal(amountText.trim());
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    Notification.show("Amount must be greater than zero.", 3000, Notification.Position.MIDDLE);
                    return;
                }
            } catch (Exception ex) {
                Notification.show("Please enter a valid numeric amount.", 3000, Notification.Position.MIDDLE);
                return;
            }

            if (cycle == null) {
                Notification.show("Please select a billing cycle.", 3000, Notification.Position.MIDDLE);
                return;
            }

            if (nextDate == null) {
                Notification.show("Please select a next payment date.", 3000, Notification.Position.MIDDLE);
                return;
            }

            if (method == null || method.isBlank()) {
                Notification.show("Please select a payment method.", 3000, Notification.Position.MIDDLE);
                return;
            }

            try {
                Autopay updated = new Autopay();
                updated.setMerchantName(merchant.trim());
                updated.setAmount(amount);
                updated.setBillingCycle(cycle);
                updated.setNextPaymentDate(nextDate);
                updated.setPaymentMethod(method.trim());

                autopayService.updateAutopay(autopay.getId(), userId, updated);

                Notification notification = Notification.show("Autopay updated successfully!", 3000, Notification.Position.TOP_CENTER);
                notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);

                dialog.close();
                refreshGrid();
            } catch (Exception ex) {
                Notification.show("Error updating autopay: " + ex.getMessage(), 4000, Notification.Position.MIDDLE)
                        .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        saveBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        Button cancelBtn = new Button("Cancel", e -> dialog.close());
        cancelBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        dialog.getFooter().add(cancelBtn, saveBtn);
        dialog.add(form);
        dialog.open();
    }
}
