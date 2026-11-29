package com.paolos.sgp.control;

import com.paolos.sgp.dao.CajaVentaDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Control de apertura y cuadre/cierre de caja (CUS-02). */
@Service
public class CuadreCajaService {
    private final CajaVentaDao dao;
    private final AuditoriaService auditoria;

    public CuadreCajaService(CajaVentaDao dao, AuditoriaService auditoria) {
        this.dao = dao;
        this.auditoria = auditoria;
    }

    public Map<String, Object> estado(SesionUsuario u) {
        List<Map<String, Object>> t = dao.obtenerTurnoActivo(u.idUsuario());
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("abierto", !t.isEmpty());
        if (!t.isEmpty()) {
            Map<String, Object> turno = new LinkedHashMap<>(t.get(0));
            turno.put("en_cuadre", "EN_CUADRE".equals(turno.get("estado_turno")));
            r.put("turno", turno);
        }
        return r;
    }

    @Transactional
    public Map<String, Object> abrirCaja(SesionUsuario u, BigDecimal montoInicial) {
        if (u.idSede() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Su usuario no tiene una sede asignada");
        }
        BigDecimal monto = montoInicial == null ? BigDecimal.ZERO : montoInicial;
        if (monto.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El monto inicial no puede ser negativo");
        }
        try {
            Long idTurno = dao.abrirTurno(u.idSede(), u.idUsuario(), monto);
            auditoria.registrar(u.idUsuario(), u.idSede(), "ABRIR_CAJA", "CAJA", "turno_caja",
                    idTurno, "monto_inicial=" + monto);
            return Map.of("idTurno", idTurno, "mensaje", "Caja aperturada correctamente");
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Ya tiene una caja aperturada");
        }
    }

    @Transactional
    public Map<String, Object> iniciarCuadre(SesionUsuario u) {
        List<Map<String, Object>> t = dao.obtenerTurnoActivo(u.idUsuario());
        if (t.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "No hay un turno operativo activo. Aperture la caja primero");
        }
        long idTurno = ((Number) t.get(0).get("id_turno")).longValue();
        dao.cambiarEstadoTurno(idTurno, "EN_CUADRE");
        return resumenTurno(idTurno, (BigDecimal) t.get(0).get("monto_inicial"));
    }

    @Transactional
    public Map<String, String> cancelarCuadre(SesionUsuario u) {
        dao.cancelarCuadreUsuario(u.idUsuario());
        return Map.of("mensaje", "Cuadre cancelado. Puede continuar vendiendo");
    }

    @Transactional
    public Map<String, Object> confirmarCuadre(SesionUsuario u, BigDecimal efectivoContado,
                                               String justificacion, HttpSession session) {
        List<Map<String, Object>> t = dao.bloquearTurnoActivo(u.idUsuario());
        if (t.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "No tiene una caja aperturada");
        }
        long idTurno = ((Number) t.get(0).get("id_turno")).longValue();
        if (efectivoContado == null || efectivoContado.signum() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese el efectivo contado (monto válido)");
        }
        Map<String, Object> r = resumenTurno(idTurno, (BigDecimal) t.get(0).get("monto_inicial"));
        BigDecimal efEsp = (BigDecimal) r.get("esperadoEfectivo");
        BigDecimal taEsp = (BigDecimal) r.get("esperadoTarjeta");
        BigDecimal biEsp = (BigDecimal) r.get("esperadoBilletera");
        BigDecimal diferencia = efectivoContado.subtract(efEsp);
        String just = justificacion == null ? "" : justificacion.trim();

        if (diferencia.signum() != 0 && just.isEmpty()) {
            Map<String, Object> datos = new LinkedHashMap<>();
            datos.put("requiereJustificacion", true);
            datos.put("descuadre", diferencia.abs());
            datos.put("tipoDescuadre", diferencia.signum() < 0 ? "FALTANTE" : "SOBRANTE");
            datos.put("esperadoEfectivo", efEsp);
            throw new ApiException(HttpStatus.CONFLICT,
                    "Descuadre detectado de S/ " + diferencia.abs().toPlainString()
                            + (diferencia.signum() < 0 ? " (faltante)" : " (sobrante)")
                            + ". Registre una justificación", datos);
        }
        if (just.length() > 300) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La justificación no puede superar 300 caracteres");
        }

        dao.cerrarTurnoConArqueo(idTurno, efEsp, taEsp, biEsp, efectivoContado, diferencia,
                just.isEmpty() ? null : just);
        auditoria.registrar(u.idUsuario(), u.idSede(), "CUADRE_CAJA", "CAJA", "turno_caja",
                idTurno, "esperado=" + efEsp + ", contado=" + efectivoContado + ", dif=" + diferencia);

        Map<String, Object> arqueo = dao.obtenerResumenArqueoCerrado(idTurno);
        session.invalidate();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("estadoTurno", "Cerrado con éxito");
        out.put("arqueo", arqueo);
        return out;
    }

    private Map<String, Object> resumenTurno(long idTurno, BigDecimal fondo) {
        BigDecimal ef = BigDecimal.ZERO, ta = BigDecimal.ZERO, bi = BigDecimal.ZERO;
        long n = 0;
        for (Map<String, Object> f : dao.totalesPagoTurno(idTurno)) {
            BigDecimal tot = (BigDecimal) f.get("total");
            n += ((Number) f.get("n")).longValue();
            switch ((String) f.get("metodo_pago")) {
                case "EFECTIVO" -> ef = tot;
                case "TARJETA" -> ta = tot;
                default -> bi = tot;
            }
        }
        Map<String, Object> val = dao.validarPagosElectronicosTurno(idTurno);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("fondoInicial", fondo);
        r.put("ventasEfectivo", ef);
        r.put("esperadoEfectivo", fondo.add(ef));
        r.put("esperadoTarjeta", ta);
        r.put("esperadoBilletera", bi);
        r.put("numeroVentas", n);
        r.put("totalIngresos", ef.add(ta).add(bi));
        r.put("pagosElectronicos", val.get("total_electronicas"));
        r.put("pagosSinCodigoAutorizacion", val.get("sin_codigo"));
        return r;
    }
}
