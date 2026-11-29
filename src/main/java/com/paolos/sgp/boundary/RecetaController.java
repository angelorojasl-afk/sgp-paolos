package com.paolos.sgp.boundary;

import com.paolos.sgp.control.RecetaService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary CUS-08: Recetas Estándar. */
@RestController
@RequestMapping("/api/recetas")
public class RecetaController {
    private final RecetaService service;

    public RecetaController(RecetaService service) {
        this.service = service;
    }

    public record ItemReq(Long idInsumo, BigDecimal cantidad) {}
    public record RecetaReq(String codigo, String nombre, Integer idCategoria, BigDecimal precioVenta,
                            List<ItemReq> items, Boolean ajustarInventario) {}

    @GetMapping
    public List<Map<String, Object>> listar(HttpSession session) {
        Sesion.requerir(session, "ADMIN");
        return service.listarRecetas();
    }

    @GetMapping("/{id}")
    public Map<String, Object> obtener(@PathVariable int id, HttpSession session) {
        Sesion.requerir(session, "ADMIN");
        return service.obtenerReceta(id);
    }

    @PostMapping
    public Map<String, Object> crear(@RequestBody RecetaReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ADMIN");
        return service.crearReceta(u, toCmd(req));
    }

    @PutMapping("/{id}")
    public Map<String, Object> editar(@PathVariable int id, @RequestBody RecetaReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "ADMIN");
        return service.editarReceta(u, id, toCmd(req));
    }

    @DeleteMapping("/{id}")
    public Map<String, String> eliminar(@PathVariable int id, HttpSession session) {
        return service.eliminarReceta(Sesion.requerir(session, "ADMIN"), id);
    }

    @PostMapping("/{id}/desactivar")
    public Map<String, String> desactivar(@PathVariable int id, HttpSession session) {
        return service.cambiarEstadoReceta(Sesion.requerir(session, "ADMIN"), id, false);
    }

    @PostMapping("/{id}/activar")
    public Map<String, String> activar(@PathVariable int id, HttpSession session) {
        return service.cambiarEstadoReceta(Sesion.requerir(session, "ADMIN"), id, true);
    }

    private RecetaService.RecetaCmd toCmd(RecetaReq r) {
        if (r == null) return null;
        List<RecetaService.ItemRecetaCmd> items = r.items() == null ? null
                : r.items().stream().map(i -> i == null ? null : new RecetaService.ItemRecetaCmd(i.idInsumo(), i.cantidad())).toList();
        return new RecetaService.RecetaCmd(r.codigo(), r.nombre(), r.idCategoria(), r.precioVenta(), items, r.ajustarInventario());
    }
}
