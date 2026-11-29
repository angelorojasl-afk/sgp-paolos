package com.paolos.sgp.boundary;

import com.paolos.sgp.control.AbastecimientoService;
import com.paolos.sgp.util.Sesion;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Boundary CUS-06: Pedidos de Abastecimiento Interno. */
@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {
    private final AbastecimientoService service;

    public PedidoController(AbastecimientoService service) {
        this.service = service;
    }

    public record ItemReq(Long idInsumo, BigDecimal cantidad) {}
    public record PedidoReq(List<ItemReq> items) {}
    public record RechazoReq(String motivo) {}

    @PostMapping
    public Map<String, Object> crear(@RequestBody PedidoReq req, HttpSession session) {
        List<AbastecimientoService.ItemPedidoCmd> items = req == null || req.items() == null ? null
                : req.items().stream().map(i -> i == null ? null : new AbastecimientoService.ItemPedidoCmd(i.idInsumo(), i.cantidad())).toList();
        return service.crearPedido(Sesion.requerir(session, "COCINA"), items);
    }

    @GetMapping("/mis")
    public List<Map<String, Object>> mis(HttpSession session) {
        return service.listarMisPedidos(Sesion.requerir(session, "COCINA", "ALMACEN", "SUPERVISOR"));
    }

    @GetMapping("/recibidos")
    public List<Map<String, Object>> recibidos(HttpSession session) {
        return service.listarPedidosRecibidos(Sesion.requerir(session, "ALMACEN"));
    }

    @GetMapping("/{id}")
    public Map<String, Object> detalle(@PathVariable long id, HttpSession session) {
        return service.detallePedido(Sesion.requerir(session, "COCINA", "ALMACEN", "SUPERVISOR"), id);
    }

    @PostMapping("/{id}/cancelar")
    public Map<String, String> cancelar(@PathVariable long id, HttpSession session) {
        return service.cancelarPedido(Sesion.requerir(session, "COCINA"), id);
    }

    @PostMapping("/{id}/aprobar")
    public Map<String, Object> aprobar(@PathVariable long id, HttpSession session) {
        return service.aprobarPedido(Sesion.requerir(session, "ALMACEN"), id);
    }

    @PostMapping("/{id}/rechazar")
    public Map<String, String> rechazar(@PathVariable long id, @RequestBody RechazoReq req, HttpSession session) {
        return service.rechazarPedido(Sesion.requerir(session, "ALMACEN"), id, req == null ? null : req.motivo());
    }

    @PostMapping("/{id}/recibir")
    public Map<String, String> recibir(@PathVariable long id, HttpSession session) {
        return service.recibirPedido(Sesion.requerir(session, "ALMACEN"), id);
    }
}
