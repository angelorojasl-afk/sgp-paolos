package com.paolos.sgp.control;

import com.paolos.sgp.dao.CatalogoDao;
import com.paolos.sgp.dao.InventarioDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.SesionUsuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Control de Inventario (DAS 5.1):
 * - CUS-03: Descuento automático por Receta Estándar tras confirmar venta.
 * - CUS-04: Registro de mermas (Caducidad, Desperdicio, Otros).
 * - CUS-05: Generación y revisión de alertas de stock crítico.
 * - CUS-07: Ingresos y salidas manuales de almacén.
 */
@Service
public class InventarioService {
    private static final Logger log = LoggerFactory.getLogger(InventarioService.class);
    private static final Set<String> MOTIVOS_MERMA = Set.of("CADUCIDAD", "DESPERDICIO", "OTROS");
    private static final Set<String> SUBTIPOS_INGRESO = Set.of("COMPRA", "DEVOLUCION", "AJUSTE");
    private static final Set<String> SUBTIPOS_SALIDA = Set.of("TRASLADO", "CONSUMO_INTERNO", "AJUSTE");

    private final InventarioDao dao;
    private final CatalogoDao catalogoDao;
    private final AuditoriaService auditoria;

    public InventarioService(InventarioDao dao, CatalogoDao catalogoDao, AuditoriaService auditoria) {
        this.dao = dao;
        this.catalogoDao = catalogoDao;
        this.auditoria = auditoria;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void alConfirmarVenta(VentaConfirmadaEvent ev) {
        try {
            List<Map<String, Object>> consumo = dao.consumoPorVenta(ev.idVenta());
            for (Map<String, Object> fila : consumo) {
                long idInsumo = ((Number) fila.get("id_insumo")).longValue();
                BigDecimal total = (BigDecimal) fila.get("total");
                moverStock(ev.idSede(), idInsumo, total.negate(), "SALIDA_VENTA", "VENTA",
                        "Venta #" + ev.idVenta(), null, null, ev.idVenta(), null, ev.idUsuario());
            }
        } catch (RuntimeException e) {
            log.error("Error descontando inventario de venta {}", ev.idVenta(), e);
            throw e;
        }
    }

    public List<Map<String, Object>> stockSede(SesionUsuario u) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        return dao.listarStockSede(u.idSede());
    }

    public List<Map<String, Object>> movimientosRecientes(SesionUsuario u) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene un almacén asignado");
        }
        return dao.listarMovimientosRecientes(u.idSede(), 30);
    }

    @Transactional
    public Map<String, Object> registrarMovimientoManual(SesionUsuario u, String tipoRaw, String subtipoRaw,
                                                         Long idInsumo, BigDecimal cantidad, String documento) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene un almacén asignado");
        }
        if (tipoRaw == null || idInsumo == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Complete tipo de movimiento e insumo");
        }
        String tipo = tipoRaw.trim().toUpperCase();
        boolean ingreso = "INGRESO".equals(tipo);
        if (!ingreso && !"SALIDA".equals(tipo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de movimiento inválido");
        }
        String subtipo = subtipoRaw == null ? "" : subtipoRaw.trim().toUpperCase();
        if (!(ingreso ? SUBTIPOS_INGRESO : SUBTIPOS_SALIDA).contains(subtipo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione un subtipo válido");
        }
        if (cantidad == null || cantidad.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cantidad inválida: debe ser mayor a cero");
        }
        if (documento == null || documento.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese el documento de referencia");
        }
        if (!catalogoDao.existeInsumoActivo(idInsumo)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "El insumo no existe en el catálogo");
        }
        if (!ingreso) {
            BigDecimal actual = dao.bloquearYObtenerStock(u.idSede(), idInsumo);
            if (cantidad.compareTo(actual) > 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Stock insuficiente: solo hay " + actual.stripTrailingZeros().toPlainString() + " disponibles",
                        Map.of("stockActual", actual));
            }
        }
        BigDecimal delta = ingreso ? cantidad : cantidad.negate();
        ResultadoMov res = moverStock(u.idSede(), idInsumo, delta, tipo, subtipo,
                documento.trim(), null, null, null, null, u.idUsuario());
        auditoria.registrar(u.idUsuario(), u.idSede(), tipo, "ALMACEN", "movimiento_inventario",
                res.idMovimiento(), "insumo=" + idInsumo + ", delta=" + delta);
        return Map.of("mensaje", "Movimiento registrado correctamente", "stockResultante", res.stockActual());
    }

    @Transactional
    public Map<String, Object> registrarMerma(SesionUsuario u, Long idInsumo, BigDecimal cantidad,
                                              String motivoRaw, String comentarioRaw) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        if (idInsumo == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione el insumo");
        }
        if (cantidad == null || cantidad.signum() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La cantidad debe ser mayor a cero");
        }
        String motivo = motivoRaw == null ? "" : motivoRaw.trim().toUpperCase();
        if (!MOTIVOS_MERMA.contains(motivo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione el motivo (Caducidad, Desperdicio u Otros)");
        }
        String comentario = comentarioRaw == null ? null : comentarioRaw.trim();
        if (comentario != null && comentario.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El comentario no puede superar los 100 caracteres");
        }
        if (catalogoDao.obtenerInsumoActivo(idInsumo).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "El insumo no existe o está inactivo");
        }
        BigDecimal actual = dao.bloquearYObtenerStock(u.idSede(), idInsumo);
        if (cantidad.compareTo(actual) > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "La cantidad ingresada supera el stock actual disponible en sistema",
                    Map.of("stockActual", actual));
        }
        ResultadoMov res = moverStock(u.idSede(), idInsumo, cantidad.negate(), "MERMA", motivo,
                null, motivo, (comentario == null || comentario.isEmpty()) ? null : comentario,
                null, null, u.idUsuario());
        auditoria.registrar(u.idUsuario(), u.idSede(), "REGISTRAR_MERMA", "INVENTARIO", "movimiento_inventario",
                res.idMovimiento(), "motivo=" + motivo + ", cantidad=" + cantidad);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mensaje", "Registro de merma guardado con éxito");
        out.put("stockResultante", res.stockActual());
        return out;
    }

    public List<Map<String, Object>> mermasRecientes(SesionUsuario u) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        return dao.listarMermasRecientes(u.idSede(), 15);
    }

    public List<Map<String, Object>> listarAlertas(SesionUsuario u, String estado) {
        if (u.idSede() == null) {
            return List.of();
        }
        String est = "REVISADA".equalsIgnoreCase(estado) ? "REVISADA" : "PENDIENTE";
        return dao.listarAlertas(u.idSede(), est);
    }

    @Transactional
    public Map<String, String> revisarAlerta(SesionUsuario u, long idAlerta) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        int n = dao.marcarAlertaRevisada(idAlerta, u.idSede(), u.idUsuario());
        if (n == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Alerta no encontrada o ya revisada");
        }
        auditoria.registrar(u.idUsuario(), u.idSede(), "REVISAR_ALERTA", "ALERTAS", "alerta_stock", idAlerta, null);
        return Map.of("mensaje", "Alerta marcada como revisada");
    }

    public List<Map<String, Object>> notificacionesPendientes(SesionUsuario u) {
        if (u.idSede() == null) return List.of();
        return dao.listarNotificacionesPendientes(u.idSede(), u.rol());
    }

    public void marcarNotificacionLeida(SesionUsuario u, long idNotif) {
        if (u.idSede() != null) {
            dao.marcarNotificacionLeida(idNotif, u.idSede(), u.rol());
        }
    }

    public void notificar(int idSede, String rol, String mensaje) {
        dao.crearNotificacion(idSede, rol, mensaje);
    }

    public record ResultadoMov(BigDecimal stockActual, long idMovimiento) {}

    public ResultadoMov moverStock(int idSede, long idInsumo, BigDecimal delta, String tipo, String subtipo,
                                   String documento, String motivo, String comentario,
                                   Long idVenta, Long idPedidoAbast, Integer idUsuario) {
        dao.asegurarFilaStock(idSede, idInsumo);
        Map<String, Object> r = dao.aplicarDeltaStock(idSede, idInsumo, delta);
        BigDecimal nuevo = (BigDecimal) r.get("stock_actual");
        BigDecimal min = (BigDecimal) r.get("stock_minimo");
        BigDecimal opt = (BigDecimal) r.get("stock_optimo");
        BigDecimal costo = (BigDecimal) r.get("costo_unitario");
        boolean enAlerta = (Boolean) r.get("en_alerta");

        Long movId = dao.insertarMovimiento(idSede, idInsumo, idUsuario, tipo, subtipo, delta, nuevo,
                costo, documento, motivo, comentario, idVenta, idPedidoAbast);

        if (delta.signum() < 0 && enAlerta) {
            dao.generarAlertaCritica(idSede, idInsumo, nuevo, min, opt);
        }
        return new ResultadoMov(nuevo, movId);
    }
}
