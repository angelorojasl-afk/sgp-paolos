package com.paolos.sgp.entity;

import java.math.BigDecimal;

/** Entidad de la tabla detalle_venta (DAS 8.2.2). */
public class DetalleVenta {
    private Long idDetalleVenta;
    private Long idVenta;
    private Integer idProducto;
    private Integer cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal costoUnitarioSnapshot;
    private BigDecimal subtotalLinea;

    public Long getIdDetalleVenta() { return idDetalleVenta; }
    public void setIdDetalleVenta(Long idDetalleVenta) { this.idDetalleVenta = idDetalleVenta; }
    public Long getIdVenta() { return idVenta; }
    public void setIdVenta(Long idVenta) { this.idVenta = idVenta; }
    public Integer getIdProducto() { return idProducto; }
    public void setIdProducto(Integer idProducto) { this.idProducto = idProducto; }
    public Integer getCantidad() { return cantidad; }
    public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }
    public BigDecimal getCostoUnitarioSnapshot() { return costoUnitarioSnapshot; }
    public void setCostoUnitarioSnapshot(BigDecimal costoUnitarioSnapshot) { this.costoUnitarioSnapshot = costoUnitarioSnapshot; }
    public BigDecimal getSubtotalLinea() { return subtotalLinea; }
    public void setSubtotalLinea(BigDecimal subtotalLinea) { this.subtotalLinea = subtotalLinea; }
}
