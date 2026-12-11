package com.smartahorro.smart_ahorro_api.security;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import com.smartahorro.smart_ahorro_api.dto.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {

    private final ObjectMapper objectMapper;

    private final AutorizacionRbac rbac;

    public SecurityConfig(ObjectMapper objectMapper, AutorizacionRbac rbac) {
        this.objectMapper = objectMapper;
        this.rbac = rbac;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
          
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.disable())
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(cache -> cache.disable())
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/register").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/forgot-password").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/reset-password").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/auth/me", "/api/v1/cuenta/perfil").authenticated()
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/cuenta/perfil").authenticated();
                for (var regla : PoliticaRutas.REGLAS) {
                    auth.requestMatchers(regla.matcher()).access((authentication, context) ->
                            new AuthorizationDecision(rbac.permite(authentication.get(), regla.permiso())));
                }
                auth.anyRequest().denyAll();
            })
            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(Customizer.withDefaults())
                    .authenticationEntryPoint((request, response, exception) ->
                            writeErrorResponse(
                                    request,
                                    response,
                                    401,
                                    "UNAUTHORIZED",
                                    "Autenticacion requerida"
                            )))
            .exceptionHandling(exceptions -> exceptions
                    .authenticationEntryPoint((request, response, exception) ->
                            writeErrorResponse(
                                    request,
                                    response,
                                    401,
                                    "UNAUTHORIZED",
                                    "Autenticacion requerida"
                            ))
                    .accessDeniedHandler((request, response, exception) -> {
                        if (exception instanceof AutorizacionNoDisponibleException) {
                            writeErrorResponse(request, response, 503, "AUTHORIZATION_UNAVAILABLE",
                                    "No fue posible verificar la autorizacion");
                        } else {
                            writeErrorResponse(request, response, 403, "FORBIDDEN",
                                    "No tiene permisos para acceder a este recurso");
                        }
                    }));

        return http.build();
    }

    private void writeErrorResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String error,
            String message
    ) throws IOException {

        ApiErrorResponse body = new ApiErrorResponse(
                status,
                error,
                message,
                request.getRequestURI()
        );

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        objectMapper.writeValue(response.getWriter(), body);
    }
}
