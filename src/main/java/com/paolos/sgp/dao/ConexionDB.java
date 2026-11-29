package com.paolos.sgp.dao;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Capa DAO: configuración del pool HikariCP hacia PostgreSQL en Neon (sslmode=require).
 */
@Configuration
public class ConexionDB {

    @Bean
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource dataSource(@Value("${sgp.db.url}") String url,
                                       @Value("${sgp.db.user:}") String user,
                                       @Value("${sgp.db.password:}") String password) {
        Parsed p = normalizar(url);
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(p.jdbcUrl());
        String finalUser = (user != null && !user.isBlank()) ? user.trim()
                : (p.user() != null && !p.user().isBlank() ? p.user() : "admin_paolos");
        String finalPass = (password != null && !password.isEmpty()) ? password
                : (p.password() != null ? p.password() : "");
        ds.setUsername(finalUser);
        ds.setPassword(finalPass);
        ds.setDriverClassName("org.postgresql.Driver");
        return ds;
    }

    record Parsed(String jdbcUrl, String user, String password) {}

    /**
     * Acepta tanto "jdbc:postgresql://host/db?sslmode=require" como la URI de Neon
     * ("postgresql://usuario:clave@host/db?sslmode=require&channel_binding=require").
     */
    static Parsed normalizar(String entrada) {
        if (entrada == null || entrada.isBlank()) {
            throw new IllegalStateException("Falta la variable DATABASE_URL");
        }
        String url = entrada.trim();
        if ((url.startsWith("'") && url.endsWith("'")) || (url.startsWith("\"") && url.endsWith("\""))) {
            url = url.substring(1, url.length() - 1).trim();
        }
        String user = null;
        String pass = null;

        if (!url.startsWith("jdbc:")) {
            String resto = url.replaceFirst("^postgres(ql)?://", "");
            int slash = resto.indexOf('/');
            String autoridad = slash >= 0 ? resto.substring(0, slash) : resto;
            String ruta = slash >= 0 ? resto.substring(slash) : "";
            int at = autoridad.lastIndexOf('@');
            if (at >= 0) {
                String info = autoridad.substring(0, at);
                autoridad = autoridad.substring(at + 1);
                int dos = info.indexOf(':');
                user = decodificar(dos >= 0 ? info.substring(0, dos) : info);
                pass = dos >= 0 ? decodificar(info.substring(dos + 1)) : null;
            }
            url = "jdbc:postgresql://" + autoridad + ruta;
        }
        url = url.replaceAll("([?&])channel_binding=[^&]*&?", "$1");
        if (url.endsWith("?") || url.endsWith("&")) {
            url = url.substring(0, url.length() - 1);
        }
        if (url.contains("neon.tech") && !url.contains("sslmode=")) {
            url += (url.contains("?") ? "&" : "?") + "sslmode=require";
        }
        return new Parsed(url, user, pass);
    }

    private static String decodificar(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
