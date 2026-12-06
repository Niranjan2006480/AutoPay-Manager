package com.autopaymanager.controller;

import com.autopaymanager.service.UserSessionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;

/**
 * Main application layout providing a responsive header with logout button,
 * branding, navigation drawer, and route authentication protection.
 */
public class MainLayout extends AppLayout implements BeforeEnterObserver {

    private final UserSessionService userSessionService;

    public MainLayout(UserSessionService userSessionService) {
        this.userSessionService = userSessionService;
        createHeader();
        createDrawer();
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (!userSessionService.isLoggedIn()) {
            event.forwardTo(LoginView.class);
        }
    }

    private void createHeader() {
        DrawerToggle toggle = new DrawerToggle();
        toggle.setAriaLabel("Toggle navigation drawer");

        H2 appTitle = new H2("Autopay Manager");
        appTitle.getStyle()
                .set("font-size", "1.25rem")
                .set("margin", "0")
                .set("color", "#1e293b");

        Span subtitle = new Span("Smart Bill & Subscription Tracking");
        subtitle.getStyle()
                .set("font-size", "0.85rem")
                .set("color", "#64748b")
                .set("margin-left", "0.5rem");

        HorizontalLayout branding = new HorizontalLayout(appTitle, subtitle);
        branding.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.BASELINE);

        Button logoutBtn = new Button("Logout", VaadinIcon.SIGN_OUT.create(), e -> {
            userSessionService.logout();
            UI.getCurrent().navigate(LoginView.class);
        });
        logoutBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ERROR);

        HorizontalLayout leftHeader = new HorizontalLayout(toggle, branding);
        leftHeader.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);

        HorizontalLayout header = new HorizontalLayout(leftHeader, logoutBtn);
        header.setWidthFull();
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
        header.addClassNames("header-bar");
        header.getStyle()
                .set("padding", "0.5rem 1rem")
                .set("border-bottom", "1px solid #e2e8f0")
                .set("background-color", "#ffffff");

        addToNavbar(header);
    }

    private void createDrawer() {
        SideNav sideNav = new SideNav();

        SideNavItem dashboardItem = new SideNavItem("Dashboard", DashboardView.class, VaadinIcon.DASHBOARD.create());
        SideNavItem autopaysItem = new SideNavItem("My Autopays", AutopayView.class, VaadinIcon.CREDIT_CARD.create());
        SideNavItem addAutopayItem = new SideNavItem("Add Autopay", AddAutopayView.class, VaadinIcon.PLUS_CIRCLE.create());
        SideNavItem remindersItem = new SideNavItem("Reminders", ReminderView.class, VaadinIcon.BELL.create());

        sideNav.addItem(dashboardItem, autopaysItem, addAutopayItem, remindersItem);

        VerticalLayout drawerLayout = new VerticalLayout(sideNav);
        drawerLayout.setSizeFull();
        drawerLayout.setPadding(true);
        drawerLayout.setSpacing(true);

        addToDrawer(drawerLayout);
    }
}
