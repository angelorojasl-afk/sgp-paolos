package com.paolos.sgp.control;

import com.paolos.sgp.util.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Pasarela de pagos (tarjeta / billetera digital Yape-Plin).
 * Soporta modo degradado (CUS-01) y simulación de rechazo para demostración.
 */
@Service
public class PagoGateway {
    public record Resultado(boolean aprobado, String codigoAutorizacion, String mensaje) {}

    private final boolean modoDegradado;

    public PagoGateway(@Value("${sgp.modo-degradado:false}") boolean modoDegradado) {
        this.modoDegradado = modoDegradado;
    }

    public boolean isModoDegradado() {
        return modoDegradado;
    }

    public Resultado cobrar(String metodo, BigDecimal monto, boolean simularRechazo) {
        if (modoDegradado) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pasarela de pagos no disponible (modo degradado): solo se permiten ventas en efectivo");
        }
        if (simularRechazo) {
            return new Resultado(false, null, "Fondos insuficientes");
        }
        String codigo = ("AUT-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        return new Resultado(true, codigo, "Aprobado");
    }
}
