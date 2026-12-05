package com.proyecto.vehiculos.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.URI;
import java.net.URISyntaxException;

public class HttpUrlValidator implements ConstraintValidator<HttpUrl, String> {

    private static final int LARGO_MAXIMO = 2048;

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        // Un valor nulo se considera válido acá: que sea obligatorio lo decide @NotBlank.
        if (valor == null) {
            return true;
        }
        if (valor.length() > LARGO_MAXIMO) {
            return false;
        }
        try {
            // Sin recortar espacios: lo que se valida es exactamente lo que se guarda.
            URI uri = new URI(valor);
            String esquema = uri.getScheme();
            if (esquema == null) {
                return false;
            }
            boolean esHttp = esquema.equalsIgnoreCase("http") || esquema.equalsIgnoreCase("https");
            String host = uri.getHost();
            return esHttp
                    && host != null && !host.isBlank()
                    && uri.getUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }
}