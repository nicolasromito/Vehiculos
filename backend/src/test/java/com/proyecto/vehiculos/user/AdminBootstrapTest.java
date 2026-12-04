package com.proyecto.vehiculos.user;

import com.proyecto.vehiculos.config.AppSecurityProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapTest {

    private static final String CONTRASENA_VALIDA = "ContrasenaLarga12345";

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = new Argon2PasswordEncoder(16, 32, 1, 19456, 2);

    private AdminBootstrap crear(String usuario, String contrasena) {
        return new AdminBootstrap(users, encoder, new AppSecurityProperties(5, 15, 10, usuario, contrasena));
    }

    @Test
    void creaElAdministradorConHashArgon2id() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);

        crear("admin", CONTRASENA_VALIDA).run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        User guardado = captor.getValue();
        assertEquals("admin", guardado.getUsername());
        assertEquals(Role.ADMIN, guardado.getRole());
        assertTrue(guardado.getPasswordHash().startsWith("$argon2id$"));
        assertNotEquals(CONTRASENA_VALIDA, guardado.getPasswordHash());
    }

    @Test
    void noCreaNadaSiYaExisteUnAdministrador() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(true);

        crear("admin", CONTRASENA_VALIDA).run(null);

        verify(users, never()).save(any());
    }

    @Test
    void noCreaNadaSiFaltanLasCredenciales() {
        crear("", "").run(null);

        verify(users, never()).save(any());
    }

    @Test
    void rechazaUnaContrasenaCorta() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> crear("admin", "corta").run(null));

        verify(users, never()).save(any());
    }
}