package com.proyecto.vehiculos.storage;

/**
 * Contrato de almacenamiento de archivos (imágenes de vehículos).
 *
 * El resto de la aplicación depende solo de esta interfaz. La implementación
 * concreta (Supabase Storage vía API S3) puede cambiarse sin tocar el resto.
 *
 * Las claves (key) las genera siempre el servidor, por ejemplo
 * "vehicles/12/3f9c...-large.webp". Nunca se usan nombres de archivo del usuario.
 */
public interface StorageService {

    /**
     * Guarda un archivo. Si ya existía esa clave, se reemplaza.
     *
     * @param key         clave del objeto dentro del bucket
     * @param content     bytes del archivo
     * @param contentType tipo MIME, por ejemplo "image/webp"
     * @throws StorageException si el proveedor falla
     */
    void save(String key, byte[] content, String contentType);

    /**
     * Borra un archivo. Si no existe, no es un error (la operación es idempotente).
     *
     * @throws StorageException si el proveedor falla
     */
    void delete(String key);

    /**
     * Borra todos los archivos cuya clave empieza con el prefijo dado,
     * por ejemplo "vehicles/12/". Si no hay ninguno, no hace nada.
     *
     * @throws StorageException si el proveedor falla
     */
    void deleteByPrefix(String prefix);

    /**
     * Devuelve la URL pública desde la que el navegador puede cargar el archivo.
     * No consulta al proveedor: solo arma la URL a partir de la clave.
     */
    String publicUrl(String key);
}