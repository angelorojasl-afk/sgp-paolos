package com.paolos.sgp.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Entidad de la tabla receta (DAS 8.2.2). */
public class Receta {
    private Integer idReceta;
    private Integer idProducto;
    private Integer version;
    private BigDecimal costoTotalProduccion;
    private Boolean activa;
    private OffsetDateTime fechaCreacion;

    public Integer getIdReceta() { return idReceta; }
    public void setIdReceta(Integer idReceta) { this.idReceta = idReceta; }
    public Integer getIdProducto() { return idProducto; }
    public void setIdProducto(Integer idProducto) { this.idProducto = idProducto; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public BigDecimal getCostoTotalProduccion() { return costoTotalProduccion; }
    public void setCostoTotalProduccion(BigDecimal costoTotalProduccion) { this.costoTotalProduccion = costoTotalProduccion; }
    public Boolean getActiva() { return activa; }
    public void setActiva(Boolean activa) { this.activa = activa; }
    public OffsetDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(OffsetDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
}
