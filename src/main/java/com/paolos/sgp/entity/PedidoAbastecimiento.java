package com.paolos.sgp.entity;

import java.time.OffsetDateTime;

/** Entidad de la tabla pedido_abastecimiento (DAS 8.2.2). */
public class PedidoAbastecimiento {
    private Long idPedidoAbast;
    private String numeroPedido;
    private Integer idSedeSolicitante;
    private Integer idSedePlanta;
    private Integer idUsuarioSolicita;
    private Integer idUsuarioAprueba;
    private String estadoPedido;
    private String motivoRechazo;
    private OffsetDateTime fechaSolicitud;
    private OffsetDateTime fechaRespuesta;

    public Long getIdPedidoAbast() { return idPedidoAbast; }
    public void setIdPedidoAbast(Long idPedidoAbast) { this.idPedidoAbast = idPedidoAbast; }
    public String getNumeroPedido() { return numeroPedido; }
    public void setNumeroPedido(String numeroPedido) { this.numeroPedido = numeroPedido; }
    public Integer getIdSedeSolicitante() { return idSedeSolicitante; }
    public void setIdSedeSolicitante(Integer idSedeSolicitante) { this.idSedeSolicitante = idSedeSolicitante; }
    public Integer getIdSedePlanta() { return idSedePlanta; }
    public void setIdSedePlanta(Integer idSedePlanta) { this.idSedePlanta = idSedePlanta; }
    public Integer getIdUsuarioSolicita() { return idUsuarioSolicita; }
    public void setIdUsuarioSolicita(Integer idUsuarioSolicita) { this.idUsuarioSolicita = idUsuarioSolicita; }
    public Integer getIdUsuarioAprueba() { return idUsuarioAprueba; }
    public void setIdUsuarioAprueba(Integer idUsuarioAprueba) { this.idUsuarioAprueba = idUsuarioAprueba; }
    public String getEstadoPedido() { return estadoPedido; }
    public void setEstadoPedido(String estadoPedido) { this.estadoPedido = estadoPedido; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public void setMotivoRechazo(String motivoRechazo) { this.motivoRechazo = motivoRechazo; }
    public OffsetDateTime getFechaSolicitud() { return fechaSolicitud; }
    public void setFechaSolicitud(OffsetDateTime fechaSolicitud) { this.fechaSolicitud = fechaSolicitud; }
    public OffsetDateTime getFechaRespuesta() { return fechaRespuesta; }
    public void setFechaRespuesta(OffsetDateTime fechaRespuesta) { this.fechaRespuesta = fechaRespuesta; }
}
