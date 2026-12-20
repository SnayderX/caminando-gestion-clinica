package com.caminando.historiaclinica.web;

import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listas fijas de la historia clinica (ADR-097), de solo lectura como {@code
 * RolController}: existen para que los formularios de antecedentes y de
 * evaluacion inicial las ofrezcan. Cambian por migracion o por ADR, no desde
 * la API.
 */
@RestController
@RequestMapping(CatalogoHistoriaClinicaController.RUTA_BASE)
public class CatalogoHistoriaClinicaController {

    public static final String RUTA_BASE = "/api/historias-clinicas/catalogo";

    private final ServicioHistoriaClinica historias;

    public CatalogoHistoriaClinicaController(ServicioHistoriaClinica historias) {
        this.historias = historias;
    }

    @GetMapping
    public CatalogoHistoriaClinica consultar() {
        return historias.catalogo();
    }
}
