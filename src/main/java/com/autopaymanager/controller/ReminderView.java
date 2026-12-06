package com.autopaymanager.controller;

import com.autopaymanager.entity.Reminder;
import com.autopaymanager.entity.ReminderStatus;
import com.autopaymanager.service.ReminderService;
import com.autopaymanager.service.UserSessionService;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * View displaying payment reminder notifications with category filters and status badges.
 * Filtered strictly by the currently logged-in user.
 */
@Route(value = "reminders", layout = MainLayout.class)
@PageTitle("Payment Reminders | Autopay Manager")
public class ReminderView extends VerticalLayout implements BeforeEnterObserver {

    private final ReminderService reminderService;
    private final UserSessionService userSessionService;

    private final Grid<Reminder> reminderGrid = new Grid<>(Reminder.class, false);
    private final Div emptyState = new Div();
    private final Paragraph emptyText = new Paragraph();

    private final Tab upcomingTab = new Tab(VaadinIcon.CLOCK.create(), new Span(" Upcoming"));
    private final Tab processedTab = new Tab(VaadinIcon.CHECK_CIRCLE.create(), new Span(" Due / Processed"));
    private final Tab cancelledTab = new Tab(VaadinIcon.CLOSE_CIRCLE.create(), new Span(" Cancelled"));
    private final Tab allTab = new Tab(VaadinIcon.LIST.create(), new Span(" All Reminders"));
    private final Tabs filterTabs = new Tabs(upcomingTab, processedTab, cancelledTab, allTab);

    private List<Reminder> allUserReminders = new ArrayList<>();

    public ReminderView(ReminderService reminderService, UserSessionService userSessionService) {
        this.reminderService = reminderService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("background-color", "#f8fafc");

        createHeaderSection();
        createFilterSection();
        createGridSection();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!userSessionService.isLoggedIn()) {
            event.forwardTo(LoginView.class);
        } else {
            refreshReminders();
        }
    }

    private void createHeaderSection() {
        H2 heading = new H2("Payment Reminders");
        heading.getStyle().set("margin", "0").set("color", "#0f172a");

        Paragraph description = new Paragraph("Timely alerts scheduled prior to recurring bill debits.");
        description.getStyle().set("color", "#64748b").set("margin-top", "0.25rem");

        VerticalLayout headerLayout = new VerticalLayout(heading, description);
        headerLayout.setPadding(false);
        headerLayout.setSpacing(false);

        add(headerLayout);
    }

    private void createFilterSection() {
        filterTabs.getStyle()
                .set("background-color", "#ffffff")
                .set("border-radius", "0.5rem")
                .set("border", "1px solid #e2e8f0");

        filterTabs.addSelectedChangeListener(e -> applyFilter());
        add(filterTabs);
    }

    private void createGridSection() {
        // Merchant Name
        reminderGrid.addColumn(r -> r.getAutopay() != null ? r.getAutopay().getMerchantName() : "N/A")
                .setHeader("Merchant Name")
                .setAutoWidth(true)
                .setFlexGrow(1);

        // Amount
        reminderGrid.addColumn(r -> {
            if (r.getAutopay() != null && r.getAutopay().getAmount() != null) {
                return "$" + r.getAutopay().getAmount().toPlainString();
            }
            return "-";
        }).setHeader("Amount").setAutoWidth(true);

        // Reminder Date
        reminderGrid.addColumn(Reminder::getReminderDate)
                .setHeader("Reminder Date")
                .setAutoWidth(true);

        // Days Before
        reminderGrid.addColumn(r -> {
            if (r.getDaysBefore() != null) {
                if (r.getDaysBefore() == 0) {
                    return "Payment day";
                }
                return r.getDaysBefore() + " days before";
            }
            return "-";
        }).setHeader("Days Before").setAutoWidth(true);

        // Reminder Status with badge styling
        reminderGrid.addComponentColumn(reminder -> {
            ReminderStatus status = reminder.getReminderStatus();
            String label = status != null ? status.name() : "-";
            Span badge = new Span(label);
            badge.getStyle()
                    .set("padding", "0.25rem 0.5rem")
                    .set("border-radius", "0.375rem")
                    .set("font-size", "0.75rem")
                    .set("font-weight", "600");

            if (status == ReminderStatus.PENDING) {
                badge.setText("PENDING");
                badge.getStyle().set("background-color", "#eff6ff").set("color", "#1d4ed8");
            } else if (status == ReminderStatus.SENT) {
                badge.setText("PROCESSED / SENT");
                badge.getStyle().set("background-color", "#dcfce7").set("color", "#15803d");
            } else if (status == ReminderStatus.CANCELLED) {
                badge.setText("CANCELLED");
                badge.getStyle().set("background-color", "#fee2e2").set("color", "#b91c1c");
            }

            return badge;
        }).setHeader("Reminder Status").setAutoWidth(true);

        // Empty state container
        emptyState.getStyle()
                .set("padding", "3rem")
                .set("text-align", "center")
                .set("color", "#64748b");

        Span icon = new Span(VaadinIcon.BELL_SLASH.create());
        icon.getStyle().set("font-size", "2.5rem").set("color", "#94a3b8");

        H2 emptyTitle = new H2("No Reminders Found");
        emptyTitle.getStyle().set("font-size", "1.15rem").set("margin-top", "0.75rem").set("color", "#1e293b");

        emptyText.setText("Upcoming alerts will appear here automatically when active autopays are configured.");
        emptyText.getStyle().set("color", "#94a3b8");

        emptyState.add(icon, emptyTitle, emptyText);

        reminderGrid.getStyle()
                .set("background-color", "#ffffff")
                .set("border-radius", "0.5rem")
                .set("border", "1px solid #e2e8f0");

        VerticalLayout cardContainer = new VerticalLayout(reminderGrid, emptyState);
        cardContainer.setSizeFull();
        cardContainer.setPadding(true);
        cardContainer.getStyle()
                .set("background-color", "#ffffff")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 1px 3px rgba(0, 0, 0, 0.05)");

        add(cardContainer);
    }

    private void refreshReminders() {
        Long userId = userSessionService.getLoggedInUserId();
        if (userId != null) {
            allUserReminders = reminderService.getRemindersByUserId(userId);
            applyFilter();
        }
    }

    private void applyFilter() {
        Tab selectedTab = filterTabs.getSelectedTab();
        List<Reminder> filtered;

        if (selectedTab == upcomingTab) {
            // Upcoming: PENDING reminders with future or current date
            filtered = allUserReminders.stream()
                    .filter(r -> r.getReminderStatus() == ReminderStatus.PENDING)
                    .collect(Collectors.toList());
            emptyText.setText("No upcoming pending alerts. All reminders are either processed or cancelled.");
        } else if (selectedTab == processedTab) {
            // Due / Processed: Reminders whose scheduled date arrived and have been marked SENT
            filtered = allUserReminders.stream()
                    .filter(r -> r.getReminderStatus() == ReminderStatus.SENT)
                    .collect(Collectors.toList());
            emptyText.setText("No processed reminders yet. Due alerts will appear here after the daily 9:00 AM job.");
        } else if (selectedTab == cancelledTab) {
            // Cancelled: Reminders cancelled due to paused or cancelled autopays
            filtered = allUserReminders.stream()
                    .filter(r -> r.getReminderStatus() == ReminderStatus.CANCELLED)
                    .collect(Collectors.toList());
            emptyText.setText("No cancelled reminders.");
        } else {
            // All reminders
            filtered = allUserReminders;
            emptyText.setText("No reminders found for your account.");
        }

        reminderGrid.setItems(filtered);

        boolean hasItems = !filtered.isEmpty();
        reminderGrid.setVisible(hasItems);
        emptyState.setVisible(!hasItems);
    }
}
