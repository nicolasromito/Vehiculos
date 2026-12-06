package com.proyecto.vehiculos.storage;

/**
 * Error al operar con el almacenamiento de archivos.
 * Envuelve los errores del proveedor para que ningún detalle interno
 * (endpoint, bucket, mensajes del SDK) llegue al cliente.
 */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}