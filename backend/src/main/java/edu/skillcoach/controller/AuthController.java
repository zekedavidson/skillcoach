package edu.skillcoach.controller;

import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service=service; }
    @PostMapping("/register") public Auth register(@Valid @RequestBody Register x) { return service.register(x); }
    @PostMapping("/login") public Auth login(@Valid @RequestBody Login x) { return service.login(x); }
}
