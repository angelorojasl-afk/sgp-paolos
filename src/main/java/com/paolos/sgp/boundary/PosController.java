package com.paolos.sgp.boundary;

import com.paolos.sgp.control.VentaService;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary CUS-01: Punto de Venta (POS). */
@RestController
@RequestMapping("/api/pos")
public class PosController {
    private final VentaService service;

    public PosController(VentaService service) {
        this.service = service;
    }

    public record ItemReq(Long idProducto, Integer cantidad) {}
    public record VentaReq(List<ItemReq> items, String metodoPago, BigDecimal montoRecibido,
                           String tipoComprobante, String tipoVenta,
                           String clienteDoc, String clienteNombre, Boolean simularRechazo) {}

    @GetMapping("/catalogo")
    public Map<String, Object> catalogo(HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "CAJERO");
        return service.obtenerCatalogoPos(u);
    }

    @PostMapping("/ventas")
    public Map<String, Object> registrar(@RequestBody VentaReq req, HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "CAJERO");
        List<VentaService.ItemVenta> items = req == null || req.items() == null ? null
                : req.items().stream().map(i -> i == null ? null : new VentaService.ItemVenta(i.idProducto(), i.cantidad())).toList();
        return service.registrarVenta(u, new VentaService.RegistroVentaCmd(
                items,
                req == null ? null : req.metodoPago(),
                req == null ? null : req.montoRecibido(),
                req == null ? null : req.tipoComprobante(),
                req == null ? null : req.tipoVenta(),
                req == null ? null : req.clienteDoc(),
                req == null ? null : req.clienteNombre(),
                req == null ? null : req.simularRechazo()));
    }

    @PostMapping("/sincronizar")
    public Map<String, Object> sincronizar(HttpSession session) {
        SesionUsuario u = Sesion.requerir(session, "CAJERO", "SUPERVISOR");
        return service.sincronizarPendientes(u);
    }
}
