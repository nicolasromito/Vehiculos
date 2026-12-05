package com.proyecto.vehiculos.audit;

import com.proyecto.vehiculos.auth.AppUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditServiceTest {

    private final AuditLogRepository repositorio = mock(AuditLogRepository.class);
    private final AuditService servicio = new AuditService(repositorio);

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private static void simularPeticion(String ip) {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        peticion.setRemoteAddr(ip);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(peticion));
    }

    private static void simularAdministrador(Long id) {
        AppUserDetails usuario = mock(AppUserDetails.class);
        when(usuario.getId()).thenReturn(id);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        usuario, null, AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
    }

    private AuditLog registroGuardado() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repositorio).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void registraUsuarioAccionEntidadEIp() {
        simularAdministrador(7L);
        simularPeticion("203.0.113.5");

        servicio.registrar(AuditAction.VEHICLE_CREATED, "Vehicle", 42L);

        AuditLog registro = registroGuardado();
        assertEquals(7L, registro.getUserId());
        assertEquals("VEHICLE_CREATED", registro.getAction());
        assertEquals("Vehicle", registro.getEntityType());
        assertEquals(42L, registro.getEntityId());
        assertEquals("203.0.113.5", registro.getIpAddress());
    }

    @Test
    void sinUsuarioAutenticadoGuardaUsuarioNulo() {
        simularPeticion("203.0.113.5");

        servicio.registrar(AuditAction.VEHICLE_DELETED, "Vehicle", 1L);

        assertNull(registroGuardado().getUserId());
    }

    @Test
    void sinPeticionActivaGuardaIpNula() {
        simularAdministrador(7L);

        servicio.registrar(AuditAction.VEHICLE_UPDATED, "Vehicle", 1L);

        assertNull(registroGuardado().getIpAddress());
    }

    @Test
    void recortaUnaIpMasLargaQueLaColumna() {
        simularAdministrador(7L);
        simularPeticion("x".repeat(60));

        servicio.registrar(AuditAction.VEHICLE_UPDATED, "Vehicle", 1L);

        assertEquals(45, registroGuardado().getIpAddress().length());
    }
}