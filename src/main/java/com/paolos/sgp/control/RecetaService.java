package com.paolos.sgp.control;

import com.paolos.sgp.dao.CatalogoDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.SesionUsuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** Control de catálogo de insumos y recetas estándar (CUS-08). */
@Service
public class RecetaService {
    private final CatalogoDao dao;
    private final InventarioService inventario;
    private final AuditoriaService auditoria;

    public RecetaService(CatalogoDao dao, InventarioService inventario, AuditoriaService auditoria) {
        this.dao = dao;
        this.inventario = inventario;
        this.auditoria = auditoria;
    }

    public record InsumoCmd(String codigo, String nombre, String unidadMedida, BigDecimal costoUnitario,
                            BigDecimal stockMinimoDefault, BigDecimal stockOptimoDefault, Boolean activo) {}
    public record ItemRecetaCmd(Long idInsumo, BigDecimal cantidad) {}
    public record RecetaCmd(String codigo, String nombre, Integer idCategoria, BigDecimal precioVenta,
                            List<ItemRecetaCmd> items, Boolean ajustarInventario) {}

    public List<Map<String, Object>> listarInsumos(boolean todos, SesionUsuario u) {
        boolean verTodos = todos && "ADMIN".equals(u.rol());
        return dao.listarInsumos(verTodos);
    }

    @Transactional
    public Map<String, Object> crearInsumo(SesionUsuario u, InsumoCmd cmd) {
        validarInsumo(cmd);
        String codigo = generarCodigo(cmd.codigo(), "INS");
        if (dao.existeInsumoPorNombreOCodigo(cmd.nombre().trim(), codigo, null)) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya existe un insumo con ese nombre o código");
        }
        Integer id = dao.crearInsumo(codigo, cmd.nombre().trim(), cmd.unidadMedida().trim(),
                cmd.costoUnitario(), cmd.stockMinimoDefault(), cmd.stockOptimoDefault());
        auditoria.registrar(u.idUsuario(), u.idSede(), "CREAR_INSUMO", "CATALOGO", "insumo", id, cmd.nombre().trim());
        return Map.of("id", id, "mensaje", "Insumo creado");
    }

    @Transactional
    public Map<String, String> editarInsumo(SesionUsuario u, int idInsumo, InsumoCmd cmd) {
        validarInsumo(cmd);
        String codigo = generarCodigo(cmd.codigo(), "INS-" + idInsumo);
        if (dao.existeInsumoPorNombreOCodigo(cmd.nombre().trim(), codigo, idInsumo)) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya existe otro insumo con ese nombre o código");
        }
        int n = dao.actualizarInsumo(idInsumo, codigo, cmd.nombre().trim(), cmd.unidadMedida().trim(),
                cmd.costoUnitario(), cmd.stockMinimoDefault(), cmd.stockOptimoDefault(),
                cmd.activo() == null || cmd.activo());
        if (n == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Insumo no encontrado");
        }
        dao.recalcularCostosPorInsumo(idInsumo);
        auditoria.registrar(u.idUsuario(), u.idSede(), "EDITAR_INSUMO", "CATALOGO", "insumo", idInsumo, cmd.nombre().trim());
        return Map.of("mensaje", "Insumo actualizado");
    }

    public List<Map<String, Object>> listarRecetas() {
        return dao.listarRecetas();
    }

    public Map<String, Object> obtenerReceta(int idReceta) {
        List<Map<String, Object>> r = dao.obtenerReceta(idReceta);
        if (r.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Receta no encontrada");
        Map<String, Object> out = new LinkedHashMap<>(r.get(0));
        out.put("items", dao.obtenerDetalleReceta(idReceta));
        return out;
    }

    @Transactional
    public Map<String, Object> crearReceta(SesionUsuario u, RecetaCmd cmd) {
        Map<Long, BigDecimal> items = validarReceta(cmd);
        String codigo = generarCodigo(cmd.codigo(), "PROD");
        if (dao.existeProductoPorNombreOCodigo(cmd.nombre().trim(), codigo, null)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Ya existe un producto con ese nombre o código. Edite la receta existente");
        }
        Integer idReceta = dao.crearProductoYReceta(cmd.idCategoria(), codigo, cmd.nombre().trim(), cmd.precioVenta());
        dao.reemplazarDetalleReceta(idReceta, items);
        dao.recalcularCostoReceta(idReceta);
        auditoria.registrar(u.idUsuario(), u.idSede(), "CREAR_RECETA", "RECETAS", "receta", idReceta, cmd.nombre().trim());
        return Map.of("id", idReceta, "mensaje", "Receta guardada correctamente");
    }

    @Transactional
    public Map<String, Object> editarReceta(SesionUsuario u, int idReceta, RecetaCmd cmd) {
        Map<Long, BigDecimal> nuevo = validarReceta(cmd);
        List<Map<String, Object>> r = dao.bloquearRecetaParaEditar(idReceta);
        if (r.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Receta no encontrada");

        int idProducto = ((Number) r.get(0).get("id_producto")).intValue();
        Object desde = r.get(0).get("fecha_actualizacion");
        String codigo = generarCodigo(cmd.codigo(), "PROD-" + idProducto);
        if (dao.existeProductoPorNombreOCodigo(cmd.nombre().trim(), codigo, idProducto)) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya existe otro producto con ese nombre o código");
        }

        Map<Long, BigDecimal> viejo = new LinkedHashMap<>();
        for (Map<String, Object> f : dao.obtenerInsumosRecetaRaw(idReceta)) {
            viejo.put(((Number) f.get("id_insumo")).longValue(), (BigDecimal) f.get("cantidad_requerida"));
        }

        dao.actualizarProducto(idProducto, cmd.idCategoria(), codigo, cmd.nombre().trim(), cmd.precioVenta());
        dao.reemplazarDetalleReceta(idReceta, nuevo);

        int movimientos = 0;
        if (Boolean.TRUE.equals(cmd.ajustarInventario())) {
            Set<Long> ids = new LinkedHashSet<>(viejo.keySet());
            ids.addAll(nuevo.keySet());
            for (Map<String, Object> v : dao.ventasDesdeUltimaActualizacion(idProducto, desde)) {
                int idSede = ((Number) v.get("id_sede")).intValue();
                BigDecimal unidades = BigDecimal.valueOf(((Number) v.get("unidades")).longValue());
                for (Long idInsumo : ids) {
                    BigDecimal dif = viejo.getOrDefault(idInsumo, BigDecimal.ZERO)
                            .subtract(nuevo.getOrDefault(idInsumo, BigDecimal.ZERO));
                    BigDecimal ajuste = dif.multiply(unidades);
                    if (ajuste.signum() != 0) {
                        inventario.moverStock(idSede, idInsumo, ajuste, "AJUSTE_RECETA", "CAMBIO_RECETA",
                                "Receta " + cmd.nombre().trim(), null, null, null, null, u.idUsuario());
                        movimientos++;
                    }
                }
            }
        }
        dao.incrementarVersionReceta(idReceta);
        dao.recalcularCostoReceta(idReceta);
        auditoria.registrar(u.idUsuario(), u.idSede(), "EDITAR_RECETA", "RECETAS", "receta", idReceta,
                cmd.nombre().trim() + (movimientos > 0 ? " (ajustes=" + movimientos + ")" : ""));
        return Map.of("mensaje", "Receta actualizada y costo recalculado", "ajustesInventario", movimientos);
    }

    @Transactional
    public Map<String, String> eliminarReceta(SesionUsuario u, int idReceta) {
        List<Map<String, Object>> r = dao.obtenerReceta(idReceta);
        if (r.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Receta no encontrada");
        int idProducto = ((Number) r.get(0).get("id_producto")).intValue();
        if (dao.tieneVentasHistoricas(idProducto)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "La receta posee ventas registradas. ¿Desea desactivarla para que no esté disponible en futuras ventas?",
                    Map.of("requiereDesactivacion", true));
        }
        dao.eliminarProducto(idProducto);
        auditoria.registrar(u.idUsuario(), u.idSede(), "ELIMINAR_RECETA", "RECETAS", "receta", idReceta,
                (String) r.get(0).get("nombre"));
        return Map.of("mensaje", "Receta eliminada correctamente");
    }

    @Transactional
    public Map<String, String> cambiarEstadoReceta(SesionUsuario u, int idReceta, boolean activa) {
        int n = dao.cambiarEstadoRecetaYProducto(idReceta, activa);
        if (n == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Receta no encontrada");
        auditoria.registrar(u.idUsuario(), u.idSede(), activa ? "ACTIVAR_RECETA" : "DESACTIVAR_RECETA",
                "RECETAS", "receta", idReceta, null);
        return Map.of("mensaje", activa ? "Receta activada" : "Receta desactivada: ya no aparece en el POS");
    }

    private void validarInsumo(InsumoCmd c) {
        if (c == null || c.nombre() == null || c.nombre().isBlank()
                || c.unidadMedida() == null || c.unidadMedida().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese nombre y unidad de medida");
        }
        if (c.costoUnitario() == null || c.costoUnitario().signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Costo unitario inválido");
        }
        if (c.stockMinimoDefault() == null || c.stockMinimoDefault().signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El Stock Crítico debe ser mayor a cero");
        }
        if (c.stockOptimoDefault() == null || c.stockOptimoDefault().compareTo(c.stockMinimoDefault()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El stock óptimo debe ser mayor o igual al crítico");
        }
    }

    private Map<Long, BigDecimal> validarReceta(RecetaCmd c) {
        if (c == null || c.nombre() == null || c.nombre().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese el nombre del producto");
        }
        if (c.idCategoria() == null || !dao.existeCategoria(c.idCategoria())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione una categoría válida");
        }
        if (c.precioVenta() == null || c.precioVenta().signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese un precio de venta válido");
        }
        if (c.items() == null || c.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La receta debe contener al menos un insumo");
        }
        Map<Long, BigDecimal> items = new LinkedHashMap<>();
        for (ItemRecetaCmd it : c.items()) {
            if (it == null || it.idInsumo() == null || it.cantidad() == null || it.cantidad().signum() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Cada insumo requiere una cantidad mayor a cero");
            }
            if (!dao.existeInsumoActivo(it.idInsumo())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Un insumo de la receta no existe o está inactivo");
            }
            items.merge(it.idInsumo(), it.cantidad(), BigDecimal::add);
        }
        return items;
    }

    private String generarCodigo(String provisto, String prefijo) {
        if (provisto != null && !provisto.isBlank()) {
            return provisto.trim().toUpperCase();
        }
        return prefijo + "-" + Long.toString(System.currentTimeMillis() % 100000);
    }
}
