package com.paolos.sgp.boundary;

import com.paolos.sgp.control.AuditoriaService;
import com.paolos.sgp.control.InventarioService;
import com.paolos.sgp.util.Sesion;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Boundary de notificaciones en tiempo real (CUS-06) y consulta de auditoría. */
@RestController
@RequestMapping("/api")
public class NotificacionController {
    private final InventarioService inventario;
    private final AuditoriaService auditoria;

    public NotificacionController(InventarioService inventario, AuditoriaService auditoria) {
        this.inventario = inventario;
        this.auditoria = auditoria;
    }

    @GetMapping("/notificaciones")
    public List<Map<String, Object>> pendientes(HttpSession session) {
        return inventario.notificacionesPendientes(Sesion.actual(session));
    }

    @PostMapping("/notificaciones/{id}/leer")
    public Map<String, String> leer(@PathVariable long id, HttpSession session) {
        inventario.marcarNotificacionLeida(Sesion.actual(session), id);
        return Map.of("mensaje", "ok");
    }

    @GetMapping("/auditoria")
    public List<Map<String, Object>> auditoria(HttpSession session) {
        Sesion.requerir(session, "ADMIN", "GERENTE", "CONTABLE");
        return auditoria.listarRecientes();
    }
}
