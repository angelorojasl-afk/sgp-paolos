package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DAO de pedidos de abastecimiento interno y órdenes de despacho (CUS-06). */
@Repository
public class AbastecimientoDao {
    private final JdbcTemplate jdbc;

    public AbastecimientoDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int obtenerIdPlantaCentral() {
        return jdbc.queryForObject(
                "SELECT id_sede FROM sede WHERE tipo_sede = 'PLANTA_CENTRAL' ORDER BY id_sede LIMIT 1",
                Integer.class);
    }

    public String generarNumeroPedido() {
        long n = jdbc.queryForObject("SELECT nextval('seq_pedido')", Long.class);
        return "PED-" + String.format("%06d", n);
    }

    public String generarNumeroDespacho() {
        long n = jdbc.queryForObject("SELECT nextval('seq_despacho')", Long.class);
        return "OD-" + String.format("%06d", n);
    }

    public Long insertarPedido(String numeroPedido, int idSedeSolicitante, int idSedePlanta, int idUsuarioSolicita) {
        return jdbc.queryForObject("""
                INSERT INTO pedido_abastecimiento (numero_pedido, id_sede_solicitante, id_sede_planta, id_usuario_solicita)
                VALUES (?,?,?,?) RETURNING id_pedido_abast""",
                Long.class, numeroPedido, idSedeSolicitante, idSedePlanta, idUsuarioSolicita);
    }

    public void insertarDetallePedido(long idPedido, long idInsumo, BigDecimal cantidad) {
        jdbc.update("""
                INSERT INTO detalle_pedido_abast (id_pedido_abast, id_insumo, cantidad_solicitada)
                VALUES (?,?,?)""", idPedido, idInsumo, cantidad);
    }

    public List<Map<String, Object>> listarPedidosSede(int idSede) {
        return jdbc.queryForList("""
                SELECT p.id_pedido_abast, p.numero_pedido, p.estado_pedido, p.fecha_solicitud,
                       p.motivo_rechazo, od.numero_despacho,
                       (SELECT COUNT(*) FROM detalle_pedido_abast d WHERE d.id_pedido_abast = p.id_pedido_abast) AS items
                FROM pedido_abastecimiento p
                LEFT JOIN orden_despacho od ON od.id_pedido_abast = p.id_pedido_abast
                WHERE p.id_sede_solicitante = ?
                ORDER BY p.id_pedido_abast DESC LIMIT 50""", idSede);
    }

    public List<Map<String, Object>> listarPedidosPlantaCentral() {
        return jdbc.queryForList("""
                SELECT p.id_pedido_abast, p.numero_pedido, p.estado_pedido, p.fecha_solicitud,
                       s.nombre AS sede, u.nombres_completos AS solicitante,
                       (SELECT COUNT(*) FROM detalle_pedido_abast d WHERE d.id_pedido_abast = p.id_pedido_abast) AS items
                FROM pedido_abastecimiento p
                JOIN sede s ON s.id_sede = p.id_sede_solicitante
                JOIN usuario u ON u.id_usuario = p.id_usuario_solicita
                ORDER BY (p.estado_pedido = 'PENDIENTE') DESC, p.id_pedido_abast DESC LIMIT 100""");
    }

    public List<Map<String, Object>> buscarPedido(long idPedido, boolean bloquear) {
        return jdbc.queryForList(
                "SELECT id_pedido_abast, numero_pedido, id_sede_solicitante, id_sede_planta, estado_pedido "
                        + "FROM pedido_abastecimiento WHERE id_pedido_abast = ?" + (bloquear ? " FOR UPDATE" : ""),
                idPedido);
    }

    public Map<String, Object> obtenerCabeceraDetalle(long idPedido) {
        return jdbc.queryForMap("""
                SELECT p.id_pedido_abast, p.numero_pedido, p.estado_pedido, p.fecha_solicitud,
                       p.fecha_respuesta, p.motivo_rechazo, s.nombre AS sede, od.numero_despacho
                FROM pedido_abastecimiento p
                JOIN sede s ON s.id_sede = p.id_sede_solicitante
                LEFT JOIN orden_despacho od ON od.id_pedido_abast = p.id_pedido_abast
                WHERE p.id_pedido_abast = ?""", idPedido);
    }

    public List<Map<String, Object>> obtenerItemsConStockCentral(long idPedido, int idPlanta) {
        return jdbc.queryForList("""
                SELECT d.id_insumo, i.nombre, i.unidad_medida, d.cantidad_solicitada,
                       COALESCE(sc.stock_actual, 0) AS stock_central
                FROM detalle_pedido_abast d
                JOIN insumo i ON i.id_insumo = d.id_insumo
                LEFT JOIN stock_sede sc ON sc.id_insumo = d.id_insumo AND sc.id_sede = ?
                WHERE d.id_pedido_abast = ?
                ORDER BY i.nombre""", idPlanta, idPedido);
    }

    public int cancelarPedidoPendiente(long idPedido, int idSede) {
        return jdbc.update("""
                UPDATE pedido_abastecimiento SET estado_pedido='CANCELADO', fecha_respuesta=now()
                WHERE id_pedido_abast=? AND id_sede_solicitante=? AND estado_pedido='PENDIENTE'""",
                idPedido, idSede);
    }

    public void aprobarPedido(long idPedido, int idUsuarioAprueba, String numeroDespacho) {
        jdbc.update("""
                UPDATE pedido_abastecimiento SET estado_pedido='APROBADO', fecha_respuesta=now(), id_usuario_aprueba=?
                WHERE id_pedido_abast=?""", idUsuarioAprueba, idPedido);
        jdbc.update("UPDATE detalle_pedido_abast SET cantidad_aprobada = cantidad_solicitada WHERE id_pedido_abast = ?",
                idPedido);
        jdbc.update("INSERT INTO orden_despacho (id_pedido_abast, numero_despacho) VALUES (?,?)",
                idPedido, numeroDespacho);
    }

    public void rechazarPedido(long idPedido, int idUsuario, String motivo) {
        jdbc.update("""
                UPDATE pedido_abastecimiento SET estado_pedido='RECHAZADO', motivo_rechazo=?,
                       fecha_respuesta=now(), id_usuario_aprueba=?
                WHERE id_pedido_abast=?""", motivo, idUsuario, idPedido);
    }

    public String obtenerNumeroDespacho(long idPedido) {
        return jdbc.queryForObject("SELECT numero_despacho FROM orden_despacho WHERE id_pedido_abast=?",
                String.class, idPedido);
    }

    public void marcarPedidoRecibido(long idPedido) {
        jdbc.update("UPDATE pedido_abastecimiento SET estado_pedido='RECIBIDO' WHERE id_pedido_abast=?", idPedido);
        jdbc.update("UPDATE orden_despacho SET estado_despacho='ENTREGADA' WHERE id_pedido_abast=?", idPedido);
    }
}
