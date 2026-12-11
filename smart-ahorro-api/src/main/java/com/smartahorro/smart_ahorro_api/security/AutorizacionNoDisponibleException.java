package com.smartahorro.smart_ahorro_api.security;

import org.springframework.security.access.AccessDeniedException;

/** La autorizacion no puede verificarse: nunca conceder acceso por defecto. */
public class AutorizacionNoDisponibleException extends AccessDeniedException {
    public AutorizacionNoDisponibleException() {
        super("No fue posible verificar la autorizacion");
    }
}
