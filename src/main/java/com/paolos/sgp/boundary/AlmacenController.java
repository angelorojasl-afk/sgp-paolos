package com.paolos.sgp.boundary;

import com.paolos.sgp.control.InventarioService;
import com.paolos.sgp.util.Sesion;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary CUS-07: Ingresos/Salidas de Almacén y Stock por Sede. */
@RestController
@RequestMapping("/api/almacen")
public class AlmacenController {
    private final InventarioService service;

    public AlmacenController(InventarioService service) {
        this.service = service;
    }

    public record MovReq(String tipo, String subtipo, Long idInsumo, BigDecimal cantidad, String documento) {}

    @GetMapping("/stock")
    public List<Map<String, Object>> stock(HttpSession session) {
        return service.stockSede(Sesion.requerir(session, "ALMACEN", "COCINA", "SUPERVISOR"));
    }

    @GetMapping("/movimientos")
    public List<Map<String, Object>> historial(HttpSession session) {
        return service.movimientosRecientes(Sesion.requerir(session, "ALMACEN", "SUPERVISOR"));
    }

    @PostMapping("/movimientos")
    public Map<String, Object> registrar(@RequestBody MovReq req, HttpSession session) {
        return service.registrarMovimientoManual(
                Sesion.requerir(session, "ALMACEN"),
                req == null ? null : req.tipo(),
                req == null ? null : req.subtipo(),
                req == null ? null : req.idInsumo(),
                req == null ? null : req.cantidad(),
                req == null ? null : req.documento());
    }
}
