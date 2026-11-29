package com.paolos.sgp.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DAO de catálogos, insumos y recetas estándar (CUS-08). */
@Repository
public class CatalogoDao {
    private final JdbcTemplate jdbc;

    public CatalogoDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listarSedes() {
        return jdbc.queryForList("""
                SELECT id_sede, codigo, nombre, tipo_sede,
                       (tipo_sede = 'PLANTA_CENTRAL') AS es_planta_central
                FROM sede WHERE activo ORDER BY id_sede""");
    }

    public List<Map<String, Object>> listarRoles() {
        return jdbc.queryForList("SELECT id_rol, nombre_rol, descripcion FROM rol ORDER BY id_rol");
    }

    public List<Map<String, Object>> listarCategorias() {
        return jdbc.queryForList("SELECT id_categoria, nombre FROM categoria_producto ORDER BY nombre");
    }

    public List<Map<String, Object>> listarProductosBasico() {
        return jdbc.queryForList("SELECT id_producto, codigo, nombre FROM producto ORDER BY nombre");
    }

    public List<Map<String, Object>> listarProductosPos() {
        return jdbc.queryForList("""
                SELECT p.id_producto, p.codigo, p.nombre, c.nombre AS categoria, p.precio_venta
                FROM producto p
                JOIN categoria_producto c ON c.id_categoria = p.id_categoria
                JOIN receta r ON r.id_producto = p.id_producto
                WHERE p.activo AND r.activa
                ORDER BY c.nombre, p.nombre""");
    }

    public List<Map<String, Object>> buscarProductoActivoConReceta(long idProducto) {
        return jdbc.queryForList("""
                SELECT p.id_producto, p.nombre, p.precio_venta, r.costo_total_produccion
                FROM producto p
                JOIN receta r ON r.id_producto = p.id_producto
                WHERE p.id_producto = ? AND p.activo AND r.activa""", idProducto);
    }

    public List<Map<String, Object>> listarInsumos(boolean incluirInactivos) {
    String sql = "SELECT id_insumo, codigo, nombre, unidad_medida, costo_unitario, " +
                 "stock_minimo_default, stock_optimo_default, activo FROM insumo ";
    if (!incluirInactivos) {
        sql += "WHERE activo ";
    }
    sql += "ORDER BY nombre";
    return jdbc.queryForList(sql);
}
    
    public boolean existeInsumoActivo(long idInsumo) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM insumo WHERE id_insumo = ? AND activo", Integer.class, idInsumo);
        return n != null && n > 0;
    }

    public List<Map<String, Object>> obtenerInsumoActivo(long idInsumo) {
        return jdbc.queryForList("SELECT id_insumo, nombre, costo_unitario FROM insumo WHERE id_insumo = ? AND activo", idInsumo);
    }

    public boolean existeInsumoPorNombreOCodigo(String nombre, String codigo, Integer excluirId) {
        Integer n = excluirId == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM insumo WHERE lower(nombre)=lower(?) OR lower(codigo)=lower(?)",
                        Integer.class, nombre, codigo)
                : jdbc.queryForObject("SELECT COUNT(*) FROM insumo WHERE (lower(nombre)=lower(?) OR lower(codigo)=lower(?)) AND id_insumo <> ?",
                        Integer.class, nombre, codigo, excluirId);
        return n != null && n > 0;
    }

    public Integer crearInsumo(String codigo, String nombre, String unidad, BigDecimal costo,
                               BigDecimal minDef, BigDecimal optDef) {
        Integer id = jdbc.queryForObject("""
                INSERT INTO insumo (codigo, nombre, unidad_medida, costo_unitario, stock_minimo_default, stock_optimo_default)
                VALUES (?,?,?,?,?,?) RETURNING id_insumo""",
                Integer.class, codigo, nombre, unidad, costo, minDef, optDef);
        jdbc.update("""
                INSERT INTO stock_sede (id_sede, id_insumo, stock_actual, stock_minimo, stock_optimo)
                SELECT id_sede, ?, 0, ?, ? FROM sede ON CONFLICT DO NOTHING""", id, minDef, optDef);
        return id;
    }

    public int actualizarInsumo(int idInsumo, String codigo, String nombre, String unidad, BigDecimal costo,
                                BigDecimal minDef, BigDecimal optDef, boolean activo) {
        int n = jdbc.update("""
                UPDATE insumo SET codigo=?, nombre=?, unidad_medida=?, costo_unitario=?,
                       stock_minimo_default=?, stock_optimo_default=?, activo=?
                WHERE id_insumo=?""", codigo, nombre, unidad, costo, minDef, optDef, activo, idInsumo);
        if (n > 0) {
            jdbc.update("UPDATE stock_sede SET stock_minimo=?, stock_optimo=? WHERE id_insumo=?", minDef, optDef, idInsumo);
        }
        return n;
    }

    // ---- Recetas estándar (CUS-08) ----

    public List<Map<String, Object>> listarRecetas() {
        return jdbc.queryForList("""
                SELECT r.id_receta, p.id_producto, p.codigo, p.nombre, c.nombre AS categoria,
                       p.precio_venta, r.version, r.costo_total_produccion, r.activa,
                       (SELECT COUNT(*) FROM detalle_receta dr WHERE dr.id_receta = r.id_receta) AS num_insumos
                FROM receta r
                JOIN producto p ON p.id_producto = r.id_producto
                JOIN categoria_producto c ON c.id_categoria = p.id_categoria
                ORDER BY p.nombre""");
    }

    public List<Map<String, Object>> obtenerReceta(int idReceta) {
        return jdbc.queryForList("""
                SELECT r.id_receta, p.id_producto, p.codigo, p.nombre, p.id_categoria, p.precio_venta,
                       r.version, r.costo_total_produccion, r.activa
                FROM receta r JOIN producto p ON p.id_producto = r.id_producto
                WHERE r.id_receta = ?""", idReceta);
    }

    public List<Map<String, Object>> obtenerDetalleReceta(int idReceta) {
        return jdbc.queryForList("""
                SELECT dr.id_insumo, i.nombre, i.unidad_medida, dr.cantidad_requerida, i.costo_unitario
                FROM detalle_receta dr JOIN insumo i ON i.id_insumo = dr.id_insumo
                WHERE dr.id_receta = ? ORDER BY i.nombre""", idReceta);
    }

    public boolean existeCategoria(int idCategoria) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM categoria_producto WHERE id_categoria = ?", Integer.class, idCategoria);
        return n != null && n > 0;
    }

    public boolean existeProductoPorNombreOCodigo(String nombre, String codigo, Integer excluirProductoId) {
        Integer n = excluirProductoId == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM producto WHERE lower(nombre)=lower(?) OR lower(codigo)=lower(?)",
                        Integer.class, nombre, codigo)
                : jdbc.queryForObject("SELECT COUNT(*) FROM producto WHERE (lower(nombre)=lower(?) OR lower(codigo)=lower(?)) AND id_producto <> ?",
                        Integer.class, nombre, codigo, excluirProductoId);
        return n != null && n > 0;
    }

    public Integer crearProductoYReceta(int idCategoria, String codigo, String nombre, BigDecimal precio) {
        Integer idProducto = jdbc.queryForObject(
                "INSERT INTO producto (id_categoria, codigo, nombre, precio_venta) VALUES (?,?,?,?) RETURNING id_producto",
                Integer.class, idCategoria, codigo, nombre, precio);
        return jdbc.queryForObject("INSERT INTO receta (id_producto) VALUES (?) RETURNING id_receta",
                Integer.class, idProducto);
    }

    public List<Map<String, Object>> bloquearRecetaParaEditar(int idReceta) {
        return jdbc.queryForList(
                "SELECT id_producto, fecha_actualizacion FROM receta WHERE id_receta = ? FOR UPDATE", idReceta);
    }

    public List<Map<String, Object>> obtenerInsumosRecetaRaw(int idReceta) {
        return jdbc.queryForList("SELECT id_insumo, cantidad_requerida FROM detalle_receta WHERE id_receta = ?", idReceta);
    }

    public void actualizarProducto(int idProducto, int idCategoria, String codigo, String nombre, BigDecimal precio) {
        jdbc.update("UPDATE producto SET id_categoria=?, codigo=?, nombre=?, precio_venta=? WHERE id_producto=?",
                idCategoria, codigo, nombre, precio, idProducto);
    }

    public void reemplazarDetalleReceta(int idReceta, Map<Long, BigDecimal> items) {
        jdbc.update("DELETE FROM detalle_receta WHERE id_receta = ?", idReceta);
        for (Map.Entry<Long, BigDecimal> e : items.entrySet()) {
            jdbc.update("INSERT INTO detalle_receta (id_receta, id_insumo, cantidad_requerida) VALUES (?,?,?)",
                    idReceta, e.getKey(), e.getValue());
        }
    }

    public void incrementarVersionReceta(int idReceta) {
        jdbc.update("UPDATE receta SET version = version + 1, fecha_actualizacion = now() WHERE id_receta = ?", idReceta);
    }

    public List<Map<String, Object>> ventasDesdeUltimaActualizacion(int idProducto, Object desde) {
        return jdbc.queryForList("""
                SELECT v.id_sede, SUM(dv.cantidad) AS unidades
                FROM detalle_venta dv JOIN venta v ON v.id_venta = dv.id_venta
                WHERE dv.id_producto = ? AND v.fecha_hora >= ?
                GROUP BY v.id_sede""", idProducto, desde);
    }

    public boolean tieneVentasHistoricas(int idProducto) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM detalle_venta WHERE id_producto = ?", Integer.class, idProducto);
        return n != null && n > 0;
    }

    public int eliminarProducto(int idProducto) {
        return jdbc.update("DELETE FROM producto WHERE id_producto = ?", idProducto);
    }

    public int cambiarEstadoRecetaYProducto(int idReceta, boolean activa) {
        int n = jdbc.update("UPDATE receta SET activa = ? WHERE id_receta = ?", activa, idReceta);
        if (n > 0) {
            jdbc.update("UPDATE producto SET activo = ? WHERE id_producto = (SELECT id_producto FROM receta WHERE id_receta = ?)",
                    activa, idReceta);
        }
        return n;
    }

    public void recalcularCostoReceta(long idReceta) {
        jdbc.update("""
                UPDATE receta r SET costo_total_produccion = COALESCE((
                    SELECT SUM(dr.cantidad_requerida * i.costo_unitario)
                    FROM detalle_receta dr JOIN insumo i ON i.id_insumo = dr.id_insumo
                    WHERE dr.id_receta = r.id_receta), 0)
                WHERE r.id_receta = ?""", idReceta);
    }

    public void recalcularCostosPorInsumo(long idInsumo) {
        jdbc.update("""
                UPDATE receta r SET costo_total_produccion = COALESCE((
                    SELECT SUM(dr.cantidad_requerida * i.costo_unitario)
                    FROM detalle_receta dr JOIN insumo i ON i.id_insumo = dr.id_insumo
                    WHERE dr.id_receta = r.id_receta), 0)
                WHERE r.id_receta IN (SELECT id_receta FROM detalle_receta WHERE id_insumo = ?)""", idInsumo);
    }
}
