package com.paolos.sgp.util;

/** Datos de sesión HTTP del usuario autenticado. */
public record SesionUsuario(Integer idUsuario, String username, String nombresCompletos,
                            String rol, Integer idSede, String sedeNombre,
                            boolean plantaCentral, boolean requiereCambioClave) {
}
