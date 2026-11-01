package com.rainbow.api.controller;

import com.rainbow.api.dto.AuthLoginRequestDTO;
import com.rainbow.api.dto.AuthRegisterRequestDTO;
import com.rainbow.api.dto.AuthResponseDTO;
import com.rainbow.api.dto.UserProfileResponseDTO;
import com.rainbow.api.service.IAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = {"/auth", "/api/auth"})
public class AuthenticationController {

    private final IAuthService authService;

    public AuthenticationController(IAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(@RequestBody @Valid AuthLoginRequestDTO userRequest) {
        return ResponseEntity.ok(authService.login(userRequest));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(@RequestBody @Valid AuthRegisterRequestDTO userRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(userRequest));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponseDTO> getCurrentUser() {
        return ResponseEntity.ok(authService.getCurrentUserProfile());
    }
}
