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
        "/autopays",
        "/autopays/new",
        "/transactions",
        "/reminders",
        "/profile"
    })
    public String forwardToReactApp() {
        return "forward:/index.html";
    }
}
