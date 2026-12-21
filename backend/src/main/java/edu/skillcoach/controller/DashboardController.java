package edu.skillcoach.controller;

import java.util.Map;
import edu.skillcoach.service.DashboardService;
import org.springframework.web.bind.annotation.*;

@RestController
public class DashboardController {
    private final DashboardService service;
    public DashboardController(DashboardService service) { this.service=service; }
    @GetMapping("/api/dashboard") public Map<String,Object> get(@RequestAttribute long userId) { return service.get(userId); }
}
