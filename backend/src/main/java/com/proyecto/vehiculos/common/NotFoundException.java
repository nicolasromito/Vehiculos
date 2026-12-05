package com.proyecto.vehiculos.common;

/** Se lanza cuando un recurso pedido no existe. El mensaje es solo para el log; al cliente no se le muestra. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}