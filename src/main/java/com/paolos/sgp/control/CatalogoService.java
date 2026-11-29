package com.paolos.sgp.control;

import com.paolos.sgp.dao.CatalogoDao;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Control de catálogos de apoyo para formularios y filtros. */
@Service
public class CatalogoService {
    private final CatalogoDao dao;

    public CatalogoService(CatalogoDao dao) {
        this.dao = dao;
    }

    public List<Map<String, Object>> sedes() { return dao.listarSedes(); }
    public List<Map<String, Object>> roles() { return dao.listarRoles(); }
    public List<Map<String, Object>> categorias() { return dao.listarCategorias(); }
    public List<Map<String, Object>> productos() { return dao.listarProductosBasico(); }
}
