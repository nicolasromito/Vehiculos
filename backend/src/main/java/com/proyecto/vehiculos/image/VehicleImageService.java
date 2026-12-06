package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.audit.AuditAction;
import com.proyecto.vehiculos.audit.AuditService;
import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.storage.StorageCleanupService;
import com.proyecto.vehiculos.storage.StorageService;
import com.proyecto.vehiculos.vehicle.Vehicle;
import com.proyecto.vehiculos.vehicle.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Casos de uso sobre las fotos de un vehículo.
 *
 * subir() NO es @Transactional a propósito: procesar la imagen y subirla al almacenamiento
 * tarda segundos y no debe retener una conexión de la base. Solo el paso de insertar la fila
 * corre dentro de una transacción corta. El resto de las operaciones son solo base de datos
 * y usan @Transactional normal.
 */
@Service
public class VehicleImageService {

    private static final Logger log = LoggerFactory.getLogger(VehicleImageService.class);

    static final int MAX_IMAGES_PER_VEHICLE = 40;
    private static final String ENTIDAD = "VehicleImage";
    private static final String ENTIDAD_VEHICULO = "Vehicle";
    private static final String CONTENT_TYPE = "image/webp";

    private final VehicleRepository vehicles;
    private final VehicleImageRepository images;
    private final ImageProcessor processor;
    private final StorageService storage;
    private final StorageCleanupService storageCleanup;
    private final AuditService audit;
    private final TransactionTemplate tx;

    public VehicleImageService(VehicleRepository vehicles,
                               VehicleImageRepository images,
                               ImageProcessor processor,
                               StorageService storage,
                               StorageCleanupService storageCleanup,
                               AuditService audit,
                               PlatformTransactionManager transactionManager) {
        this.vehicles = vehicles;
        this.images = images;
        this.processor = processor;
        this.storage = storage;
        this.storageCleanup = storageCleanup;
        this.audit = audit;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // --------------------------------------------------------------- Consultas

    /** Fotos de un vehículo, en el orden de la galería. */
    @Transactional(readOnly = true)
    public List<VehicleImage> listar(Long vehicleId) {
        return images.findByVehicleIdOrderByDisplayOrderAsc(vehicleId);
    }

    /**
     * Fotos de varios vehículos con UNA sola consulta (evita pedir las fotos de a un vehículo).
     * Cada lista queda en el orden de la galería. Un vehículo sin fotos no aparece en el mapa.
     */
    @Transactional(readOnly = true)
    public Map<Long, List<VehicleImage>> listarPorVehiculo(Collection<Long> vehicleIds) {
        if (vehicleIds.isEmpty()) {
            return Map.of();
        }
        return images.findAllByVehicleIds(vehicleIds).stream()
                .collect(Collectors.groupingBy(imagen -> imagen.getVehicle().getId()));
    }

    /** Foto principal de cada vehículo, con UNA sola consulta. Un vehículo sin fotos no aparece. */
    @Transactional(readOnly = true)
    public Map<Long, VehicleImage> portadas(Collection<Long> vehicleIds) {
        if (vehicleIds.isEmpty()) {
            return Map.of();
        }
        return images.findPrimaryByVehicleIds(vehicleIds).stream()
                .collect(Collectors.toMap(
                        imagen -> imagen.getVehicle().getId(),
                        Function.identity(),
                        (primera, otra) -> primera));
    }

    // ------------------------------------------------------------------ Subir

    /**
     * Agrega una foto al vehículo: la valida y procesa, sube sus 3 variantes y registra la fila.
     *
     * @throws NotFoundException     si el vehículo no existe
     * @throws InvalidImageException si la foto no es aceptable o el vehículo ya tiene 40 fotos
     */
    public VehicleImage subir(Long vehicleId, byte[] contenido) {
        // Chequeos baratos primero: no gastar CPU ni red si ya se sabe que va a fallar.
        if (!vehicles.existsById(vehicleId)) {
            throw new NotFoundException("Vehículo " + vehicleId);
        }
        if (images.countByVehicleId(vehicleId) >= MAX_IMAGES_PER_VEHICLE) {
            throw limiteAlcanzado();
        }

        ProcessedImage procesada = processor.process(contenido);

        // Clave generada por el servidor: nunca nombres del usuario.
        String claveBase = "vehicles/" + vehicleId + "/" + UUID.randomUUID();

        try {
            for (ProcessedVariant variante : procesada.variants()) {
                String clave = ImageKeys.variantKey(claveBase, variante.variant());
                storage.save(clave, variante.data(), CONTENT_TYPE);
            }
            return tx.execute(estado -> registrar(vehicleId, claveBase, procesada));
        } catch (RuntimeException e) {
            compensar(claveBase);
            throw e;
        }
    }

    // ----------------------------------------- Borrar, reordenar y marcar principal

    /**
     * Borra una foto: quita la fila y programa el borrado de su carpeta en el almacenamiento
     * (en la misma transacción). Si era la principal, la siguiente por orden pasa a serlo.
     *
     * @throws NotFoundException si el vehículo no existe o la foto no es de ese vehículo
     */
    @Transactional
    public void eliminar(Long vehicleId, Long imageId) {
        Vehicle vehiculo = bloquearVehiculo(vehicleId);
        VehicleImage imagen = buscarFoto(vehiculo, imageId);
        boolean eraPrincipal = imagen.isPrimary();
        String carpeta = imagen.getStorageKey() + "/";

        vehiculo.removeImage(imagen);
        // Hibernate ejecuta los UPDATE antes que los DELETE: sin este flush, la nueva principal
        // se marcaría mientras la anterior sigue existiendo y chocaría con el índice único parcial.
        images.flush();

        storageCleanup.schedulePrefixDeletion(carpeta);

        if (eraPrincipal) {
            vehiculo.getImages().stream()
                    .min(Comparator.comparingInt(VehicleImage::getDisplayOrder))
                    .ifPresent(siguiente -> siguiente.setPrimary(true));
        }

        audit.registrar(AuditAction.IMAGE_DELETED, ENTIDAD, imageId);
    }

    /**
     * Reordena las fotos del vehículo. La lista debe contener el id de cada foto del vehículo,
     * exactamente una vez, en el orden deseado. Devuelve las fotos ya ordenadas.
     *
     * @throws NotFoundException     si el vehículo no existe
     * @throws InvalidImageException si la lista no coincide con las fotos del vehículo
     */
    @Transactional
    public List<VehicleImage> reordenar(Long vehicleId, List<Long> idsEnOrden) {
        Vehicle vehiculo = bloquearVehiculo(vehicleId);

        Map<Long, VehicleImage> porId = new HashMap<>();
        for (VehicleImage imagen : vehiculo.getImages()) {
            porId.put(imagen.getId(), imagen);
        }
        if (idsEnOrden == null
                || idsEnOrden.size() != porId.size()
                || !porId.keySet().equals(new HashSet<>(idsEnOrden))) {
            throw new InvalidImageException(
                    "El orden debe incluir cada foto del vehículo exactamente una vez");
        }

        // Al intercambiar posiciones hay un momento con números repetidos: se verifica recién al confirmar.
        images.diferirRestricciones();

        List<VehicleImage> ordenadas = new ArrayList<>();
        int posicion = 1;
        for (Long id : idsEnOrden) {
            VehicleImage imagen = porId.get(id);
            imagen.setDisplayOrder(posicion++);
            ordenadas.add(imagen);
        }
        images.flush();

        audit.registrar(AuditAction.IMAGE_REORDERED, ENTIDAD_VEHICULO, vehicleId);
        return ordenadas;
    }

    /**
     * Marca una foto como la principal (la portada del vehículo). Si ya lo era, no hace nada.
     *
     * @throws NotFoundException si el vehículo no existe o la foto no es de ese vehículo
     */
    @Transactional
    public VehicleImage marcarPrincipal(Long vehicleId, Long imageId) {
        Vehicle vehiculo = bloquearVehiculo(vehicleId);
        VehicleImage nueva = buscarFoto(vehiculo, imageId);
        if (nueva.isPrimary()) {
            return nueva;
        }

        // Primero se quita la marca a la anterior y se hace flush; recién después se marca la nueva.
        // El índice único parcial de "principal" no es diferible: dos marcadas a la vez, aunque sea
        // un instante, lo hacen fallar.
        vehiculo.getImages().stream()
                .filter(VehicleImage::isPrimary)
                .forEach(anterior -> anterior.setPrimary(false));
        images.flush();

        nueva.setPrimary(true);

        audit.registrar(AuditAction.IMAGE_PRIMARY_CHANGED, ENTIDAD, imageId);
        return nueva;
    }

    // ---------------------------------------------------------------- Interno

    private Vehicle bloquearVehiculo(Long vehicleId) {
        return vehicles.findByIdForUpdate(vehicleId)
                .orElseThrow(() -> new NotFoundException("Vehículo " + vehicleId));
    }

    private static VehicleImage buscarFoto(Vehicle vehiculo, Long imageId) {
        return vehiculo.getImages().stream()
                .filter(imagen -> imageId.equals(imagen.getId()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Foto " + imageId + " del vehículo " + vehiculo.getId()));
    }

    /** Corre dentro de la transacción corta: bloquea el vehículo, inserta la fila y audita. */
    private VehicleImage registrar(Long vehicleId, String claveBase, ProcessedImage procesada) {
        Vehicle vehiculo = bloquearVehiculo(vehicleId);

        List<VehicleImage> actuales = vehiculo.getImages();
        if (actuales.size() >= MAX_IMAGES_PER_VEHICLE) {
            throw limiteAlcanzado();
        }

        int siguienteOrden = actuales.stream()
                .mapToInt(VehicleImage::getDisplayOrder)
                .max()
                .orElse(0) + 1;
        boolean sinPrincipal = actuales.stream().noneMatch(VehicleImage::isPrimary);

        VehicleImage imagen = new VehicleImage(
                claveBase, siguienteOrden, sinPrincipal, procesada.width(), procesada.height());
        vehiculo.addImage(imagen);

        // saveAndFlush: obtiene el id y hace que las restricciones inmediatas se evalúen acá.
        VehicleImage guardada = images.saveAndFlush(imagen);
        audit.registrar(AuditAction.IMAGE_ADDED, ENTIDAD, guardada.getId());
        return guardada;
    }

    /**
     * Deshace lo subido cuando algo falló. Primero intenta borrar directo; si el almacenamiento
     * también falla, deja la tarea anotada para el job de limpieza, en una transacción nueva
     * (la de la inserción ya se deshizo). Nunca lanza: no debe tapar el error original.
     */
    private void compensar(String claveBase) {
        String prefijo = claveBase + "/";
        try {
            storage.deleteByPrefix(prefijo);
        } catch (RuntimeException falloBorrado) {
            log.warn("No se pudo borrar {} tras un fallo; se programa la limpieza", prefijo, falloBorrado);
            try {
                tx.executeWithoutResult(estado -> storageCleanup.schedulePrefixDeletion(prefijo));
            } catch (RuntimeException falloProgramacion) {
                log.error("No se pudo ni programar la limpieza de {}: queda huérfano", prefijo, falloProgramacion);
            }
        }
    }

    private static InvalidImageException limiteAlcanzado() {
        return new InvalidImageException(
                "El vehículo ya tiene el máximo de " + MAX_IMAGES_PER_VEHICLE + " fotos");
    }
}