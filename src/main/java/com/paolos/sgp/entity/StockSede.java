package com.paolos.sgp.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Entidad de la tabla stock_sede (DAS 8.2.2). */
public class StockSede {
    private Integer idStockSede;
    private Integer idSede;
    private Integer idInsumo;
    private BigDecimal stockActual;
    private BigDecimal stockMinimo;
    private BigDecimal stockOptimo;
    private OffsetDateTime fechaActualizacion;

    public Integer getIdStockSede() { return idStockSede; }
    public void setIdStockSede(Integer idStockSede) { this.idStockSede = idStockSede; }
    public Integer getIdSede() { return idSede; }
    public void setIdSede(Integer idSede) { this.idSede = idSede; }
    public Integer getIdInsumo() { return idInsumo; }
    public void setIdInsumo(Integer idInsumo) { this.idInsumo = idInsumo; }
    public BigDecimal getStockActual() { return stockActual; }
    public void setStockActual(BigDecimal stockActual) { this.stockActual = stockActual; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public BigDecimal getStockOptimo() { return stockOptimo; }
    public void setStockOptimo(BigDecimal stockOptimo) { this.stockOptimo = stockOptimo; }
    public OffsetDateTime getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(OffsetDateTime fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }
}
