package com.paolos.sgp.boundary;

import com.paolos.sgp.control.CuadreCajaService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/** Boundary CUS-02: Apertura y Cuadre de Caja. */
@RestController
@RequestMapping("/api/caja")
public class CajaController {
    private final CuadreCajaService service;

    public CajaController(CuadreCajaService service) {
        this.service = service;
    }

    public record AperturaReq(BigDecimal montoInicial) {}
    public record CuadreReq(BigDecimal efectivoContado, String justificacion) {}

    @GetMapping("/estado")
    public Map<String, Object> estado(HttpSession session) {
        return service.estado(Sesion.requerir(session, "CAJERO"));
    }

    @PostMapping("/abrir")
    public Map<String, Object> abrir(@RequestBody(required = false) AperturaReq req, HttpSession session) {
        return service.abrirCaja(Sesion.requerir(session, "CAJERO"), req == null ? null : req.montoInicial());
    }

    @GetMapping("/cuadre")
    public Map<String, Object> iniciarCuadre(HttpSession session) {
        return service.iniciarCuadre(Sesion.requerir(session, "CAJERO"));
    }

    @PostMapping("/cuadre/cancelar")
    public Map<String, String> cancelar(HttpSession session) {
        return service.cancelarCuadre(Sesion.requerir(session, "CAJERO"));
    }

    @PostMapping("/cuadre")
    public Map<String, Object> confirmar(@RequestBody CuadreReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "CAJERO");
        return service.confirmarCuadre(u, req == null ? null : req.efectivoContado(),
                req == null ? null : req.justificacion(), session);
    }
}
