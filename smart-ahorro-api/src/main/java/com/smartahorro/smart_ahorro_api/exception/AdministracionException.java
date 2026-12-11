package com.smartahorro.smart_ahorro_api.exception;

import org.springframework.http.HttpStatus;

public class AdministracionException extends RuntimeException {
    private final HttpStatus status;
    private final String codigo;
    public AdministracionException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }
    public HttpStatus status() { return status; }
    public String codigo() { return codigo; }
}
