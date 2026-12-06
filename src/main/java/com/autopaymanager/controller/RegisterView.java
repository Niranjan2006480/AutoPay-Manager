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

/**
 * Registration view for creating new user accounts.
 */
@Route("register")
@PageTitle("Register | Autopay Manager")
public class RegisterView extends VerticalLayout {

    private final UserService userService;
    private final UserSessionService userSessionService;

    private final TextField fullNameField = new TextField("Full Name");
    private final TextField emailField = new TextField("Email Address");
    private final PasswordField passwordField = new PasswordField("Password");
    private final PasswordField confirmPasswordField = new PasswordField("Confirm Password");

    public RegisterView(UserService userService, UserSessionService userSessionService) {
        this.userService = userService;
        this.userSessionService = userSessionService;

        setSizeFull();
        setAlignItems(FlexComponent.Alignment.CENTER);
        setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        getStyle().set("background-color", "#f8fafc");

        createRegisterForm();
    }

    private void createRegisterForm() {
        Div card = new Div();
        card.getStyle()
                .set("background-color", "#ffffff")
                .set("padding", "2.5rem")
                .set("border-radius", "0.75rem")
                .set("border", "1px solid #e2e8f0")
                .set("box-shadow", "0 4px 6px -1px rgba(0, 0, 0, 0.1)")
                .set("width", "100%")
                .set("max-width", "460px");

        H2 title = new H2("Create Your Account");
        title.getStyle().set("margin", "0 0 0.5rem 0").set("color", "#0f172a").set("font-size", "1.5rem");

        Paragraph subtitle = new Paragraph("Join Autopay Manager to track all your recurring subscriptions.");
        subtitle.getStyle().set("color", "#64748b").set("margin-bottom", "1.5rem");

        fullNameField.setWidthFull();
        fullNameField.setPlaceholder("e.g. John Doe");
        fullNameField.setRequired(true);

        emailField.setWidthFull();
        emailField.setPlaceholder("you@example.com");
        emailField.setRequired(true);

        passwordField.setWidthFull();
        passwordField.setPlaceholder("Choose a secure password");
        passwordField.setRequired(true);

        confirmPasswordField.setWidthFull();
        confirmPasswordField.setPlaceholder("Re-enter your password");
        confirmPasswordField.setRequired(true);

        Button registerBtn = new Button("Register Account", VaadinIcon.USER_CHECK.create(), e -> handleRegister());
        registerBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        registerBtn.setWidthFull();
        registerBtn.getStyle().set("margin-top", "1rem");

        HorizontalLayout loginLinkLayout = new HorizontalLayout();
        loginLinkLayout.setWidthFull();
        loginLinkLayout.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        loginLinkLayout.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
        loginLinkLayout.getStyle().set("margin-top", "1.25rem");

        Span loginPrompt = new Span("Already registered? ");
        loginPrompt.getStyle().set("color", "#64748b").set("font-size", "0.9rem");

        RouterLink loginLink = new RouterLink("Sign In here", LoginView.class);
        loginLink.getStyle().set("font-weight", "600").set("color", "#2563eb").set("font-size", "0.9rem");

        loginLinkLayout.add(loginPrompt, loginLink);

        card.add(title, subtitle, fullNameField, emailField, passwordField, confirmPasswordField, registerBtn, loginLinkLayout);
        add(card);
    }

    private void handleRegister() {
        String fullName = fullNameField.getValue();
        String email = emailField.getValue();
        String password = passwordField.getValue();
        String confirmPassword = confirmPasswordField.getValue();

        // Validation: All fields mandatory
        if (fullName == null || fullName.isBlank()) {
            showError("Full Name is required.");
            fullNameField.focus();
            return;
        }

        if (email == null || email.isBlank()) {
            showError("Email Address is required.");
            emailField.focus();
            return;
        }

        // Basic email format check
        if (!email.contains("@") || !email.contains(".")) {
            showError("Please enter a valid email address (e.g. name@domain.com).");
            emailField.focus();
            return;
        }

        if (password == null || password.isBlank()) {
            showError("Password is required.");
            passwordField.focus();
            return;
        }

        if (confirmPassword == null || confirmPassword.isBlank()) {
            showError("Please confirm your password.");
            confirmPasswordField.focus();
            return;
        }

        // Password matching
        if (!password.equals(confirmPassword)) {
            showError("Passwords do not match. Please re-enter.");
            confirmPasswordField.clear();
            confirmPasswordField.focus();
            return;
        }

        try {
            User newUser = new User();
            newUser.setFullName(fullName.trim());
            newUser.setEmail(email.trim().toLowerCase());

            User registeredUser = userService.registerUser(newUser, password);

            // Store user ID in session
            userSessionService.setLoggedInUser(registeredUser.getId());

            Notification notification = Notification.show("Registration successful! Welcome, " + registeredUser.getFullName(), 3500, Notification.Position.TOP_CENTER);
            notification.addThemeVariants(NotificationVariant.LUMO_SUCCESS);

            UI.getCurrent().navigate(DashboardView.class);

        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
        } catch (Exception ex) {
            showError("An error occurred during registration. Please try again.");
        }
    }

    private void showError(String message) {
        Notification notification = Notification.show(message, 3500, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
