package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** DAO de consultas analíticas para CUS-09 (ventas, rentabilidad, inventario, mermas). */
@Repository
public class ReporteDao {
    private static final String FECHA_LIMA = "(%s AT TIME ZONE 'America/Lima')::date";

    private final JdbcTemplate jdbc;

    public ReporteDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> indicadoresVentas(LocalDate d, LocalDate h, Long idSede, Long idProducto, String metodo) {
        Filtro f = filtroVentas(d, h, idSede, idProducto, metodo);
        return jdbc.queryForMap(
                "SELECT COALESCE(SUM(dv.subtotal_linea),0) AS total, COUNT(DISTINCT v.id_venta) AS num"
                        + f.from + f.where, f.params.toArray());
    }

    public List<Map<String, Object>> ventasPorDia(LocalDate d, LocalDate h, Long idSede, Long idProducto, String metodo) {
        Filtro f = filtroVentas(d, h, idSede, idProducto, metodo);
        return jdbc.queryForList("SELECT to_char(" + String.format(FECHA_LIMA, "v.fecha_hora")
                + ", 'YYYY-MM-DD') AS etiqueta, SUM(dv.subtotal_linea) AS total"
                + f.from + f.where + " GROUP BY 1 ORDER BY 1", f.params.toArray());
    }

    public List<Map<String, Object>> ventasPorProducto(LocalDate d, LocalDate h, Long idSede, Long idProducto, String metodo) {
        Filtro f = filtroVentas(d, h, idSede, idProducto, metodo);
        return jdbc.queryForList("SELECT pr.nombre AS etiqueta, SUM(dv.subtotal_linea) AS total"
                + f.from + " JOIN producto pr ON pr.id_producto = dv.id_producto"
                + f.where + " GROUP BY 1 ORDER BY 2 DESC LIMIT 10", f.params.toArray());
    }

    public List<Map<String, Object>> filasVentas(LocalDate d, LocalDate h, Long idSede, Long idProducto, String metodo) {
        Filtro f = filtroVentas(d, h, idSede, idProducto, metodo);
        return jdbc.queryForList("SELECT v.id_venta, to_char(v.fecha_hora AT TIME ZONE 'America/Lima','YYYY-MM-DD HH24:MI') AS fecha,"
                + " s.nombre AS sede, v.serie_correlativo AS comprobante, v.tipo_venta, pv.metodo_pago,"
                + " pr.nombre AS producto, dv.cantidad, dv.subtotal_linea AS subtotal"
                + f.from + " JOIN sede s ON s.id_sede = v.id_sede JOIN producto pr ON pr.id_producto = dv.id_producto"
                + f.where + " ORDER BY v.fecha_hora DESC, dv.id_detalle_venta LIMIT 2000", f.params.toArray());
    }

    public List<Map<String, Object>> filasRentabilidad(LocalDate d, LocalDate h, Long idSede, Long idProducto) {
        StringBuilder w = new StringBuilder(" WHERE v.estado_venta='COMPLETADA' AND "
                + String.format(FECHA_LIMA, "v.fecha_hora") + " BETWEEN ? AND ?");
        List<Object> p = new ArrayList<>(List.of(d, h));
        if (idSede != null) { w.append(" AND v.id_sede = ?"); p.add(idSede); }
        if (idProducto != null) { w.append(" AND dv.id_producto = ?"); p.add(idProducto); }
        return jdbc.queryForList("""
                SELECT pr.nombre AS producto, s.nombre AS sede, SUM(dv.cantidad) AS unidades,
                       SUM(dv.subtotal_linea) AS ingresos,
                       SUM(dv.cantidad * dv.costo_unitario_snapshot) AS costos
                FROM detalle_venta dv
                JOIN venta v ON v.id_venta = dv.id_venta
                JOIN producto pr ON pr.id_producto = dv.id_producto
                JOIN sede s ON s.id_sede = v.id_sede""" + w
                + " GROUP BY pr.nombre, s.nombre ORDER BY pr.nombre, s.nombre", p.toArray());
    }

    public List<Map<String, Object>> filasInventario(LocalDate d, LocalDate h, Long idSede, Long idInsumo) {
        String fm = String.format(FECHA_LIMA, "m.fecha_hora");
        List<Object> p = new ArrayList<>(List.of(d, h, d, h));
        StringBuilder w = new StringBuilder(" WHERE i.activo");
        if (idSede != null) { w.append(" AND st.id_sede = ?"); p.add(idSede); }
        if (idInsumo != null) { w.append(" AND st.id_insumo = ?"); p.add(idInsumo); }
        String sub = "SELECT %s SUM(m.cantidad) FROM movimiento_inventario m"
                + " WHERE m.id_sede = st.id_sede AND m.id_insumo = st.id_insumo AND m.cantidad %s 0"
                + " AND " + fm + " BETWEEN ? AND ?";
        String sql = "SELECT s.nombre AS sede, i.nombre AS insumo, i.unidad_medida AS unidad,"
                + " st.stock_actual, st.stock_minimo AS stock_critico,"
                + " (st.stock_actual <= st.stock_minimo) AS en_alerta,"
                + " COALESCE((" + String.format(sub, "", ">") + "), 0) AS ingresos,"
                + " COALESCE((" + String.format(sub, "-", "<") + "), 0) AS salidas"
                + " FROM stock_sede st JOIN sede s ON s.id_sede = st.id_sede JOIN insumo i ON i.id_insumo = st.id_insumo"
                + w + " ORDER BY s.id_sede, i.nombre";
        return jdbc.queryForList(sql, p.toArray());
    }

    public List<Map<String, Object>> filasMermas(LocalDate d, LocalDate h, Long idSede, Long idInsumo, String motivo) {
        StringBuilder w = new StringBuilder(" WHERE m.tipo_movimiento = 'MERMA' AND "
                + String.format(FECHA_LIMA, "m.fecha_hora") + " BETWEEN ? AND ?");
        List<Object> p = new ArrayList<>(List.of(d, h));
        if (idSede != null) { w.append(" AND m.id_sede = ?"); p.add(idSede); }
        if (idInsumo != null) { w.append(" AND m.id_insumo = ?"); p.add(idInsumo); }
        if (motivo != null && !motivo.isBlank()) { w.append(" AND m.motivo = ?"); p.add(motivo.trim().toUpperCase()); }
        return jdbc.queryForList("""
                SELECT to_char(m.fecha_hora AT TIME ZONE 'America/Lima', 'YYYY-MM-DD HH24:MI') AS fecha,
                       s.nombre AS sede, i.nombre AS insumo, i.unidad_medida AS unidad,
                       ABS(m.cantidad) AS cantidad, m.motivo, m.comentario,
                       ROUND(ABS(m.cantidad) * m.costo_unitario, 2) AS costo_total,
                       u.nombres_completos AS usuario
                FROM movimiento_inventario m
                JOIN sede s ON s.id_sede = m.id_sede
                JOIN insumo i ON i.id_insumo = m.id_insumo
                LEFT JOIN usuario u ON u.id_usuario = m.id_usuario""" + w + " ORDER BY m.fecha_hora DESC LIMIT 2000", p.toArray());
    }

    private record Filtro(String from, String where, List<Object> params) {}

    private Filtro filtroVentas(LocalDate d, LocalDate h, Long idSede, Long idProducto, String metodo) {
        String from = " FROM detalle_venta dv JOIN venta v ON v.id_venta = dv.id_venta "
                + "LEFT JOIN pago_venta pv ON pv.id_venta = v.id_venta ";
        StringBuilder w = new StringBuilder(" WHERE v.estado_venta = 'COMPLETADA' AND "
                + String.format(FECHA_LIMA, "v.fecha_hora") + " BETWEEN ? AND ?");
        List<Object> p = new ArrayList<>(List.of(d, h));
        if (idSede != null) { w.append(" AND v.id_sede = ?"); p.add(idSede); }
        if (idProducto != null) { w.append(" AND dv.id_producto = ?"); p.add(idProducto); }
        if (metodo != null && !metodo.isBlank()) {
            w.append(" AND pv.metodo_pago = ?");
            p.add(metodo.trim().toUpperCase());
        }
        return new Filtro(from, w.toString(), p);
    }
}
