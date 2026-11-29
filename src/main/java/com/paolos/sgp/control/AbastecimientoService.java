package com.paolos.sgp.control;

import com.paolos.sgp.dao.AbastecimientoDao;
import com.paolos.sgp.dao.CatalogoDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.SesionUsuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** Control de pedidos de abastecimiento interno y despachos (CUS-06). */
@Service
public class AbastecimientoService {
    private final AbastecimientoDao dao;
    private final CatalogoDao catalogoDao;
    private final InventarioService inventario;
    private final AuditoriaService auditoria;

    public AbastecimientoService(AbastecimientoDao dao, CatalogoDao catalogoDao,
                                 InventarioService inventario, AuditoriaService auditoria) {
        this.dao = dao;
        this.catalogoDao = catalogoDao;
        this.inventario = inventario;
        this.auditoria = auditoria;
    }

    public record ItemPedidoCmd(Long idInsumo, BigDecimal cantidad) {}

    @Transactional
    public Map<String, Object> crearPedido(SesionUsuario u, List<ItemPedidoCmd> rawItems) {
        if (u.idSede() == null || u.plantaCentral()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Los pedidos los genera el personal de cocina de una sede (no la planta central)");
        }
        if (rawItems == null || rawItems.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Agregue al menos un insumo al pedido");
        }
        Map<Long, BigDecimal> items = new LinkedHashMap<>();
        for (ItemPedidoCmd it : rawItems) {
            if (it == null || it.idInsumo() == null || it.cantidad() == null || it.cantidad().signum() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Cada insumo requiere una cantidad mayor a cero");
            }
            items.merge(it.idInsumo(), it.cantidad(), BigDecimal::add);
        }
        for (Long idInsumo : items.keySet()) {
            if (!catalogoDao.existeInsumoActivo(idInsumo)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Un insumo del pedido no existe en el catálogo");
            }
        }
        int idPlanta = dao.obtenerIdPlantaCentral();
        String numeroPedido = dao.generarNumeroPedido();
        Long idPedido = dao.insertarPedido(numeroPedido, u.idSede(), idPlanta, u.idUsuario());
        for (Map.Entry<Long, BigDecimal> e : items.entrySet()) {
            dao.insertarDetallePedido(idPedido, e.getKey(), e.getValue());
        }
        inventario.notificar(idPlanta, "ALMACEN", "Nuevo pedido " + numeroPedido + " de " + u.sedeNombre());
        auditoria.registrar(u.idUsuario(), u.idSede(), "CREAR_PEDIDO", "ABASTECIMIENTO",
                "pedido_abastecimiento", idPedido, numeroPedido);
        return Map.of("id", idPedido, "codigo", numeroPedido, "mensaje", "Pedido enviado con estado Pendiente");
    }

    public List<Map<String, Object>> listarMisPedidos(SesionUsuario u) {
        if (u.idSede() == null) return List.of();
        return dao.listarPedidosSede(u.idSede());
    }

    public List<Map<String, Object>> listarPedidosRecibidos(SesionUsuario u) {
        exigirPlanta(u);
        return dao.listarPedidosPlantaCentral();
    }

    public Map<String, Object> detallePedido(SesionUsuario u, long idPedido) {
        Map<String, Object> p = pedido(idPedido, false);
        boolean esCentral = "ALMACEN".equals(u.rol()) && u.plantaCentral();
        if (!esCentral && !Objects.equals(((Number) p.get("id_sede_solicitante")).intValue(), u.idSede())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "No tiene acceso a este pedido");
        }
        int idPlanta = ((Number) p.get("id_sede_planta")).intValue();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pedido", dao.obtenerCabeceraDetalle(idPedido));
        out.put("items", itemsConStock(idPedido, idPlanta));
        return out;
    }

    @Transactional
    public Map<String, String> cancelarPedido(SesionUsuario u, long idPedido) {
        int n = dao.cancelarPedidoPendiente(idPedido, u.idSede());
        if (n == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Solo se pueden cancelar pedidos propios que estén Pendientes");
        }
        auditoria.registrar(u.idUsuario(), u.idSede(), "CANCELAR_PEDIDO", "ABASTECIMIENTO",
                "pedido_abastecimiento", idPedido, null);
        return Map.of("mensaje", "Pedido cancelado");
    }

    @Transactional
    public Map<String, Object> aprobarPedido(SesionUsuario u, long idPedido) {
        exigirPlanta(u);
        Map<String, Object> p = pedido(idPedido, true);
        if (!"PENDIENTE".equals(p.get("estado_pedido"))) {
            throw new ApiException(HttpStatus.CONFLICT, "El pedido ya fue atendido (estado " + p.get("estado_pedido") + ")");
        }
        int idPlanta = ((Number) p.get("id_sede_planta")).intValue();
        List<Map<String, Object>> items = itemsConStock(idPedido, idPlanta);
        List<Map<String, Object>> faltantes = new ArrayList<>();
        for (Map<String, Object> it : items) {
            if (!(Boolean) it.get("suficiente")) faltantes.add(it);
        }
        if (!faltantes.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Stock central insuficiente para " + faltantes.size() + " insumo(s). Revise las cantidades o rechace el pedido",
                    Map.of("faltantes", faltantes));
        }
        String numeroPedido = (String) p.get("numero_pedido");
        int sedeDestino = ((Number) p.get("id_sede_solicitante")).intValue();
        String numeroDespacho = dao.generarNumeroDespacho();
        dao.aprobarPedido(idPedido, u.idUsuario(), numeroDespacho);

        for (Map<String, Object> it : items) {
            inventario.moverStock(u.idSede(), ((Number) it.get("id_insumo")).longValue(),
                    ((BigDecimal) it.get("cantidad_solicitada")).negate(),
                    "SALIDA", "DESPACHO_PEDIDO", numeroDespacho, null, null, null, idPedido, u.idUsuario());
        }
        String msg = "Pedido " + numeroPedido + " aprobado. Orden de despacho " + numeroDespacho;
        inventario.notificar(sedeDestino, "COCINA", msg);
        inventario.notificar(sedeDestino, "ALMACEN", msg);
        auditoria.registrar(u.idUsuario(), u.idSede(), "APROBAR_PEDIDO", "ABASTECIMIENTO",
                "pedido_abastecimiento", idPedido, numeroDespacho);
        return Map.of("mensaje", msg, "ordenDespacho", numeroDespacho);
    }

    @Transactional
    public Map<String, String> rechazarPedido(SesionUsuario u, long idPedido, String motivoRaw) {
        exigirPlanta(u);
        if (motivoRaw == null || motivoRaw.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese el motivo del rechazo");
        }
        String motivo = motivoRaw.trim();
        if (motivo.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El motivo no puede superar 200 caracteres");
        }
        Map<String, Object> p = pedido(idPedido, true);
        if (!"PENDIENTE".equals(p.get("estado_pedido"))) {
            throw new ApiException(HttpStatus.CONFLICT, "El pedido ya fue atendido (estado " + p.get("estado_pedido") + ")");
        }
        dao.rechazarPedido(idPedido, u.idUsuario(), motivo);
        int sedeDestino = ((Number) p.get("id_sede_solicitante")).intValue();
        inventario.notificar(sedeDestino, "COCINA",
                "Pedido " + p.get("numero_pedido") + " rechazado: " + motivo);
        auditoria.registrar(u.idUsuario(), u.idSede(), "RECHAZAR_PEDIDO", "ABASTECIMIENTO",
                "pedido_abastecimiento", idPedido, motivo);
        return Map.of("mensaje", "Pedido rechazado y sede notificada");
    }

    @Transactional
    public Map<String, String> recibirPedido(SesionUsuario u, long idPedido) {
        Map<String, Object> p = pedido(idPedido, true);
        if (!Objects.equals(((Number) p.get("id_sede_solicitante")).intValue(), u.idSede())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Solo el almacén de la sede solicitante puede recibir este pedido");
        }
        if (!"APROBADO".equals(p.get("estado_pedido"))) {
            throw new ApiException(HttpStatus.CONFLICT, "Solo se pueden recibir pedidos aprobados");
        }
        int idPlanta = ((Number) p.get("id_sede_planta")).intValue();
        String numeroDespacho = dao.obtenerNumeroDespacho(idPedido);
        for (Map<String, Object> it : itemsConStock(idPedido, idPlanta)) {
            inventario.moverStock(u.idSede(), ((Number) it.get("id_insumo")).longValue(),
                    (BigDecimal) it.get("cantidad_solicitada"),
                    "INGRESO", "PEDIDO_ABASTECIMIENTO", numeroDespacho, null, null, null, idPedido, u.idUsuario());
        }
        dao.marcarPedidoRecibido(idPedido);
        auditoria.registrar(u.idUsuario(), u.idSede(), "RECIBIR_PEDIDO", "ABASTECIMIENTO",
                "pedido_abastecimiento", idPedido, numeroDespacho);
        return Map.of("mensaje", "Recepción registrada: el stock de la sede fue actualizado");
    }

    private void exigirPlanta(SesionUsuario u) {
        if (!u.plantaCentral()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Solo el Encargado de Almacén de la planta central atiende pedidos");
        }
    }

    private Map<String, Object> pedido(long idPedido, boolean bloquear) {
        List<Map<String, Object>> r = dao.buscarPedido(idPedido, bloquear);
        if (r.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Pedido no encontrado");
        return r.get(0);
    }

    private List<Map<String, Object>> itemsConStock(long idPedido, int idPlanta) {
        List<Map<String, Object>> items = dao.obtenerItemsConStockCentral(idPedido, idPlanta);
        for (Map<String, Object> it : items) {
            it.put("suficiente",
                    ((BigDecimal) it.get("stock_central")).compareTo((BigDecimal) it.get("cantidad_solicitada")) >= 0);
        }
        return items;
    }
}
