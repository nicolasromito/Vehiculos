package com.proyecto.vehiculos.user;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);

    /** Igual que la anterior, pero bloquea la fila hasta terminar la transacción. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findWithLockByUsernameIgnoreCase(String username);

    boolean existsByRole(Role role);
}