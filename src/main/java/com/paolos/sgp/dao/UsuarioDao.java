package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** DAO de seguridad y usuarios (CUS-10): usuario, rol, sede. */
@Repository
public class UsuarioDao {
    private final JdbcTemplate jdbc;

    public UsuarioDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> buscarPorUsername(String username) {
        return jdbc.queryForList("""
                SELECT u.id_usuario, u.username, u.password_hash, u.nombres_completos, u.activo,
                       u.requiere_cambio_clave, r.nombre_rol AS rol, u.id_sede, s.nombre AS sede_nombre,
                       COALESCE(s.tipo_sede = 'PLANTA_CENTRAL', FALSE) AS planta
                FROM usuario u
                JOIN rol r ON r.id_rol = u.id_rol
                LEFT JOIN sede s ON s.id_sede = u.id_sede
                WHERE lower(u.username) = lower(?)""", username);
    }

    public String obtenerPasswordHash(int idUsuario) {
        return jdbc.queryForObject("SELECT password_hash FROM usuario WHERE id_usuario = ?", String.class, idUsuario);
    }

    public void actualizarPasswordPropia(int idUsuario, String hash) {
        jdbc.update("UPDATE usuario SET password_hash = ?, requiere_cambio_clave = FALSE WHERE id_usuario = ?",
                hash, idUsuario);
    }

    public List<Map<String, Object>> listarTodos() {
        return jdbc.queryForList("""
                SELECT u.id_usuario, u.username, u.nombres_completos, u.correo,
                       r.nombre_rol AS rol, r.descripcion AS rol_nombre,
                       u.id_sede, s.nombre AS sede, u.activo, u.requiere_cambio_clave
                FROM usuario u
                JOIN rol r ON r.id_rol = u.id_rol
                LEFT JOIN sede s ON s.id_sede = u.id_sede
                ORDER BY u.id_usuario""");
    }

    public boolean existeUsername(String username) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE lower(username) = lower(?)",
                Integer.class, username);
        return n != null && n > 0;
    }

    public boolean existeCorreo(String correo, Integer excluirIdUsuario) {
        if (correo == null || correo.isBlank()) return false;
        Integer n = excluirIdUsuario == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE lower(correo) = lower(?)", Integer.class, correo)
                : jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE lower(correo) = lower(?) AND id_usuario <> ?",
                        Integer.class, correo, excluirIdUsuario);
        return n != null && n > 0;
    }

    public Integer obtenerRolId(String nombreRol) {
        List<Integer> r = jdbc.queryForList("SELECT id_rol FROM rol WHERE nombre_rol = ?", Integer.class, nombreRol);
        return r.isEmpty() ? null : r.get(0);
    }

    public boolean existeSedeActiva(int idSede) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sede WHERE id_sede = ? AND activo", Integer.class, idSede);
        return n != null && n > 0;
    }

    public Integer insertar(String username, String hash, String nombres, String correo, int idRol, Integer idSede) {
        return jdbc.queryForObject("""
                INSERT INTO usuario (username, password_hash, nombres_completos, correo, id_rol, id_sede)
                VALUES (?,?,?,?,?,?) RETURNING id_usuario""",
                Integer.class, username, hash, nombres, correo, idRol, idSede);
    }

    public int actualizar(int idUsuario, String nombres, String correo, int idRol, Integer idSede) {
        return jdbc.update("UPDATE usuario SET nombres_completos=?, correo=?, id_rol=?, id_sede=? WHERE id_usuario=?",
                nombres, correo, idRol, idSede, idUsuario);
    }

    public int resetPassword(int idUsuario, String hash) {
        return jdbc.update("UPDATE usuario SET password_hash=?, requiere_cambio_clave=TRUE WHERE id_usuario=?",
                hash, idUsuario);
    }

    public int cambiarEstado(int idUsuario, boolean activo) {
        return jdbc.update("UPDATE usuario SET activo=? WHERE id_usuario=?", activo, idUsuario);
    }
}
