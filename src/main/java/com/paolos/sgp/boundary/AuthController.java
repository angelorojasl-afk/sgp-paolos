package com.paolos.sgp.boundary;

import com.paolos.sgp.control.UsuarioService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Boundary de autenticación y sesión. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UsuarioService service;

    public AuthController(UsuarioService service) {
        this.service = service;
    }

    public record LoginReq(String username, String password) {}
    public record CambioReq(String actual, String nueva) {}

    @PostMapping("/login")
    public SesionUsuario login(@RequestBody LoginReq req, HttpServletRequest request) {
        if (req == null) return service.login(null, null, request);
        return service.login(req.username(), req.password(), request);
    }

    @GetMapping("/me")
    public SesionUsuario me(HttpSession session) {
        return Sesion.actual(session);
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpSession session) {
        session.invalidate();
        return Map.of("mensaje", "Sesión cerrada");
    }

    @PostMapping("/cambiar-password")
    public SesionUsuario cambiar(@RequestBody CambioReq req, HttpSession session) {
        SesionUsuario s = Sesion.actual(session);
        return service.cambiarPasswordPropia(s, req == null ? null : req.actual(),
                req == null ? null : req.nueva(), session);
    }
}
