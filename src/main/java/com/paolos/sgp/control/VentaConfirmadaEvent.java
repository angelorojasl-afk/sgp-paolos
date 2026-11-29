package com.paolos.sgp.control;

/** Evento publicado tras confirmar una venta (CUS-01 -> CUS-03). */
public record VentaConfirmadaEvent(long idVenta, int idSede, int idUsuario) {
}
