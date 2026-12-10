package com.smartahorro.smart_ahorro_api.controller;

import com.smartahorro.smart_ahorro_api.dto.AuthenticatedUserResponse;
import com.smartahorro.smart_ahorro_api.dto.LoginRequest;
import com.smartahorro.smart_ahorro_api.dto.RefreshRequest;
import com.smartahorro.smart_ahorro_api.dto.SessionResponse;
import com.smartahorro.smart_ahorro_api.service.AuthSessionService;
import com.smartahorro.smart_ahorro_api.service.AuthRateLimitService;
import com.smartahorro.smart_ahorro_api.service.CuentaService;
import com.smartahorro.smart_ahorro_api.security.AutorizacionNoDisponibleException;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {
    private final AuthSessionService sessions;
    private final AuthRateLimitService limits;
    private final CuentaService cuentas;
    public AuthController(AuthSessionService sessions, AuthRateLimitService limits, CuentaService cuentas) {
        this.sessions = sessions; this.limits = limits; this.cuentas = cuentas;
    }

    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest request) {
        limits.check("login", request.email(), 5, 900);
        return tokens(sessions.login(request.email(), request.password()));
    }

    @PostMapping(value = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SessionResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        limits.check("refresh", request.refreshToken(), 10, 60);
        return tokens(sessions.refresh(request.refreshToken()));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthenticatedUserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        try {
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(cuentas.identidad(Long.parseLong(jwt.getSubject())));
        } catch (DataAccessException | TransactionException ex) {
            throw new AutorizacionNoDisponibleException();
        }
    }

    // El refresh token permite cerrar la sesión incluso con el JWT vencido.
    @PostMapping(value = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        limits.check("logout", request.refreshToken(), 20, 60);
        sessions.logout(request.refreshToken());
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    private ResponseEntity<SessionResponse> tokens(SessionResponse body) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.PRAGMA, "no-cache").body(body);
    }
}
