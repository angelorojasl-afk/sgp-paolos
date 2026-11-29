package com.paolos.sgp.entity;

import java.math.BigDecimal;

/** Entidad de la tabla detalle_receta (DAS 8.2.2). */
public class DetalleReceta {
    private Integer idDetalleReceta;
    private Integer idReceta;
    private Integer idInsumo;
    private BigDecimal cantidadRequerida;

    public Integer getIdDetalleReceta() { return idDetalleReceta; }
    public void setIdDetalleReceta(Integer idDetalleReceta) { this.idDetalleReceta = idDetalleReceta; }
    public Integer getIdReceta() { return idReceta; }
    public void setIdReceta(Integer idReceta) { this.idReceta = idReceta; }
    public Integer getIdInsumo() { return idInsumo; }
    public void setIdInsumo(Integer idInsumo) { this.idInsumo = idInsumo; }
    public BigDecimal getCantidadRequerida() { return cantidadRequerida; }
    public void setCantidadRequerida(BigDecimal cantidadRequerida) { this.cantidadRequerida = cantidadRequerida; }
}
