package com.paolos.sgp.boundary;

import com.paolos.sgp.control.InventarioService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary CUS-04: Registro de Mermas. */
@RestController
@RequestMapping("/api/mermas")
public class MermaController {
    private final InventarioService service;

    public MermaController(InventarioService service) {
        this.service = service;
    }

    public record MermaReq(Long idInsumo, BigDecimal cantidad, String motivo, String comentario) {}

    @PostMapping
    public Map<String, Object> registrar(@RequestBody MermaReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "COCINA", "ALMACEN");
        return service.registrarMerma(u, req == null ? null : req.idInsumo(),
                req == null ? null : req.cantidad(),
                req == null ? null : req.motivo(),
                req == null ? null : req.comentario());
    }

    @GetMapping("/recientes")
    public List<Map<String, Object>> recientes(HttpSession session) {
        return service.mermasRecientes(Sesion.requerir(session, "COCINA", "ALMACEN", "SUPERVISOR"));
    }
}
