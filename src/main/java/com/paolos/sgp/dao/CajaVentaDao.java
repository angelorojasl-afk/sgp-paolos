package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DAO de turnos de caja, ventas POS, detalle_venta y pago_venta (CUS-01 y CUS-02). */
@Repository
public class CajaVentaDao {
    private final JdbcTemplate jdbc;

    public CajaVentaDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> obtenerTurnoActivo(int idUsuario) {
        return jdbc.queryForList("""
                SELECT id_turno, fecha_apertura, monto_inicial, estado_turno
                FROM turno_caja
                WHERE id_usuario_apertura = ? AND estado_turno IN ('ABIERTO', 'EN_CUADRE')""", idUsuario);
    }

    public List<Map<String, Object>> bloquearTurnoActivo(int idUsuario) {
        return jdbc.queryForList("""
                SELECT id_turno, monto_inicial, estado_turno
                FROM turno_caja
                WHERE id_usuario_apertura = ? AND estado_turno IN ('ABIERTO', 'EN_CUADRE')
                FOR UPDATE""", idUsuario);
    }

    public Long abrirTurno(int idSede, int idUsuario, BigDecimal montoInicial) {
        return jdbc.queryForObject("""
                INSERT INTO turno_caja (id_sede, id_usuario_apertura, monto_inicial)
                VALUES (?,?,?) RETURNING id_turno""", Long.class, idSede, idUsuario, montoInicial);
    }

    public void cambiarEstadoTurno(long idTurno, String estado) {
        jdbc.update("UPDATE turno_caja SET estado_turno = ? WHERE id_turno = ?", estado, idTurno);
    }

    public void cancelarCuadreUsuario(int idUsuario) {
        jdbc.update("UPDATE turno_caja SET estado_turno = 'ABIERTO' WHERE id_usuario_apertura = ? AND estado_turno = 'EN_CUADRE'",
                idUsuario);
    }

    public List<Map<String, Object>> totalesPagoTurno(long idTurno) {
        return jdbc.queryForList("""
                SELECT pv.metodo_pago, SUM(pv.monto_pagado) AS total, COUNT(DISTINCT v.id_venta) AS n
                FROM pago_venta pv
                JOIN venta v ON v.id_venta = pv.id_venta
                WHERE v.id_turno = ? AND v.estado_venta = 'COMPLETADA' AND pv.estado_pago = 'APROBADO'
                GROUP BY pv.metodo_pago""", idTurno);
    }

    public Map<String, Object> validarPagosElectronicosTurno(long idTurno) {
        return jdbc.queryForMap("""
                SELECT COUNT(*) AS total_electronicas,
                       COUNT(*) FILTER (WHERE pv.codigo_autorizacion IS NULL OR pv.estado_pago <> 'APROBADO') AS sin_codigo
                FROM pago_venta pv
                JOIN venta v ON v.id_venta = pv.id_venta
                WHERE v.id_turno = ? AND v.estado_venta = 'COMPLETADA' AND pv.metodo_pago <> 'EFECTIVO'""", idTurno);
    }

    public void cerrarTurnoConArqueo(long idTurno, BigDecimal efEsp, BigDecimal taEsp, BigDecimal biEsp,
                                     BigDecimal efCont, BigDecimal dif, String justificacion) {
        jdbc.update("""
                UPDATE turno_caja
                   SET efectivo_esperado=?, tarjeta_esperado=?, billetera_esperado=?,
                       efectivo_contado=?, diferencia=?, justificacion_descuadre=?,
                       estado_turno='CERRADO', fecha_cierre=now()
                 WHERE id_turno=?""", efEsp, taEsp, biEsp, efCont, dif, justificacion, idTurno);
    }

    public Map<String, Object> obtenerResumenArqueoCerrado(long idTurno) {
        return jdbc.queryForMap("""
                SELECT t.id_turno, t.efectivo_esperado, t.tarjeta_esperado, t.billetera_esperado,
                       t.efectivo_contado, t.diferencia, t.justificacion_descuadre, t.fecha_apertura,
                       t.fecha_cierre, t.monto_inicial, s.nombre AS sede, u.nombres_completos AS cajero
                FROM turno_caja t
                JOIN sede s ON s.id_sede = t.id_sede
                JOIN usuario u ON u.id_usuario = t.id_usuario_apertura
                WHERE t.id_turno = ?""", idTurno);
    }

    public String siguienteSerieCorrelativo(String tipoComprobante) {
        boolean factura = "FACTURA".equals(tipoComprobante);
        Long nro = jdbc.queryForObject("SELECT nextval('" + (factura ? "seq_factura" : "seq_boleta") + "')", Long.class);
        return (factura ? "F001-" : "B001-") + String.format("%08d", nro);
    }

    public Long insertarVenta(long idTurno, int idSede, int idUsuario, String tipoComprobante,
                              String serieCorrelativo, String tipoVenta, BigDecimal subtotal, BigDecimal igv,
                              BigDecimal total, boolean sincronizado, String clienteDoc, String clienteNombre) {
        return jdbc.queryForObject("""
                INSERT INTO venta (id_turno, id_sede, id_usuario, tipo_comprobante, serie_correlativo,
                                   tipo_venta, subtotal, igv, total, sincronizado, cliente_doc, cliente_nombre)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id_venta""", Long.class,
                idTurno, idSede, idUsuario, tipoComprobante, serieCorrelativo, tipoVenta,
                subtotal, igv, total, sincronizado, clienteDoc, clienteNombre);
    }

    public void insertarDetalleVenta(long idVenta, long idProducto, int cantidad,
                                     BigDecimal precio, BigDecimal costoSnapshot, BigDecimal subtotalLinea) {
        jdbc.update("""
                INSERT INTO detalle_venta (id_venta, id_producto, cantidad, precio_unitario, costo_unitario_snapshot, subtotal_linea)
                VALUES (?,?,?,?,?,?)""", idVenta, idProducto, cantidad, precio, costoSnapshot, subtotalLinea);
    }

    public void insertarPagoVenta(long idVenta, String metodoPago, BigDecimal montoRecibido,
                                  BigDecimal montoPagado, BigDecimal vuelto, String codigoAut, String estadoPago) {
        jdbc.update("""
                INSERT INTO pago_venta (id_venta, metodo_pago, monto_recibido, monto_pagado, vuelto, codigo_autorizacion, estado_pago)
                VALUES (?,?,?,?,?,?,?)""", idVenta, metodoPago, montoRecibido, montoPagado, vuelto, codigoAut, estadoPago);
    }

    public List<Map<String, Object>> ventasPendientesSincronizar(int idSede) {
        return jdbc.queryForList("""
                SELECT id_venta, serie_correlativo, tipo_comprobante, total, fecha_hora
                FROM venta WHERE id_sede = ? AND NOT sincronizado ORDER BY id_venta""", idSede);
    }

    public int marcarVentasSincronizadas(int idSede) {
        return jdbc.update("UPDATE venta SET sincronizado = TRUE WHERE id_sede = ? AND NOT sincronizado", idSede);
    }
}
