package com.paolos.sgp.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Entidad de la tabla turno_caja (DAS 8.2.2). */
public class TurnoCaja {
    private Long idTurno;
    private Integer idSede;
    private Integer idUsuarioApertura;
    private Integer idUsuarioSupervisor;
    private BigDecimal montoInicial;
    private BigDecimal efectivoEsperado;
    private BigDecimal tarjetaEsperado;
    private BigDecimal billeteraEsperado;
    private BigDecimal efectivoContado;
    private BigDecimal diferencia;
    private String justificacionDescuadre;
    private String estadoTurno;
    private OffsetDateTime fechaApertura;
    private OffsetDateTime fechaCierre;

    public Long getIdTurno() { return idTurno; }
    public void setIdTurno(Long idTurno) { this.idTurno = idTurno; }
    public Integer getIdSede() { return idSede; }
    public void setIdSede(Integer idSede) { this.idSede = idSede; }
    public Integer getIdUsuarioApertura() { return idUsuarioApertura; }
    public void setIdUsuarioApertura(Integer idUsuarioApertura) { this.idUsuarioApertura = idUsuarioApertura; }
    public Integer getIdUsuarioSupervisor() { return idUsuarioSupervisor; }
    public void setIdUsuarioSupervisor(Integer idUsuarioSupervisor) { this.idUsuarioSupervisor = idUsuarioSupervisor; }
    public BigDecimal getMontoInicial() { return montoInicial; }
    public void setMontoInicial(BigDecimal montoInicial) { this.montoInicial = montoInicial; }
    public BigDecimal getEfectivoEsperado() { return efectivoEsperado; }
    public void setEfectivoEsperado(BigDecimal efectivoEsperado) { this.efectivoEsperado = efectivoEsperado; }
    public BigDecimal getTarjetaEsperado() { return tarjetaEsperado; }
    public void setTarjetaEsperado(BigDecimal tarjetaEsperado) { this.tarjetaEsperado = tarjetaEsperado; }
    public BigDecimal getBilleteraEsperado() { return billeteraEsperado; }
    public void setBilleteraEsperado(BigDecimal billeteraEsperado) { this.billeteraEsperado = billeteraEsperado; }
    public BigDecimal getEfectivoContado() { return efectivoContado; }
    public void setEfectivoContado(BigDecimal efectivoContado) { this.efectivoContado = efectivoContado; }
    public BigDecimal getDiferencia() { return diferencia; }
    public void setDiferencia(BigDecimal diferencia) { this.diferencia = diferencia; }
    public String getJustificacionDescuadre() { return justificacionDescuadre; }
    public void setJustificacionDescuadre(String justificacionDescuadre) { this.justificacionDescuadre = justificacionDescuadre; }
    public String getEstadoTurno() { return estadoTurno; }
    public void setEstadoTurno(String estadoTurno) { this.estadoTurno = estadoTurno; }
    public OffsetDateTime getFechaApertura() { return fechaApertura; }
    public void setFechaApertura(OffsetDateTime fechaApertura) { this.fechaApertura = fechaApertura; }
    public OffsetDateTime getFechaCierre() { return fechaCierre; }
    public void setFechaCierre(OffsetDateTime fechaCierre) { this.fechaCierre = fechaCierre; }
}
