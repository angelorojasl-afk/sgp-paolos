package com.paolos.sgp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/** Punto de entrada SGP Paolo's v1. Ejecutar en NetBeans (Run) o "mvn spring-boot:run". */
@SpringBootApplication
@EnableAsync
public class SgpApplication {
    public static void main(String[] args) {
        SpringApplication.run(SgpApplication.class, args);
    }
}
