package com.autopaymanager.controller;

import com.autopaymanager.entity.User;
import com.autopaymanager.service.UserService;
import com.autopaymanager.service.UserSessionService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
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
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;
import java.util.Optional;

/**
 * Login view for authenticating registered users.
 */
@Route("login")
@PageTitle("Login | Autopay Manager")
public class LoginView extends VerticalLayout {

    private final UserService userService;
    private final UserSessionService userSessionService;

    private final TextField emailField = new TextField("Email Address");
    private final PasswordField passwordField = new PasswordField("Password");

    public LoginView(UserService userService, UserSessionService userSessionService) {
        this.userService = userService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setAlignItems(FlexComponent.Alignment.CENTER);
        setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        getStyle().set("background-color", "#f8fafc");

        createLoginForm();
    }

    private void createLoginForm() {
        Div card = new Div();
        card.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "2.5rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 4px 6px -1px rgba(0, 0, 0, 0.1)")
                .set("width", "100%")
                .set("max-width", "420px");

        H2 title = new H2("Sign In to Autopay Manager");
        title.getStyle().set("margin", "0 0 0.5rem 0").set("color", "#0f172a").set("font-size", "1.5rem");

        Paragraph subtitle = new Paragraph("Enter your credentials to access your dashboard.");
        subtitle.getStyle().set("color", "#64748b").set("margin-bottom", "1.5rem");

        emailField.setWidthFull();
        emailField.setPlaceholder("you@example.com");
        emailField.setRequired(true);
        emailField.setClearButtonVisible(true);

        passwordField.setWidthFull();
        passwordField.setPlaceholder("Enter your password");
        passwordField.setRequired(true);

        Button loginBtn = new Button("Sign In", VaadinIcon.SIGN_IN.create(), e -> handleLogin());
        loginBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        loginBtn.setWidthFull();
        loginBtn.getStyle().set("margin-top", "1rem");

        HorizontalLayout registerLinkLayout = new HorizontalLayout();
        registerLinkLayout.setWidthFull();
        registerLinkLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        registerLinkLayout.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
        registerLinkLayout.getStyle().set("margin-top", "1.25rem");

        Span registerPrompt = new Span("Don't have an account? ");
        registerPrompt.getStyle().set("color", "#64748b").set("font-size", "0.9rem");

        RouterLink registerLink = new RouterLink("Create one here", RegisterView.class);
        registerLink.getStyle().set("font-weight", "600").set("color", "#2563eb").set("font-size", "0.9rem");

        registerLinkLayout.add(registerPrompt, registerLink);

        card.add(title, subtitle, emailField, passwordField, loginBtn, registerLinkLayout);
        add(card);
    }

    private void handleLogin() {
        String email = emailField.getValue();
        String password = passwordField.getValue();

        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            showError("Please enter both email and password.");
            return;
        }

        Optional<User> authenticatedUser = userService.authenticateUser(email.trim(), password);

        if (authenticatedUser.isPresent()) {
            User user = authenticatedUser.get();
            userSessionService.setLoggedInUser(user.getId());

            Notification notification = Notification.show("Welcome back, " + user.getFullName() + "!", 3000, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);

            UI.getCurrent().navigate(DashboardView.class);
        } else {
            showError("Invalid email or password. Please try again.");
            passwordField.clear();
        }
    }

    private void showError(String message) {
        Notification notification = Notification.show(message, 3500, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
