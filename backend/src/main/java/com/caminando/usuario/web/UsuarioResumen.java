package com.caminando.usuario.web;

import com.caminando.sede.web.SedeResumen;
import java.util.List;

/** Usuario tal como aparece en el listado de cuentas (CU-02). */
public record UsuarioResumen(
        Long id,
        String identificadorAcceso,
        String nombreParaMostrar,
        boolean activo,
        List<RolResumen> roles,
        List<SedeResumen> sedes) {}
