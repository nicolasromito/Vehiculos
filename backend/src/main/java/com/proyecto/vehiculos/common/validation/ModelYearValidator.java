package com.proyecto.vehiculos.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Year;

public class ModelYearValidator implements ConstraintValidator<ModelYear, Integer> {

    private static final int ANIO_MINIMO = 1900;

    @Override
    public boolean isValid(Integer valor, ConstraintValidatorContext contexto) {
        // Un valor nulo se considera válido acá: que sea obligatorio lo decide @NotNull.
        if (valor == null) {
            return true;
        }
        int maximo = Year.now().getValue() + 1;
        return valor >= ANIO_MINIMO && valor <= maximo;
    }
}