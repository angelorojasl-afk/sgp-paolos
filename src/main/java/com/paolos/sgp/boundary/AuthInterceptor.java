package com.paolos.sgp.boundary;

import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/** Interceptor de autenticación en capa Boundary (DAS 9.2). */
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            return true;
        }
        HttpSession s = req.getSession(false);
        Object o = s == null ? null : s.getAttribute(Sesion.ATTR);
        if (o == null) {
            escribir(res, 401, "{\"error\":\"Sesión no iniciada o expirada\"}");
            return false;
        }
        SesionUsuario u = (SesionUsuario) o;
        if (u.requiereCambioClave() && !req.getRequestURI().startsWith("/api/auth/")) {
            escribir(res, 403, "{\"error\":\"Debe cambiar su contraseña antes de continuar\",\"cambiarPassword\":true}");
            return false;
        }
        return true;
    }

    private void escribir(HttpServletResponse res, int status, String json) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write(json);
    }
}
