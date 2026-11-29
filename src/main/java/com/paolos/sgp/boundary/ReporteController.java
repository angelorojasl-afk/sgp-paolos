package com.paolos.sgp.boundary;

import com.paolos.sgp.control.ReporteService;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** Boundary CUS-09: Reportes y exportación Excel (.xlsx) / PDF. */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {
    private final ReporteService service;

    public ReporteController(ReporteService service) {
        this.service = service;
    }

    @GetMapping("/ventas")
    public Map<String, Object> ventas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                      @RequestParam(required = false) Long idSede,
                                      @RequestParam(required = false) Long idProducto,
                                      @RequestParam(required = false) String metodo,
                                      HttpSession session) {
        return service.ventas(Sesion.requerir(session, "GERENTE", "CONTABLE"), desde, hasta, idSede, idProducto, metodo);
    }

    @GetMapping("/rentabilidad")
    public Map<String, Object> rentabilidad(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                            @RequestParam(required = false) Long idSede,
                                            @RequestParam(required = false) Long idProducto,
                                            @RequestParam(defaultValue = "40") BigDecimal margenMinimo,
                                            HttpSession session) {
        return service.rentabilidad(Sesion.requerir(session, "GERENTE", "CONTABLE"), desde, hasta, idSede, idProducto, margenMinimo);
    }

    @GetMapping("/inventario")
    public Map<String, Object> inventario(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                          @RequestParam(required = false) Long idSede,
                                          @RequestParam(required = false) Long idInsumo,
                                          HttpSession session) {
        return service.inventario(Sesion.requerir(session, "GERENTE", "ALMACEN", "SUPERVISOR", "CONTABLE"),
                desde, hasta, idSede, idInsumo);
    }

    @GetMapping("/mermas")
    public Map<String, Object> mermas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                      @RequestParam(required = false) Long idSede,
                                      @RequestParam(required = false) Long idInsumo,
                                      @RequestParam(required = false) String motivo,
                                      HttpSession session) {
        return service.mermas(Sesion.requerir(session, "GERENTE", "ALMACEN", "SUPERVISOR", "CONTABLE"),
                desde, hasta, idSede, idInsumo, motivo);
    }

    @GetMapping("/{tipo}/export")
    public ResponseEntity<byte[]> exportar(@PathVariable String tipo,
                                           @RequestParam(defaultValue = "xlsx") String formato,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                           @RequestParam(required = false) Long idSede,
                                           @RequestParam(required = false) Long idProducto,
                                           @RequestParam(required = false) Long idInsumo,
                                           @RequestParam(required = false) String metodo,
                                           @RequestParam(required = false) String motivo,
                                           HttpSession session) {
        SesionUsuario u;
        Map<String, Object> data;
        switch (tipo) {
            case "ventas" -> {
                u = Sesion.requerir(session, "GERENTE", "CONTABLE");
                data = service.ventas(u, desde, hasta, idSede, idProducto, metodo);
            }
            case "rentabilidad" -> {
                u = Sesion.requerir(session, "GERENTE", "CONTABLE");
                data = service.rentabilidad(u, desde, hasta, idSede, idProducto, new BigDecimal("40"));
            }
            case "inventario" -> {
                u = Sesion.requerir(session, "GERENTE", "ALMACEN", "SUPERVISOR", "CONTABLE");
                data = service.inventario(u, desde, hasta, idSede, idInsumo);
            }
            case "mermas" -> {
                u = Sesion.requerir(session, "GERENTE", "ALMACEN", "SUPERVISOR", "CONTABLE");
                data = service.mermas(u, desde, hasta, idSede, idInsumo, motivo);
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de reporte inválido");
        }
        boolean pdf = "pdf".equalsIgnoreCase(formato);
        byte[] bytes = service.exportar(tipo, formato, data);
        String ext = pdf ? "pdf" : "xlsx";
        MediaType mt = pdf ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=reporte_" + tipo + "." + ext)
                .contentType(mt)
                .body(bytes);
    }
}
