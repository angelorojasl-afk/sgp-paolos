package com.paolos.sgp.control;

import com.paolos.sgp.dao.CajaVentaDao;
import com.paolos.sgp.dao.CatalogoDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.SesionUsuario;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;

/** Control de Punto de Venta (CUS-01) y cálculo tributario IGV + modo degradado. */
@Service
public class VentaService {
    private static final Set<String> METODOS = Set.of("EFECTIVO", "TARJETA", "BILLETERA_DIGITAL");
    private static final Set<String> TIPOS_VENTA = Set.of("MOSTRADOR", "DELIVERY", "TAKE_AWAY");
    private static final BigDecimal FACTOR_IGV = new BigDecimal("1.18");

    private final CajaVentaDao cajaVentaDao;
    private final CatalogoDao catalogoDao;
    private final PagoGateway pagos;
    private final AuditoriaService auditoria;
    private final ApplicationEventPublisher eventos;

    public VentaService(CajaVentaDao cajaVentaDao, CatalogoDao catalogoDao, PagoGateway pagos,
                        AuditoriaService auditoria, ApplicationEventPublisher eventos) {
        this.cajaVentaDao = cajaVentaDao;
        this.catalogoDao = catalogoDao;
        this.pagos = pagos;
        this.auditoria = auditoria;
        this.eventos = eventos;
    }

    public record ItemVenta(Long idProducto, Integer cantidad) {}
    public record RegistroVentaCmd(List<ItemVenta> items, String metodoPago, BigDecimal montoRecibido,
                                   String tipoComprobante, String tipoVenta,
                                   String clienteDoc, String clienteNombre, Boolean simularRechazo) {}

    public Map<String, Object> obtenerCatalogoPos(SesionUsuario u) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("modoDegradado", pagos.isModoDegradado());
        r.put("productos", catalogoDao.listarProductosPos());
        if (u.idSede() != null) {
            r.put("pendientesSincronizar", cajaVentaDao.ventasPendientesSincronizar(u.idSede()).size());
        }
        return r;
    }

    @Transactional
    public Map<String, Object> registrarVenta(SesionUsuario u, RegistroVentaCmd cmd) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        List<Map<String, Object>> turnos = cajaVentaDao.obtenerTurnoActivo(u.idUsuario());
        if (turnos.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Debe aperturar la caja antes de registrar ventas");
        }
        if ("EN_CUADRE".equals(turnos.get(0).get("estado_turno"))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "La caja está en proceso de cuadre: no se pueden abrir nuevas órdenes");
        }
        long idTurno = ((Number) turnos.get(0).get("id_turno")).longValue();

        if (cmd == null || cmd.items() == null || cmd.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El pedido no tiene productos");
        }
        String metodo = cmd.metodoPago() == null ? "" : cmd.metodoPago().trim().toUpperCase();
        if (!METODOS.contains(metodo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione un método de pago válido");
        }
        String tipoComprobante = (cmd.tipoComprobante() == null || cmd.tipoComprobante().isBlank())
                ? "BOLETA" : cmd.tipoComprobante().trim().toUpperCase();
        if (!"BOLETA".equals(tipoComprobante) && !"FACTURA".equals(tipoComprobante)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de comprobante inválido");
        }
        String tipoVenta = (cmd.tipoVenta() == null || cmd.tipoVenta().isBlank())
                ? "MOSTRADOR" : cmd.tipoVenta().trim().toUpperCase();
        if (!TIPOS_VENTA.contains(tipoVenta)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de venta inválido");
        }
        String doc = cmd.clienteDoc() == null ? null : cmd.clienteDoc().trim();
        String cliente = cmd.clienteNombre() == null ? null : cmd.clienteNombre().trim();
        if ("FACTURA".equals(tipoComprobante)
                && (doc == null || !doc.matches("\\d{11}") || cliente == null || cliente.isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Para factura ingrese RUC (11 dígitos) y razón social");
        }

        BigDecimal total = BigDecimal.ZERO;
        List<Map<String, Object>> detalle = new ArrayList<>();
        for (ItemVenta it : cmd.items()) {
            if (it == null || it.idProducto() == null || it.cantidad() == null
                    || it.cantidad() < 1 || it.cantidad() > 99) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Cantidad inválida (use de 1 a 99)");
            }
            List<Map<String, Object>> prod = catalogoDao.buscarProductoActivoConReceta(it.idProducto());
            if (prod.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "Un producto del pedido ya no está disponible");
            }
            BigDecimal precio = (BigDecimal) prod.get(0).get("precio_venta");
            BigDecimal subtotalLinea = precio.multiply(BigDecimal.valueOf(it.cantidad()));
            total = total.add(subtotalLinea);

            Map<String, Object> linea = new LinkedHashMap<>();
            linea.put("idProducto", it.idProducto());
            linea.put("nombre", prod.get(0).get("nombre"));
            linea.put("cantidad", it.cantidad());
            linea.put("precioUnitario", precio);
            linea.put("costoSnapshot", prod.get(0).get("costo_total_produccion"));
            linea.put("subtotalLinea", subtotalLinea);
            detalle.add(linea);
        }

        BigDecimal recibido = null;
        BigDecimal vuelto = BigDecimal.ZERO;
        String codigoAut = null;
        if ("EFECTIVO".equals(metodo)) {
            recibido = cmd.montoRecibido();
            if (recibido == null || recibido.compareTo(total) < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "El monto recibido es menor al total a cobrar");
            }
            vuelto = recibido.subtract(total);
        } else {
            PagoGateway.Resultado res = pagos.cobrar(metodo, total, Boolean.TRUE.equals(cmd.simularRechazo()));
            if (!res.aprobado()) {
                throw new ApiException(HttpStatus.PAYMENT_REQUIRED,
                        "Transacción Rechazada: " + res.mensaje() + ". Seleccione otro método de pago",
                        Map.of("rechazado", true));
            }
            codigoAut = res.codigoAutorizacion();
        }

        BigDecimal subtotalGravado = total.divide(FACTOR_IGV, 2, RoundingMode.HALF_UP);
        BigDecimal igv = total.subtract(subtotalGravado);
        String serieCorrelativo = cajaVentaDao.siguienteSerieCorrelativo(tipoComprobante);
        boolean sincronizado = !pagos.isModoDegradado();

        Long idVenta = cajaVentaDao.insertarVenta(idTurno, u.idSede(), u.idUsuario(), tipoComprobante,
                serieCorrelativo, tipoVenta, subtotalGravado, igv, total, sincronizado,
                "FACTURA".equals(tipoComprobante) ? doc : null,
                "FACTURA".equals(tipoComprobante) ? cliente : null);

        for (Map<String, Object> l : detalle) {
            cajaVentaDao.insertarDetalleVenta(idVenta, (Long) l.get("idProducto"), (Integer) l.get("cantidad"),
                    (BigDecimal) l.get("precioUnitario"), (BigDecimal) l.get("costoSnapshot"),
                    (BigDecimal) l.get("subtotalLinea"));
        }
        cajaVentaDao.insertarPagoVenta(idVenta, metodo, recibido, total, vuelto, codigoAut, "APROBADO");

        auditoria.registrar(u.idUsuario(), u.idSede(), "REGISTRAR_VENTA", "POS", "venta", idVenta,
                serieCorrelativo + " total=" + total + " metodo=" + metodo);
        eventos.publishEvent(new VentaConfirmadaEvent(idVenta, u.idSede(), u.idUsuario()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mensaje", "Venta registrada con éxito");
        out.put("idVenta", idVenta);
        out.put("fecha", OffsetDateTime.now());
        out.put("sede", u.sedeNombre());
        out.put("cajero", u.nombresCompletos());
        out.put("tipoVenta", tipoVenta);
        out.put("comprobante", Map.of("tipo", tipoComprobante, "numero", serieCorrelativo,
                "estado", sincronizado ? "EMITIDO" : "ENCOLADO"));
        out.put("subtotal", subtotalGravado);
        out.put("igv", igv);
        out.put("total", total);
        out.put("metodoPago", metodo);
        out.put("montoRecibido", recibido);
        out.put("vuelto", vuelto);
        out.put("detalle", detalle);
        return out;
    }

    @Transactional
    public Map<String, Object> sincronizarPendientes(SesionUsuario u) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        if (pagos.isModoDegradado()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "El sistema sigue en modo degradado");
        }
        int n = cajaVentaDao.marcarVentasSincronizadas(u.idSede());
        if (n > 0) {
            auditoria.registrar(u.idUsuario(), u.idSede(), "SINCRONIZAR_VENTAS", "POS", "venta", null, "cantidad=" + n);
        }
        return Map.of("sincronizadas", n, "mensaje", n > 0 ? "Comprobantes sincronizados: " + n : "Sin comprobantes pendientes");
    }
}
