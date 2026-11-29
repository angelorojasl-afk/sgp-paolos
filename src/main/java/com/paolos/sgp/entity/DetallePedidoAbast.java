package com.paolos.sgp.entity;

import java.math.BigDecimal;

/** Entidad de la tabla detalle_pedido_abast (DAS 8.2.2). */
public class DetallePedidoAbast {
    private Long idDetalleAbast;
    private Long idPedidoAbast;
    private Integer idInsumo;
    private BigDecimal cantidadSolicitada;
    private BigDecimal cantidadAprobada;

    public Long getIdDetalleAbast() { return idDetalleAbast; }
    public void setIdDetalleAbast(Long idDetalleAbast) { this.idDetalleAbast = idDetalleAbast; }
    public Long getIdPedidoAbast() { return idPedidoAbast; }
    public void setIdPedidoAbast(Long idPedidoAbast) { this.idPedidoAbast = idPedidoAbast; }
    public Integer getIdInsumo() { return idInsumo; }
    public void setIdInsumo(Integer idInsumo) { this.idInsumo = idInsumo; }
    public BigDecimal getCantidadSolicitada() { return cantidadSolicitada; }
    public void setCantidadSolicitada(BigDecimal cantidadSolicitada) { this.cantidadSolicitada = cantidadSolicitada; }
    public BigDecimal getCantidadAprobada() { return cantidadAprobada; }
    public void setCantidadAprobada(BigDecimal cantidadAprobada) { this.cantidadAprobada = cantidadAprobada; }
}
