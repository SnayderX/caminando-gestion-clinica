package com.caminando.common.web;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.security.AccesoBloqueadoException;
import com.caminando.security.AccesoSedeDenegadoException;
import com.caminando.security.CredencialesInvalidasException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Traduce los fallos de autenticacion y autorizacion a la respuesta uniforme de
 * la API. Los mensajes no revelan si el identificador existe ni ningun otro
 * detalle interno.
 */
@RestControllerAdvice
public class ManejadorErroresGlobal {

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<RespuestaError> credencialesInvalidas(
            BadCredentialsException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.UNAUTHORIZED,
                CodigosError.CREDENCIALES_INVALIDAS,
                "Identificador de acceso o contraseña incorrectos.",
                peticion);
    }

    /** Credenciales incorrectas, con los intentos que quedan (decision del 2026-12-12). */
    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<RespuestaError> credencialesConIntentos(
            CredencialesInvalidasException e, HttpServletRequest peticion) {
        return respuesta(HttpStatus.UNAUTHORIZED, CodigosError.CREDENCIALES_INVALIDAS, e.getMessage(), peticion);
    }

    /** Cinco fallos seguidos: 429 mientras dure el bloqueo. */
    @ExceptionHandler(AccesoBloqueadoException.class)
    public ResponseEntity<RespuestaError> accesoBloqueado(AccesoBloqueadoException e, HttpServletRequest peticion) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getMinutos() * 60))
                .body(RespuestaError.de(
                        HttpStatus.TOO_MANY_REQUESTS.value(),
                        CodigosError.ACCESO_BLOQUEADO,
                        e.getMessage(),
                        peticion.getRequestURI()));
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<RespuestaError> usuarioInactivo(DisabledException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.UNAUTHORIZED,
                CodigosError.USUARIO_INACTIVO,
                "El usuario está inactivo.",
                peticion);
    }

    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    public ResponseEntity<RespuestaError> noAutenticado(
            AuthenticationCredentialsNotFoundException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.UNAUTHORIZED,
                CodigosError.NO_AUTENTICADO,
                "Se requiere autenticación.",
                peticion);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<RespuestaError> autenticacionFallida(
            AuthenticationException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.UNAUTHORIZED,
                CodigosError.NO_AUTENTICADO,
                "No fue posible autenticar la petición.",
                peticion);
    }

    @ExceptionHandler(AccesoSedeDenegadoException.class)
    public ResponseEntity<RespuestaError> accesoSedeDenegado(
            AccesoSedeDenegadoException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.FORBIDDEN,
                CodigosError.ACCESO_SEDE_DENEGADO,
                "El usuario no tiene acceso a la sede solicitada.",
                peticion);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<RespuestaError> accesoDenegado(AccessDeniedException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.FORBIDDEN,
                CodigosError.ACCESO_DENEGADO,
                "El usuario no tiene permisos para esta operación.",
                peticion);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<RespuestaError> recursoNoEncontrado(
            RecursoNoEncontradoException e, HttpServletRequest peticion) {
        return respuesta(HttpStatus.NOT_FOUND, e.getCodigo(), e.getMessage(), peticion);
    }

    @ExceptionHandler(ConflictoDeDatosException.class)
    public ResponseEntity<RespuestaError> conflictoDeDatos(
            ConflictoDeDatosException e, HttpServletRequest peticion) {
        return respuesta(HttpStatus.CONFLICT, e.getCodigo(), e.getMessage(), peticion);
    }

    /**
     * El contenedor corta la subida antes de que llegue al controlador cuando
     * excede el tope multipart. Se traduce al mismo codigo que usa el dominio
     * para un archivo demasiado grande, de modo que el frontend solo distinga
     * un caso.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<RespuestaError> subidaDemasiadoGrande(
            MaxUploadSizeExceededException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.BAD_REQUEST,
                CodigosError.DOCUMENTO_INVALIDO,
                "El archivo supera el tamaño máximo permitido.",
                peticion);
    }

    @ExceptionHandler(DatosNoValidosException.class)
    public ResponseEntity<RespuestaError> datosNoValidos(
            DatosNoValidosException e, HttpServletRequest peticion) {
        return respuesta(HttpStatus.BAD_REQUEST, e.getCodigo(), e.getMessage(), peticion);
    }

    /**
     * Un parametro de la consulta que no se puede convertir (una fecha mal
     * escrita, un numero con letras) es una solicitud invalida, no un error
     * del servidor. Aparece con los filtros de la pantalla de auditoria.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<RespuestaError> parametroInvalido(
            MethodArgumentTypeMismatchException e, HttpServletRequest peticion) {
        return respuesta(
                HttpStatus.BAD_REQUEST,
                CodigosError.SOLICITUD_INVALIDA,
                "El parámetro '" + e.getName() + "' no tiene un valor válido.",
                peticion);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaError> solicitudInvalida(
            MethodArgumentNotValidException e, HttpServletRequest peticion) {
        List<String> detalles = e.getBindingResult().getFieldErrors().stream()
                .map(error -> campoConMensaje(error))
                .sorted()
                .toList();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespuestaError.de(
                        HttpStatus.BAD_REQUEST.value(),
                        CodigosError.SOLICITUD_INVALIDA,
                        "La solicitud no es válida.",
                        peticion.getRequestURI(),
                        detalles));
    }

    private static String campoConMensaje(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private static ResponseEntity<RespuestaError> respuesta(
            HttpStatus estado, String codigo, String mensaje, HttpServletRequest peticion) {
        return ResponseEntity.status(estado)
                .body(RespuestaError.de(estado.value(), codigo, mensaje, peticion.getRequestURI()));
    }
}
