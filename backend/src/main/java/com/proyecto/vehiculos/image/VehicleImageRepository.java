package com.proyecto.vehiculos.image;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VehicleImageRepository extends JpaRepository<VehicleImage, Long> {

    List<VehicleImage> findByVehicleIdOrderByDisplayOrderAsc(Long vehicleId);

    Optional<VehicleImage> findByIdAndVehicleId(Long id, Long vehicleId);

    long countByVehicleId(Long vehicleId);

    /** Todas las fotos de varios vehículos en una sola consulta, ya ordenadas por posición. */
    @Query("select i from VehicleImage i join fetch i.vehicle "
            + "where i.vehicle.id in :ids order by i.displayOrder asc")
    List<VehicleImage> findAllByVehicleIds(@Param("ids") Collection<Long> ids);

    /** La foto principal de cada uno de varios vehículos, en una sola consulta. */
    @Query("select i from VehicleImage i join fetch i.vehicle "
            + "where i.vehicle.id in :ids and i.primary = true")
    List<VehicleImage> findPrimaryByVehicleIds(@Param("ids") Collection<Long> ids);

    /**
     * Pospone hasta el commit la verificación de las restricciones diferibles (el orden de
     * visualización). Vale solo para la transacción actual. Permite renumerar fotos que
     * intercambian posiciones sin chocar en el paso intermedio.
     */
    @Modifying
    @Query(value = "SET CONSTRAINTS ALL DEFERRED", nativeQuery = true)
    void diferirRestricciones();
}