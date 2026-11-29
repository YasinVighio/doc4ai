package org.codekraken.doc4ai.web.page;

import org.codekraken.doc4ai.monitor.MonitorService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.RequiredArgsConstructor;

/** Admin Panel performance monitor; the heap dump download form posts to the API endpoint. */
@Controller
@RequiredArgsConstructor
class MonitorPageController {

    private final MonitorService monitorService;

    @GetMapping("/admin/monitor")
    String monitor(Authentication user, Model model) {
        String actor = user.getName();
        model.addAttribute("threads", monitorService.threads(actor));
        model.addAttribute("jobs", monitorService.scheduledJobs(actor));
        model.addAttribute("memory", monitorService.memory(actor));
        model.addAttribute("database", monitorService.database(actor));
        return "admin/monitor";
    }
}
