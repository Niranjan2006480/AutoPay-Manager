package com.autopaymanager.controller;

import com.autopaymanager.entity.Autopay;
import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.service.AutopayService;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.UserSessionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Fintech-style dashboard view displaying live financial metrics,
 * active autopays count, monthly recurring total, upcoming debits, and pending reminders.
 * Filtered strictly by the currently logged-in user.
 */
@Route(value = "dashboard", layout = MainLayout.class)
@RouteAlias(value = "", layout = MainLayout.class)
@PageTitle("Dashboard | Autopay Manager")
public class DashboardView extends VerticalLayout implements BeforeEnterObserver {

    private final AutopayService autopayService;
    private final ReminderService reminderService;
    private final UserSessionService userSessionService;

    // Card Value Headers
    private final H3 activeAutopaysValue = new H3("0");
    private final H3 monthlyExpensesValue = new H3("$0.00");
    private final H3 upcomingPaymentsValue = new H3("0");
    private final H3 pendingRemindersValue = new H3("0");

    // Upcoming Payments List / Grid
    private final Grid<Autopay> upcomingGrid = new Grid<>(Autopay.class, false);
    private final Div upcomingEmpty = new Div();

    // Recent Reminders List / Grid
    private final Grid<Reminder> recentRemindersGrid = new Grid<>(Reminder.class, false);
    private final Div remindersEmpty = new Div();

    public DashboardView(AutopayService autopayService,
                         ReminderService reminderService,
                         UserSessionService userSessionService) {
        this.autopayService = autopayService;
        this.reminderService = reminderService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("background-color", "#f8fafc");

        createHeaderSection();
        createSummaryCardsSection();
        createContentSections();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!userSessionService.isLoggedIn()) {
            event.forwardTo(LoginView.class);
        } else {
            refreshDashboardData();
        }
    }

    private void createHeaderSection() {
        H2 heading = new H2("Financial Overview");
        heading.getStyle().set("margin", "0").set("color", "#0f172a");

        Paragraph description = new Paragraph("Track active autopays, upcoming debits, and monthly commitments at a glance.");
        description.getStyle().set("color", "#64748b").set("margin-top", "0.25rem");

        Button addAutopayBtn = new Button("Add Autopay", VaadinIcon.PLUS.create(), e ->
                UI.getCurrent().navigate(AddAutopayView.class));
        addAutopayBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        HorizontalLayout topBar = new HorizontalLayout(
                new VerticalLayout(heading, description),
                addAutopayBtn
        );
        topBar.setWidthFull();
        topBar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        topBar.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

        add(topBar);
    }

    private void createSummaryCardsSection() {
        HorizontalLayout cardsLayout = new HorizontalLayout();
        cardsLayout.setWidthFull();
        cardsLayout.setSpacing(true);

        Div card1 = createSummaryCard("Active Autopays", activeAutopaysValue, "Active recurring mandates", VaadinIcon.CHECK_CIRCLE);
        Div card2 = createSummaryCard("Estimated Monthly Recurring Expenses", monthlyExpensesValue, "Total recurring commitments", VaadinIcon.MONEY);
        Div card3 = createSummaryCard("Upcoming Payments", upcomingPaymentsValue, "Active debits scheduled", VaadinIcon.CALENDAR_CLOCK);
        Div card4 = createSummaryCard("Pending Reminders", pendingRemindersValue, "Alerts awaiting dispatch", VaadinIcon.BELL);

        cardsLayout.add(card1, card2, card3, card4);
        add(cardsLayout);
    }

    private Div createSummaryCard(String title, H3 valueComponent, String subtitle, VaadinIcon icon) {
        Div card = new Div();
        card.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "1.25rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)")
                .set("flex", "1");

        HorizontalLayout cardHeader = new HorizontalLayout();
        cardHeader.setWidthFull();
        cardHeader.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);

        Span titleSpan = new Span(title);
        titleSpan.getStyle().set("color", "#64748b").set("font-size", "0.85rem").set("font-weight", "600");

        Span iconSpan = new Span(icon.create());
        iconSpan.getStyle().set("color", "#3b82f6");

        cardHeader.add(titleSpan, iconSpan);

        valueComponent.getStyle().set("margin", "0.5rem 0 0.25rem 0").set("color", "#0f172a").set("font-size", "1.5rem");

        Span subtext = new Span(subtitle);
        subtext.getStyle().set("color", "#94a3b8").set("font-size", "0.75rem");

        card.add(cardHeader, valueComponent, subtext);
        return card;
    }

    private void createContentSections() {
        HorizontalLayout sections = new HorizontalLayout();
        sections.setWidthFull();
        sections.setSpacing(true);

        // Upcoming Payments Section
        VerticalLayout upcomingSection = new VerticalLayout();
        upcomingSection.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "1.25rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)")
                .set("flex", "1");

        H4 upcomingHeading = new H4("Upcoming Payments");
        upcomingHeading.getStyle().set("margin", "0 0 1rem 0").set("color", "#0f172a");

        upcomingGrid.addColumn(Autopay::getMerchantName).setHeader("Merchant").setAutoWidth(true);
        upcomingGrid.addColumn(a -> a.getAmount() != null ? "$" + a.getAmount().toPlainString() : "-").setHeader("Amount").setAutoWidth(true);
        upcomingGrid.addColumn(Autopay::getNextPaymentDate).setHeader("Date").setAutoWidth(true);
        upcomingGrid.addColumn(Autopay::getPaymentMethod).setHeader("Method").setAutoWidth(true);

        upcomingEmpty.getStyle().set("padding", "2rem").set("text-align", "center").set("color", "#94a3b8");
        upcomingEmpty.add(new Span("No upcoming payments found."));

        upcomingSection.add(upcomingHeading, upcomingGrid, upcomingEmpty);

        // Recent Reminders Section
        VerticalLayout remindersSection = new VerticalLayout();
        remindersSection.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "1.25rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)")
                .set("flex", "1");

        H4 remindersHeading = new H4("Scheduled Alerts & Reminders");
        remindersHeading.getStyle().set("margin", "0 0 1rem 0").set("color", "#0f172a");

        recentRemindersGrid.addColumn(r -> r.getAutopay() != null ? r.getAutopay().getMerchantName() : "-").setHeader("Merchant").setAutoWidth(true);
        recentRemindersGrid.addColumn(Reminder::getReminderDate).setHeader("Date").setAutoWidth(true);
        recentRemindersGrid.addComponentColumn(r -> {
            Span badge = new Span(r.getReminderStatus() != null ? r.getReminderStatus().name() : "-");
            badge.getStyle().set("padding", "0.2rem 0.4rem").set("border-radius", "0.25rem").set("font-size", "0.75rem");
            if (r.getReminderStatus() == ReminderStatus.SENT) {
                badge.getStyle().set("background-color", "#dcfce7").set("color", "#15803d");
            } else if (r.getReminderStatus() == ReminderStatus.PENDING) {
                badge.getStyle().set("background-color", "#eff6ff").set("color", "#1d4ed8");
            } else {
                badge.getStyle().set("background-color", "#fee2e2").set("color", "#b91c1c");
            }
            return badge;
        }).setHeader("Status").setAutoWidth(true);

        remindersEmpty.getStyle().set("padding", "2rem").set("text-align", "center").set("color", "#94a3b8");
        remindersEmpty.add(new Span("No scheduled reminders."));

        remindersSection.add(remindersHeading, recentRemindersGrid, remindersEmpty);

        sections.add(upcomingSection, remindersSection);
        add(sections);
    }

    private void refreshDashboardData() {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId == null) {
            return;
        }

        // 1. Active Autopays
        List<Autopay> activeAutopays = autopayService.getActiveAutopaysByUserId(userId);
        activeAutopaysValue.setText(String.valueOf(activeAutopays.size()));

        // 2. Monthly Recurring Expenses
        BigDecimal monthlyTotal = autopayService.calculateMonthlyRecurringTotal(userId);
        monthlyExpensesValue.setText("$" + monthlyTotal.toPlainString());

        // 3. Upcoming Payments (Active autopays due on or after today)
        LocalDate today = LocalDate.now();
        List<Autopay> upcomingPayments = activeAutopays.stream()
                .filter(a -> a.getNextPaymentDate() != null && !a.getNextPaymentDate().isBefore(today))
                .collect(Collectors.toList());
        upcomingPaymentsValue.setText(String.valueOf(upcomingPayments.size()));

        // Update Upcoming Grid
        upcomingGrid.setItems(upcomingPayments);
        boolean hasUpcoming = !upcomingPayments.isEmpty();
        upcomingGrid.setVisible(hasUpcoming);
        upcomingEmpty.setVisible(!hasUpcoming);

        // 4. Pending Reminders
        long pendingRemindersCount = reminderService.getPendingRemindersCountByUserId(userId);
        pendingRemindersValue.setText(String.valueOf(pendingRemindersCount));

        // Update Reminders Grid (Show latest 5 reminders)
        List<Reminder> userReminders = reminderService.getRemindersByUserId(userId);
        List<Reminder> displayReminders = userReminders.stream().limit(5).collect(Collectors.toList());
        recentRemindersGrid.setItems(displayReminders);
        boolean hasReminders = !displayReminders.isEmpty();
        recentRemindersGrid.setVisible(hasReminders);
        remindersEmpty.setVisible(!hasReminders);
    }
}
