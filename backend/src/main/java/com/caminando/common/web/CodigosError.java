package com.caminando.common.web;

/**
 * Codigos de error compartidos por el manejador global y por los puntos de
 * entrada de Spring Security, para que el frontend reciba siempre la misma
 * forma de respuesta.
 */
public final class CodigosError {

    public static final String CREDENCIALES_INVALIDAS = "credenciales_invalidas";
    public static final String USUARIO_INACTIVO = "usuario_inactivo";
    public static final String ACCESO_BLOQUEADO = "acceso_bloqueado";
    public static final String DEMASIADAS_PETICIONES = "demasiadas_peticiones";
    public static final String NO_AUTENTICADO = "no_autenticado";
    public static final String ACCESO_DENEGADO = "acceso_denegado";
    public static final String ACCESO_SEDE_DENEGADO = "acceso_sede_denegado";
    public static final String SOLICITUD_INVALIDA = "solicitud_invalida";
    public static final String PACIENTE_NO_ENCONTRADO = "paciente_no_encontrado";
    public static final String SEDE_NO_ENCONTRADA = "sede_no_encontrada";
    public static final String SEDE_CODIGO_DUPLICADO = "sede_codigo_duplicado";
    public static final String SEDE_INACTIVA = "sede_inactiva";
    public static final String DNI_DUPLICADO = "dni_duplicado";
    public static final String PACIENTE_DE_OTRO_GRUPO = "paciente_de_otro_grupo";
    public static final String HISTORIA_CLINICA_NO_ENCONTRADA = "historia_clinica_no_encontrada";
    public static final String DOCUMENTO_NO_ENCONTRADO = "documento_no_encontrado";
    public static final String DOCUMENTO_INVALIDO = "documento_invalido";
    public static final String CONTENIDO_DOCUMENTO_NO_DISPONIBLE = "contenido_documento_no_disponible";
    public static final String ESPECIALISTA_NO_ENCONTRADO = "especialista_no_encontrado";
    public static final String ESPECIALISTA_NO_PERTENECE_SEDE = "especialista_no_pertenece_sede";
    public static final String CITA_NO_ENCONTRADA = "cita_no_encontrada";
    public static final String CITA_SUPERPUESTA = "cita_superpuesta";
    public static final String CITA_SIN_ESPECIALISTA = "cita_sin_especialista";
    public static final String ESTADO_CITA_INVALIDO = "estado_cita_invalido";
    public static final String ATENCION_NO_ENCONTRADA = "atencion_no_encontrada";
    public static final String USUARIO_NO_ENCONTRADO = "usuario_no_encontrado";
    public static final String IDENTIFICADOR_ACCESO_DUPLICADO = "identificador_acceso_duplicado";
    public static final String ROL_NO_ENCONTRADO = "rol_no_encontrado";
    public static final String ESPECIALIDAD_NO_ENCONTRADA = "especialidad_no_encontrada";
    public static final String ESPECIALISTA_INACTIVO = "especialista_inactivo";
    public static final String CONDICION_CLINICA_NO_ENCONTRADA = "condicion_clinica_no_encontrada";
    public static final String TIPO_ALERGIA_NO_ENCONTRADO = "tipo_alergia_no_encontrado";
    public static final String USUARIO_SIN_PERFIL_ESPECIALISTA = "usuario_sin_perfil_especialista";
    public static final String PROCEDIMIENTO_NO_ENCONTRADO = "procedimiento_no_encontrado";
    public static final String PROCEDIMIENTO_DUPLICADO = "procedimiento_duplicado";
    public static final String PROCEDIMIENTO_NO_APLICABLE = "procedimiento_no_aplicable";
    public static final String PLAN_TRATAMIENTO_NO_ENCONTRADO = "plan_tratamiento_no_encontrado";
    public static final String PLAN_TRATAMIENTO_ACTIVO_EXISTENTE = "plan_tratamiento_activo_existente";
    public static final String ESTADO_PLAN_INVALIDO = "estado_plan_invalido";
    public static final String CIERRE_PLAN_INVALIDO = "cierre_plan_invalido";
    public static final String SESIONES_PREVISTAS_INVALIDAS = "sesiones_previstas_invalidas";
    public static final String SESION_NO_APLICABLE = "sesion_no_aplicable";
    public static final String DOCUMENTO_NO_ELIMINABLE = "documento_no_eliminable";
    public static final String PRODUCTO_NO_ENCONTRADO = "producto_no_encontrado";
    public static final String PRODUCTO_DUPLICADO = "producto_duplicado";
    public static final String PRODUCTO_INVALIDO = "producto_invalido";
    public static final String PRODUCTO_NO_APLICABLE = "producto_no_aplicable";
    public static final String MOVIMIENTO_INVALIDO = "movimiento_invalido";
    public static final String PAGO_YA_ANULADO = "pago_ya_anulado";
    public static final String VENTA_NO_ENCONTRADA = "venta_no_encontrada";
    public static final String VENTA_INVALIDA = "venta_invalida";
    public static final String CITA_EN_EL_PASADO = "cita_en_el_pasado";
    public static final String CITA_EN_LA_MADRUGADA = "cita_en_la_madrugada";
    public static final String INASISTENCIA_FUERA_DE_PLAZO = "inasistencia_fuera_de_plazo";
    public static final String CONSULTA_FUERA_DE_SU_DIA = "consulta_fuera_de_su_dia";
    public static final String MOTIVO_PROBLEMATICO_OBLIGATORIO = "motivo_problematico_obligatorio";
    public static final String CONFIRMACION_NO_APLICABLE = "confirmacion_no_aplicable";
    public static final String CONTRASENA_ACTUAL_INCORRECTA = "contrasena_actual_incorrecta";
    public static final String CONTRASENA_SIN_CAMBIO = "contrasena_sin_cambio";
    public static final String PARAMETRO_INVALIDO = "parametro_invalido";
    public static final String CITA_SIN_IMPORTE = "cita_sin_importe";
    public static final String CITA_YA_PAGADA = "cita_ya_pagada";
    public static final String CITA_SIN_PAGO = "cita_sin_pago";
    public static final String DESCUENTO_INVALIDO = "descuento_invalido";
    /** Pago dividido entre metodos que no cuadra (decision del 2026-12-10). */
    public static final String PARTES_DE_PAGO_INVALIDAS = "partes_de_pago_invalidas";
    public static final String CIERRE_YA_EXISTE = "cierre_ya_existe";
    public static final String CIERRE_FECHA_INVALIDA = "cierre_fecha_invalida";
    public static final String CIERRE_NO_ENCONTRADO = "cierre_no_encontrado";
    public static final String DIA_CERRADO = "dia_cerrado";
    public static final String CITA_NO_EN_CURSO = "cita_no_en_curso";
    public static final String CITAS_DEL_BLOQUE_SUPERPUESTAS = "citas_del_bloque_superpuestas";
    public static final String JEFE_AREA_UNA_SEDE = "jefe_area_una_sede";
    public static final String REPORTE_NO_ENCONTRADO = "reporte_no_encontrado";
    public static final String REPORTE_RANGO_INVALIDO = "reporte_rango_invalido";
    public static final String PAQUETE_NO_ENCONTRADO = "paquete_no_encontrado";
    public static final String PAQUETE_DUPLICADO = "paquete_duplicado";
    public static final String PAQUETE_INACTIVO = "paquete_inactivo";
    public static final String PROCEDIMIENTO_REPETIDO_EN_PAQUETE = "procedimiento_repetido_en_paquete";
    public static final String VENCIMIENTOS_INVALIDOS = "vencimientos_invalidos";
    public static final String PAQUETE_YA_ABANDONADO = "paquete_ya_abandonado";
    public static final String CUOTA_NO_ENCONTRADA = "cuota_no_encontrada";
    public static final String CUOTA_YA_PAGADA = "cuota_ya_pagada";
    public static final String CUOTA_SIN_PAGO = "cuota_sin_pago";
    public static final String RECORDATORIO_NO_ENCONTRADO = "recordatorio_no_encontrado";
    public static final String RECORDATORIO_YA_HECHO = "recordatorio_ya_hecho";

    private CodigosError() {
        // Utilidad.
    }
}
