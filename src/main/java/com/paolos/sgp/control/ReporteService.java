package com.paolos.sgp.control;

import com.paolos.sgp.dao.ReporteDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.ExportUtil;
import com.paolos.sgp.util.SesionUsuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** Control de reportes de ventas, rentabilidad, inventario y mermas (CUS-09). */
@Service
public class ReporteService {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final ReporteDao dao;
    private final AuditoriaService auditoria;

    public ReporteService(ReporteDao dao, AuditoriaService auditoria) {
        this.dao = dao;
        this.auditoria = auditoria;
    }

    public Map<String, Object> ventas(SesionUsuario u, LocalDate desde, LocalDate hasta,
                                      Long idSede, Long idProducto, String metodo) {
        LocalDate h = hasta == null ? LocalDate.now(LIMA) : hasta;
        LocalDate d = desde == null ? h.minusDays(29) : desde;
        validarRango(d, h);
        Long sede = restringirSedeSiAplica(u, idSede);

        Map<String, Object> ind = dao.indicadoresVentas(d, h, sede, idProducto, metodo);
        BigDecimal total = (BigDecimal) ind.get("total");
        long num = ((Number) ind.get("num")).longValue();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("desde", d.toString());
        out.put("hasta", h.toString());
        out.put("sinDatos", num == 0);
        Map<String, Object> indic = new LinkedHashMap<>();
        indic.put("totalVentas", total);
        indic.put("numeroTransacciones", num);
        indic.put("ticketPromedio", num == 0 ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(num), 2, RoundingMode.HALF_UP));
        out.put("indicadores", indic);
        if (num > 0) {
            out.put("porDia", dao.ventasPorDia(d, h, sede, idProducto, metodo));
            out.put("porProducto", dao.ventasPorProducto(d, h, sede, idProducto, metodo));
            out.put("filas", dao.filasVentas(d, h, sede, idProducto, metodo));
        } else {
            out.put("filas", List.of());
        }
        registrarConsulta(u, "VENTAS", "desde=" + d + ", hasta=" + h + ", sede=" + sede);
        return out;
    }

    public Map<String, Object> rentabilidad(SesionUsuario u, LocalDate desde, LocalDate hasta,
                                            Long idSede, Long idProducto, BigDecimal margenMinimo) {
        LocalDate h = hasta == null ? LocalDate.now(LIMA) : hasta;
        LocalDate d = desde == null ? h.minusDays(29) : desde;
        validarRango(d, h);
        Long sede = restringirSedeSiAplica(u, idSede);

        List<Map<String, Object>> filas = dao.filasRentabilidad(d, h, sede, idProducto);
        BigDecimal ti = BigDecimal.ZERO, tc = BigDecimal.ZERO;
        for (Map<String, Object> f : filas) {
            BigDecimal ing = (BigDecimal) f.get("ingresos");
            BigDecimal cos = ((BigDecimal) f.get("costos")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal gan = ing.subtract(cos);
            BigDecimal margen = ing.signum() == 0 ? BigDecimal.ZERO
                    : gan.multiply(BigDecimal.valueOf(100)).divide(ing, 2, RoundingMode.HALF_UP);
            f.put("costos", cos);
            f.put("ganancia", gan);
            f.put("margen", margen);
            f.put("bajoMargen", margen.compareTo(margenMinimo) < 0);
            ti = ti.add(ing);
            tc = tc.add(cos);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("desde", d.toString());
        out.put("hasta", h.toString());
        out.put("sinDatos", filas.isEmpty());
        out.put("margenMinimo", margenMinimo);
        out.put("totales", Map.of(
                "ingresos", ti, "costos", tc, "ganancia", ti.subtract(tc),
                "margen", ti.signum() == 0 ? BigDecimal.ZERO
                        : ti.subtract(tc).multiply(BigDecimal.valueOf(100)).divide(ti, 2, RoundingMode.HALF_UP)));
        out.put("filas", filas);
        registrarConsulta(u, "RENTABILIDAD", "desde=" + d + ", hasta=" + h + ", sede=" + sede);
        return out;
    }

    public Map<String, Object> inventario(SesionUsuario u, LocalDate desde, LocalDate hasta,
                                          Long idSede, Long idInsumo) {
        LocalDate h = hasta == null ? LocalDate.now(LIMA) : hasta;
        LocalDate d = desde == null ? h.minusDays(29) : desde;
        validarRango(d, h);
        Long sede = restringirSedeSiAplica(u, idSede);

        List<Map<String, Object>> filas = dao.filasInventario(d, h, sede, idInsumo);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("desde", d.toString());
        out.put("hasta", h.toString());
        out.put("sinDatos", filas.isEmpty());
        out.put("filas", filas);
        registrarConsulta(u, "INVENTARIO", "desde=" + d + ", hasta=" + h + ", sede=" + sede);
        return out;
    }

    public Map<String, Object> mermas(SesionUsuario u, LocalDate desde, LocalDate hasta,
                                      Long idSede, Long idInsumo, String motivo) {
        LocalDate h = hasta == null ? LocalDate.now(LIMA) : hasta;
        LocalDate d = desde == null ? h.minusDays(29) : desde;
        validarRango(d, h);
        Long sede = restringirSedeSiAplica(u, idSede);

        List<Map<String, Object>> filas = dao.filasMermas(d, h, sede, idInsumo, motivo);
        BigDecimal costo = BigDecimal.ZERO;
        Map<String, BigDecimal> porMotivo = new LinkedHashMap<>();
        for (Map<String, Object> f : filas) {
            BigDecimal c = (BigDecimal) f.get("costo_total");
            costo = costo.add(c);
            porMotivo.merge((String) f.get("motivo"), c, BigDecimal::add);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("desde", d.toString());
        out.put("hasta", h.toString());
        out.put("sinDatos", filas.isEmpty());
        out.put("costoTotal", costo.setScale(2, RoundingMode.HALF_UP));
        out.put("costoPorMotivo", porMotivo);
        out.put("filas", filas);
        registrarConsulta(u, "MERMAS", "desde=" + d + ", hasta=" + h + ", sede=" + sede);
        return out;
    }

    @SuppressWarnings("unchecked")
    public byte[] exportar(String tipo, String formato, Map<String, Object> reporte) {
        List<Map<String, Object>> filasMap = (List<Map<String, Object>>) reporte.getOrDefault("filas", List.of());
        List<String> keys;
        List<String> headers;
        String titulo;
        switch (tipo) {
            case "ventas" -> {
                titulo = "Reporte de Ventas";
                keys = List.of("fecha", "sede", "comprobante", "tipo_venta", "metodo_pago", "producto", "cantidad", "subtotal");
                headers = List.of("Fecha", "Sede", "Comprobante", "Tipo Venta", "Pago", "Producto", "Cant.", "Subtotal");
            }
            case "rentabilidad" -> {
                titulo = "Reporte de Rentabilidad";
                keys = List.of("producto", "sede", "unidades", "ingresos", "costos", "ganancia", "margen");
                headers = List.of("Producto", "Sede", "Unidades", "Ingresos", "Costos", "Ganancia", "Margen %");
            }
            case "inventario" -> {
                titulo = "Reporte de Inventario";
                keys = List.of("sede", "insumo", "unidad", "stock_actual", "stock_critico", "ingresos", "salidas");
                headers = List.of("Sede", "Insumo", "Unidad", "Stock Actual", "Stock Min.", "Ingresos", "Salidas");
            }
            default -> {
                titulo = "Reporte de Mermas";
                keys = List.of("fecha", "sede", "insumo", "cantidad", "motivo", "comentario", "costo_total", "usuario");
                headers = List.of("Fecha", "Sede", "Insumo", "Cantidad", "Motivo", "Comentario", "Costo", "Usuario");
            }
        }
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> m : filasMap) {
            List<String> row = new ArrayList<>();
            for (String k : keys) {
                Object v = m.get(k);
                row.add(v == null ? "" : String.valueOf(v));
            }
            rows.add(row);
        }
        if ("pdf".equalsIgnoreCase(formato)) {
            return ExportUtil.aPdf(titulo, "Periodo: " + reporte.get("desde") + " al " + reporte.get("hasta"), headers, rows);
        }
        return ExportUtil.aExcelXlsx(titulo, headers, rows);
    }

    private Long restringirSedeSiAplica(SesionUsuario u, Long idSede) {
        if ("ALMACEN".equals(u.rol()) || "SUPERVISOR".equals(u.rol())) {
            if (u.idSede() == null) {
                throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
            }
            return Long.valueOf(u.idSede());
        }
        return idSede;
    }

    private void validarRango(LocalDate d, LocalDate h) {
        if (d.isAfter(h)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La fecha inicial no puede ser posterior a la final");
        }
    }

    private void registrarConsulta(SesionUsuario u, String tipo, String filtros) {
        auditoria.registrarReporte(u.idUsuario(), tipo, filtros);
        auditoria.registrar(u.idUsuario(), u.idSede(), "GENERAR_REPORTE", "REPORTES", "reporte_log", tipo, filtros);
    }
}
