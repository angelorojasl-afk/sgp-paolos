package com.paolos.sgp.util;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;

/** Utilidad RBAC de sesión (DAS 9.2). */
public final class Sesion {
    public static final String ATTR = "usuario";

    private Sesion() {}

    public static SesionUsuario actual(HttpSession s) {
        Object o = s.getAttribute(ATTR);
        if (o == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Sesión no iniciada o expirada");
        }
        return (SesionUsuario) o;
    }

    public static SesionUsuario requerir(HttpSession s, String... roles) {
        SesionUsuario u = actual(s);
        for (String r : roles) {
            if (r.equals(u.rol())) {
                return u;
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "No tiene permisos para esta operación");
    }
}
