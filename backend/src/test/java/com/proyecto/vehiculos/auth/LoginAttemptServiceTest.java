package com.proyecto.vehiculos.auth;

import com.proyecto.vehiculos.config.AppSecurityProperties;
import com.proyecto.vehiculos.user.Role;
import com.proyecto.vehiculos.user.User;
import com.proyecto.vehiculos.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginAttemptServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AppSecurityProperties props = new AppSecurityProperties(3, 15, 10, "", "");
    private final LoginAttemptService service = new LoginAttemptService(users, props);

    private User admin;

    @BeforeEach
    void preparar() {
        admin = new User("admin", "hash", Role.ADMIN);
        when(users.findWithLockByUsernameIgnoreCase("admin")).thenReturn(Optional.of(admin));
    }

    @Test
    void noBloqueaAntesDelMaximo() {
        service.registrarFallo("admin");
        service.registrarFallo("admin");

        assertEquals(2, admin.getFailedAttempts());
        assertNull(admin.getLockedUntil());
    }

    @Test
    void bloqueaAlLlegarAlMaximoYReiniciaElContador() {
        service.registrarFallo("admin");
        service.registrarFallo("admin");
        service.registrarFallo("admin");

        assertNotNull(admin.getLockedUntil());
        assertTrue(admin.getLockedUntil().isAfter(Instant.now()));
        assertEquals(0, admin.getFailedAttempts());
    }

    @Test
    void unLoginCorrectoReiniciaElContador() {
        service.registrarFallo("admin");
        service.registrarFallo("admin");
        service.registrarExito("admin");

        assertEquals(0, admin.getFailedAttempts());
        assertNull(admin.getLockedUntil());
    }

    @Test
    void usuarioInexistenteNoHaceNada() {
        assertDoesNotThrow(() -> service.registrarFallo("nadie"));
    }
}