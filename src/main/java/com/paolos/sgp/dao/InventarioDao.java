package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DAO de inventario por sede, movimientos, mermas, alertas y notificaciones (CUS-03, 04, 05, 07). */
@Repository
public class InventarioDao {
    private final JdbcTemplate jdbc;

    public InventarioDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listarStockSede(int idSede) {
        return jdbc.queryForList("""
                SELECT i.id_insumo, i.codigo, i."nombre", i.unidad_medida,
                       COALESCE(s.stock_actual, 0) AS stock_actual,
                       COALESCE(s.stock_minimo, i.stock_minimo_default) AS stock_minimo,
                       COALESCE(s.stock_optimo, i.stock_optimo_default) AS stock_optimo,
                       (COALESCE(s.stock_actual, 0) <= COALESCE(s.stock_minimo, i.stock_minimo_default)) AS en_alerta
                FROM insumo i
                LEFT JOIN stock_sede s ON s.id_insumo = i.id_insumo AND s.id_sede = ?
                WHERE i.activo
                ORDER BY i.nombre""", idSede);
    }

    public List<Map<String, Object>> consumoPorVenta(long idVenta) {
        return jdbc.queryForList("""
                SELECT dr.id_insumo, SUM(dr.cantidad_requerida * dv.cantidad) AS total
                FROM detalle_venta dv
                JOIN receta r ON r.id_producto = dv.id_producto
                JOIN detalle_receta dr ON dr.id_receta = r.id_receta
                WHERE dv.id_venta = ?
                GROUP BY dr.id_insumo
                ORDER BY dr.id_insumo""", idVenta);
    }

    public BigDecimal bloquearYObtenerStock(int idSede, long idInsumo) {
        List<BigDecimal> st = jdbc.queryForList(
                "SELECT stock_actual FROM stock_sede WHERE id_sede = ? AND id_insumo = ? FOR UPDATE",
                BigDecimal.class, idSede, idInsumo);
        return st.isEmpty() ? BigDecimal.ZERO : st.get(0);
    }

    public void asegurarFilaStock(int idSede, long idInsumo) {
        jdbc.update("""
                INSERT INTO stock_sede (id_sede, id_insumo, stock_actual, stock_minimo, stock_optimo)
                SELECT ?, i.id_insumo, 0, i.stock_minimo_default, i.stock_optimo_default
                FROM insumo i WHERE i.id_insumo = ?
                ON CONFLICT (id_sede, id_insumo) DO NOTHING""", idSede, idInsumo);
    }

    public Map<String, Object> aplicarDeltaStock(int idSede, long idInsumo, BigDecimal delta) {
        return jdbc.queryForMap("""
                UPDATE stock_sede s
                   SET stock_actual = s.stock_actual + ?,
                       fecha_actualizacion = now()
                  FROM insumo i
                 WHERE s.id_sede = ? AND s.id_insumo = ? AND i.id_insumo = s.id_insumo
             RETURNING s.stock_actual, s.stock_minimo, s.stock_optimo, i.costo_unitario,
                       (s.stock_actual <= s.stock_minimo) AS en_alerta""", delta, idSede, idInsumo);
    }

    public Long insertarMovimiento(int idSede, long idInsumo, Integer idUsuario, String tipo, String subtipo,
                                   BigDecimal delta, BigDecimal stockResultante, BigDecimal costoUnitario,
                                   String documento, String motivo, String comentario,
                                   Long idVenta, Long idPedidoAbast) {
        return jdbc.queryForObject("""
                INSERT INTO movimiento_inventario
                  (id_sede, id_insumo, id_usuario, tipo_movimiento, subtipo_movimiento, cantidad,
                   stock_resultante, costo_unitario, documento_referencia, motivo, comentario,
                   id_venta, id_pedido_abast)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id_movimiento""", Long.class,
                idSede, idInsumo, idUsuario, tipo, subtipo, delta, stockResultante,
                costoUnitario, documento, motivo, comentario, idVenta, idPedidoAbast);
    }

    public void generarAlertaCritica(int idSede, long idInsumo, BigDecimal stockActual,
                                     BigDecimal stockMinimo, BigDecimal stockOptimo) {
        jdbc.update("""
                INSERT INTO alerta_stock (id_sede, id_insumo, stock_detectado, stock_minimo, stock_optimo_sugerido)
                VALUES (?,?,?,?,?)
                ON CONFLICT DO NOTHING""", idSede, idInsumo, stockActual, stockMinimo, stockOptimo);
    }

    public List<Map<String, Object>> listarAlertas(int idSede, String estado) {
        return jdbc.queryForList("""
                SELECT a.id_alerta, a.id_insumo, i.nombre AS insumo, i.unidad_medida,
                       a.stock_detectado, a.stock_minimo, a.stock_optimo_sugerido,
                       a.estado_alerta, a.fecha_generacion, a.fecha_revision,
                       ur.nombres_completos AS revisado_por
                FROM alerta_stock a
                JOIN insumo i ON i.id_insumo = a.id_insumo
                LEFT JOIN usuario ur ON ur.id_usuario = a.id_usuario_reviso
                WHERE a.id_sede = ? AND a.estado_alerta = ?
                ORDER BY a.id_alerta DESC LIMIT 50""", idSede, estado);
    }

    public int marcarAlertaRevisada(long idAlerta, int idSede, int idUsuario) {
        return jdbc.update("""
                UPDATE alerta_stock SET estado_alerta='REVISADA', fecha_revision=now(), id_usuario_reviso=?
                WHERE id_alerta=? AND id_sede=? AND estado_alerta='PENDIENTE'""", idUsuario, idAlerta, idSede);
    }

    public List<Map<String, Object>> listarMovimientosRecientes(int idSede, int limite) {
        return jdbc.queryForList("""
                SELECT m.id_movimiento, m.fecha_hora, i.nombre AS insumo, i.unidad_medida,
                       m.tipo_movimiento, m.subtipo_movimiento, m.cantidad, m.stock_resultante,
                       m.documento_referencia, u.nombres_completos AS usuario
                FROM movimiento_inventario m
                JOIN insumo i ON i.id_insumo = m.id_insumo
                LEFT JOIN usuario u ON u.id_usuario = m.id_usuario
                WHERE m.id_sede = ?
                ORDER BY m.id_movimiento DESC LIMIT ?""", idSede, limite);
    }

    public List<Map<String, Object>> listarMermasRecientes(int idSede, int limite) {
        return jdbc.queryForList("""
                SELECT m.id_movimiento, m.fecha_hora, i.nombre AS insumo, i.unidad_medida,
                       ABS(m.cantidad) AS cantidad, m.motivo, m.comentario,
                       ROUND(ABS(m.cantidad) * m.costo_unitario, 2) AS costo_total
                FROM movimiento_inventario m
                JOIN insumo i ON i.id_insumo = m.id_insumo
                WHERE m.id_sede = ? AND m.tipo_movimiento = 'MERMA'
                ORDER BY m.id_movimiento DESC LIMIT ?""", idSede, limite);
    }

    public void crearNotificacion(int idSede, String rolObjetivo, String mensaje) {
        jdbc.update("INSERT INTO notificacion (id_sede, rol_objetivo, mensaje) VALUES (?,?,?)",
                idSede, rolObjetivo, mensaje);
    }

    public List<Map<String, Object>> listarNotificacionesPendientes(int idSede, String rol) {
        return jdbc.queryForList("""
                SELECT id_notificacion, mensaje, fecha_creacion
                FROM notificacion
                WHERE id_sede = ? AND rol_objetivo = ? AND NOT leida
                ORDER BY id_notificacion DESC LIMIT 20""", idSede, rol);
    }

    public void marcarNotificacionLeida(long idNotificacion, int idSede, String rol) {
        jdbc.update("UPDATE notificacion SET leida = TRUE WHERE id_notificacion = ? AND id_sede = ? AND rol_objetivo = ?",
                idNotificacion, idSede, rol);
    }
}
