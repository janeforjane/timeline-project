package ru.janeforjane.timeline.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.janeforjane.timeline.controller.dto.AuthRequest;
import ru.janeforjane.timeline.controller.dto.AuthResponse;
import ru.janeforjane.timeline.service.AuthService;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/register")
    public AuthResponse register(@RequestBody AuthRequest request) {
        validate(request);
        return new AuthResponse(authService.register(request.login(), request.password()));
    }

    @PostMapping("/api/login")
    public AuthResponse login(@RequestBody AuthRequest request) {
        validate(request);
        return new AuthResponse(authService.login(request.login(), request.password()));
    }

    private void validate(AuthRequest request) {
        if (request.login() == null
                || request.login().isBlank()
                || request.password() == null
                || request.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Логин и пароль обязательны");
        }
    }
}
