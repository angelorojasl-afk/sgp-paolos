package com.paolos.sgp.boundary;

import com.paolos.sgp.control.InventarioService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Boundary CUS-05: Alertas de Stock Crítico. */
@RestController
@RequestMapping("/api/alertas")
public class AlertaController {
    private final InventarioService service;

    public AlertaController(InventarioService service) {
        this.service = service;
    }

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(defaultValue = "PENDIENTE") String estado, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ALMACEN", "COCINA", "SUPERVISOR");
        return service.listarAlertas(u, estado);
    }

    @PostMapping("/{id}/revisar")
    public Map<String, String> revisar(@PathVariable long id, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ALMACEN", "COCINA");
        return service.revisarAlerta(u, id);
    }
}
