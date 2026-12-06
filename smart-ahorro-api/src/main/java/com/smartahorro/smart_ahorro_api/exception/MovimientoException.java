package com.smartahorro.smart_ahorro_api.exception;
import org.springframework.http.HttpStatus;
public class MovimientoException extends RuntimeException {
    private final HttpStatus status;
    private final String codigo;
    public MovimientoException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje); this.status = status; this.codigo = codigo;
    }
    public HttpStatus status() { return status; }
    public String codigo() { return codigo; }
    public static MovimientoException invalido(String mensaje) { return new MovimientoException(HttpStatus.BAD_REQUEST,"MOVIMIENTO_INVALIDO",mensaje); }
    public static MovimientoException conflicto(String codigo, String mensaje) { return new MovimientoException(HttpStatus.CONFLICT,codigo,mensaje); }
    public static MovimientoException noEncontrado() { return new MovimientoException(HttpStatus.NOT_FOUND,"NOT_FOUND","El movimiento no existe."); }
}
