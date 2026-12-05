package com.proyecto.vehiculos.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** El año debe estar entre 1900 y el año siguiente al actual. */
@Documented
@Constraint(validatedBy = ModelYearValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ModelYear {

    String message() default "El año debe estar entre 1900 y el año próximo";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}