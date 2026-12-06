package com.proyecto.vehiculos.vehicle;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Page<Vehicle> findByAvailableTrue(Pageable pageable);

    Optional<Vehicle> findByIdAndAvailableTrue(Long id);

    /**
     * Busca el vehículo bloqueando su fila hasta el fin de la transacción (SELECT ... FOR UPDATE).
     * Sirve para serializar operaciones sobre las fotos de un mismo vehículo.
     * Debe llamarse dentro de una transacción.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findByIdForUpdate(@Param("id") Long id);
}