package com.paolos.sgp.boundary;

import com.paolos.sgp.control.CatalogoService;
import com.paolos.sgp.util.Sesion;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Boundary de catálogos para formularios y filtros. */
@RestController
@RequestMapping("/api/catalogos")
public class CatalogoController {
    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @GetMapping("/sedes")
    public List<Map<String, Object>> sedes(HttpSession session) {
        Sesion.actual(session);
        return service.sedes();
    }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles(HttpSession session) {
        Sesion.requerir(session, "ADMIN");
        return service.roles();
    }

    @GetMapping("/categorias")
    public List<Map<String, Object>> categorias(HttpSession session) {
        Sesion.actual(session);
        return service.categorias();
    }

    @GetMapping("/productos")
    public List<Map<String, Object>> productos(HttpSession session) {
        Sesion.requerir(session, "GERENTE", "ADMIN", "CONTABLE");
        return service.productos();
    }
}
