package com.paolos.sgp.util;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Excepción de negocio traducida a JSON {"error": "..."} por el manejador global. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final transient Map<String, Object> datos;

    public ApiException(HttpStatus status, String mensaje) {
        this(status, mensaje, null);
    }

    public ApiException(HttpStatus status, String mensaje, Map<String, Object> datos) {
        super(mensaje);
        this.status = status;
        this.datos = datos;
    }

    public HttpStatus getStatus() { return status; }
    public Map<String, Object> getDatos() { return datos; }
}
