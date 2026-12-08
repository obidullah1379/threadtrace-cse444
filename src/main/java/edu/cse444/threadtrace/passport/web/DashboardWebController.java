package edu.cse444.threadtrace.passport.web;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Interactive ThreadTrace Web Portal (/) for demonstrating FR1-FR10, audience RBAC,
 * lineage tracing, SHA-256 verification, footprint roll-up, and CSV/Excel import.
 */
@Controller
public class DashboardWebController {

    private final ThreadTraceProperties properties;

    public DashboardWebController(ThreadTraceProperties properties) {
        this.properties = properties;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        model.addAttribute("publicBaseUrl", properties.passport().publicBaseUrl());
        return "dashboard";
    }
}
