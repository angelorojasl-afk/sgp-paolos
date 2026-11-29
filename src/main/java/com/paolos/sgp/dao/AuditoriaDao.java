package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** DAO de auditoría inmutable y trazabilidad de reportes (log_auditoria, reporte_log). */
@Repository
public class AuditoriaDao {
    private final JdbcTemplate jdbc;

    public AuditoriaDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void registrarLog(Integer idUsuario, Integer idSede, String accion, String modulo,
                             String entidad, Object idRegistro, String detalle) {
        jdbc.update("""
                INSERT INTO log_auditoria (id_usuario, id_sede, accion, modulo, entidad_afectada, id_registro, detalle)
                VALUES (?,?,?,?,?,?,?)""",
                idUsuario, idSede, accion, modulo, entidad,
                idRegistro == null ? null : String.valueOf(idRegistro), detalle);
    }

    public void registrarReporte(int idUsuario, String tipoReporte, String filtros) {
        jdbc.update("INSERT INTO reporte_log (id_usuario, tipo_reporte, filtros) VALUES (?,?,?)",
                idUsuario, tipoReporte, filtros);
    }

    public List<Map<String, Object>> listarRecientes(int limite) {
        return jdbc.queryForList("""
                SELECT l.id_log, l.fecha_hora, u.username, u.nombres_completos, s.nombre AS sede,
                       l.modulo, l.accion, l.entidad_afectada, l.id_registro, l.detalle
                FROM log_auditoria l
                LEFT JOIN usuario u ON u.id_usuario = l.id_usuario
                LEFT JOIN sede s ON s.id_sede = l.id_sede
                ORDER BY l.id_log DESC LIMIT ?""", limite);
    }
}
