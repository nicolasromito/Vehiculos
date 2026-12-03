package com.proyecto.vehiculos.vehicle;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Page<Vehicle> findByAvailableTrue(Pageable pageable);

    Optional<Vehicle> findByIdAndAvailableTrue(Long id);
}