package com.paolos.sgp.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Entidad de la tabla alerta_stock (DAS 8.2.2). */
public class AlertaStock {
    private Long idAlerta;
    private Integer idSede;
    private Integer idInsumo;
    private Integer idUsuarioReviso;
    private BigDecimal stockDetectado;
    private BigDecimal stockMinimo;
    private BigDecimal stockOptimoSugerido;
    private String estadoAlerta;
    private OffsetDateTime fechaGeneracion;
    private OffsetDateTime fechaRevision;

    public Long getIdAlerta() { return idAlerta; }
    public void setIdAlerta(Long idAlerta) { this.idAlerta = idAlerta; }
    public Integer getIdSede() { return idSede; }
    public void setIdSede(Integer idSede) { this.idSede = idSede; }
    public Integer getIdInsumo() { return idInsumo; }
    public void setIdInsumo(Integer idInsumo) { this.idInsumo = idInsumo; }
    public Integer getIdUsuarioReviso() { return idUsuarioReviso; }
    public void setIdUsuarioReviso(Integer idUsuarioReviso) { this.idUsuarioReviso = idUsuarioReviso; }
    public BigDecimal getStockDetectado() { return stockDetectado; }
    public void setStockDetectado(BigDecimal stockDetectado) { this.stockDetectado = stockDetectado; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public BigDecimal getStockOptimoSugerido() { return stockOptimoSugerido; }
    public void setStockOptimoSugerido(BigDecimal stockOptimoSugerido) { this.stockOptimoSugerido = stockOptimoSugerido; }
    public String getEstadoAlerta() { return estadoAlerta; }
    public void setEstadoAlerta(String estadoAlerta) { this.estadoAlerta = estadoAlerta; }
    public OffsetDateTime getFechaGeneracion() { return fechaGeneracion; }
    public void setFechaGeneracion(OffsetDateTime fechaGeneracion) { this.fechaGeneracion = fechaGeneracion; }
    public OffsetDateTime getFechaRevision() { return fechaRevision; }
    public void setFechaRevision(OffsetDateTime fechaRevision) { this.fechaRevision = fechaRevision; }
}
