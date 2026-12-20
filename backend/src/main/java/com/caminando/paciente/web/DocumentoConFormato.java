package com.caminando.paciente.web;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * El numero de documento tiene el formato de su tipo (decision del
 * 2026-12-10): el DNI ocho digitos (ADR-072) y el carnet de extranjeria de 9 a
 * 12 letras o digitos. El error se senala en el campo {@code dni}, como antes
 * de que hubiera carnet.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidadorDocumento.class)
public @interface DocumentoConFormato {

    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
