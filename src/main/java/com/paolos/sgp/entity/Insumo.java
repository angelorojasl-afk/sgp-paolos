package com.paolos.sgp.entity;

import java.math.BigDecimal;

/** Entidad de la tabla insumo (DAS 8.2.2). */
public class Insumo {
    private Integer idInsumo;
    private String codigo;
    private String nombre;
    private String unidadMedida;
    private BigDecimal costoUnitario;
    private BigDecimal stockMinimoDefault;
    private BigDecimal stockOptimoDefault;
    private Boolean activo;

    public Integer getIdInsumo() { return idInsumo; }
    public void setIdInsumo(Integer idInsumo) { this.idInsumo = idInsumo; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getUnidadMedida() { return unidadMedida; }
    public void setUnidadMedida(String unidadMedida) { this.unidadMedida = unidadMedida; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public void setCostoUnitario(BigDecimal costoUnitario) { this.costoUnitario = costoUnitario; }
    public BigDecimal getStockMinimoDefault() { return stockMinimoDefault; }
    public void setStockMinimoDefault(BigDecimal stockMinimoDefault) { this.stockMinimoDefault = stockMinimoDefault; }
    public BigDecimal getStockOptimoDefault() { return stockOptimoDefault; }
    public void setStockOptimoDefault(BigDecimal stockOptimoDefault) { this.stockOptimoDefault = stockOptimoDefault; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}
