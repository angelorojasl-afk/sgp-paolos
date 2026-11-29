package com.paolos.sgp.boundary;

import com.paolos.sgp.control.UsuarioService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Boundary CUS-10: Gestión de Cuentas de Usuario. */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {
    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    public record UsuarioReq(String username, String password, String nombresCompletos,
                             String correo, String rol, Integer idSede) {}
    public record ResetReq(String nueva, String confirmacion) {}

    @GetMapping
    public List<Map<String, Object>> listar(HttpSession session) {
        Sesion.requerir(session, "ADMIN");
        return service.listarUsuarios();
    }

    @PostMapping
    public Map<String, Object> crear(@RequestBody UsuarioReq req, HttpSession session) {
        SesionUsuario admin = Sesion.requerir(session, "ADMIN");
        return service.crearUsuario(admin, toCmd(req));
    }

    @PutMapping("/{id}")
    public Map<String, String> editar(@PathVariable int id, @RequestBody UsuarioReq req, HttpSession session) {
        SesionUsuario admin = Sesion.requerir(session, "ADMIN");
        return service.editarUsuario(admin, id, toCmd(req));
    }

    @PostMapping("/{id}/reset-password")
    public Map<String, String> reset(@PathVariable int id, @RequestBody ResetReq req, HttpSession session) {
        SesionUsuario admin = Sesion.requerir(session, "ADMIN");
        return service.resetPassword(admin, id, req == null ? null : req.nueva(), req == null ? null : req.confirmacion());
    }

    @PostMapping("/{id}/deshabilitar")
    public Map<String, String> deshabilitar(@PathVariable int id, HttpSession session) {
        return service.cambiarEstado(Sesion.requerir(session, "ADMIN"), id, false);
    }

    @PostMapping("/{id}/habilitar")
    public Map<String, String> habilitar(@PathVariable int id, HttpSession session) {
        return service.cambiarEstado(Sesion.requerir(session, "ADMIN"), id, true);
    }

    private UsuarioService.UsuarioCmd toCmd(UsuarioReq r) {
        if (r == null) return new UsuarioService.UsuarioCmd(null, null, null, null, null, null);
        return new UsuarioService.UsuarioCmd(r.username(), r.password(), r.nombresCompletos(),
                r.correo(), r.rol(), r.idSede());
    }
}
