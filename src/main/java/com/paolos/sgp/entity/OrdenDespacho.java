package com.paolos.sgp.entity;

import java.time.OffsetDateTime;

/** Entidad de la tabla orden_despacho (DAS 8.2.2). */
public class OrdenDespacho {
    private Long idDespacho;
    private Long idPedidoAbast;
    private String numeroDespacho;
    private String estadoDespacho;
    private OffsetDateTime fechaEmision;

    public Long getIdDespacho() { return idDespacho; }
    public void setIdDespacho(Long idDespacho) { this.idDespacho = idDespacho; }
    public Long getIdPedidoAbast() { return idPedidoAbast; }
    public void setIdPedidoAbast(Long idPedidoAbast) { this.idPedidoAbast = idPedidoAbast; }
    public String getNumeroDespacho() { return numeroDespacho; }
    public void setNumeroDespacho(String numeroDespacho) { this.numeroDespacho = numeroDespacho; }
    public String getEstadoDespacho() { return estadoDespacho; }
    public void setEstadoDespacho(String estadoDespacho) { this.estadoDespacho = estadoDespacho; }
    public OffsetDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(OffsetDateTime fechaEmision) { this.fechaEmision = fechaEmision; }
}
