package com.autopaymanager.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Spring MVC view controller that forwards client-side React Router paths to index.html
 * so page reloads on routes like /autopays or /transactions load the React SPA cleanly.
 * REST endpoints under /api/** are not matched here and stay handled by @RestController classes.
 */
@Controller
public class SpaController {

    @GetMapping({
        "/",
        "/login",
        "/register",
        "/dashboard",
        "/subscriptions",
        "/payments",
        "/autopays",
        "/autopays/new",
        "/autopays/{id}",
        "/autopays/{id}/edit",
        "/calendar",
        "/transactions",
        "/reminders",
        "/trials",
        "/analytics",
        "/insights",
        "/discovery",
        "/profile",
        "/settings"
    })
    public String forwardToReactApp() {
        return "forward:/index.html";
    }
}
