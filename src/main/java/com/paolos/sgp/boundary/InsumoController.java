package com.paolos.sgp.boundary;

import com.paolos.sgp.control.RecetaService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary de catálogo de insumos. */
@RestController
@RequestMapping("/api/insumos")
public class InsumoController {
    private final RecetaService service;

    public InsumoController(RecetaService service) {
        this.service = service;
    }

    public record InsumoReq(String codigo, String nombre, String unidadMedida, BigDecimal costoUnitario,
                            BigDecimal stockMinimoDefault, BigDecimal stockOptimoDefault, Boolean activo) {}

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(defaultValue = "false") boolean todos, HttpSession session) {
        return service.listarInsumos(todos, Sesion.actual(session));
    }

    @PostMapping
    public Map<String, Object> crear(@RequestBody InsumoReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ADMIN");
        return service.crearInsumo(u, toCmd(req));
    }

    @PutMapping("/{id}")
    public Map<String, String> editar(@PathVariable int id, @RequestBody InsumoReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ADMIN");
        return service.editarInsumo(u, id, toCmd(req));
    }

    private RecetaService.InsumoCmd toCmd(InsumoReq r) {
        if (r == null) return null;
        return new RecetaService.InsumoCmd(r.codigo(), r.nombre(), r.unidadMedida(),
                r.costoUnitario(), r.stockMinimoDefault(), r.stockOptimoDefault(), r.activo());
    }
}
