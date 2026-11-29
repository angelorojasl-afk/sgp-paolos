package com.paolos.sgp.control;

import com.paolos.sgp.dao.AuditoriaDao;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Control de auditoría inmutable (DAS 5.1 y 9.2). */
@Service
public class AuditoriaService {
    private final AuditoriaDao dao;

    public AuditoriaService(AuditoriaDao dao) {
        this.dao = dao;
    }

    public void registrar(Integer idUsuario, Integer idSede, String accion, String modulo,
                          String entidad, Object idRegistro, String detalle) {
        dao.registrarLog(idUsuario, idSede, accion, modulo, entidad, idRegistro, detalle);
    }

    public void registrarReporte(int idUsuario, String tipo, String filtros) {
        dao.registrarReporte(idUsuario, tipo, filtros);
    }

    public List<Map<String, Object>> listarRecientes() {
        return dao.listarRecientes(100);
    }
}
