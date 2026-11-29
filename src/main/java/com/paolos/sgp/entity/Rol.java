package com.paolos.sgp.entity;

/** Entidad de la tabla rol (DAS 8.2.2). */
public class Rol {
    private Integer idRol;
    private String nombreRol;
    private String descripcion;

    public Integer getIdRol() { return idRol; }
    public void setIdRol(Integer idRol) { this.idRol = idRol; }
    public String getNombreRol() { return nombreRol; }
    public void setNombreRol(String nombreRol) { this.nombreRol = nombreRol; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}
