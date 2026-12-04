package com.proyecto.vehiculos.auth;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class LoginRateLimitFilterTest {

    private final LoginRateLimitFilter filtro = new LoginRateLimitFilter(3);

    private MockHttpServletResponse enviar(String metodo, String ruta, String ip) throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest(metodo, ruta);
        peticion.setRemoteAddr(ip);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filtro.doFilter(peticion, respuesta, new MockFilterChain());
        return respuesta;
    }

    @Test
    void permiteHastaElLimiteYLuegoBloquea() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(200, enviar("POST", "/api/auth/login", "10.0.0.1").getStatus());
        }

        MockHttpServletResponse bloqueada = enviar("POST", "/api/auth/login", "10.0.0.1");

        assertEquals(429, bloqueada.getStatus());
        assertNotNull(bloqueada.getHeader("Retry-After"));
    }

    @Test
    void otraIpNoSeVeAfectada() throws Exception {
        for (int i = 0; i < 4; i++) {
            enviar("POST", "/api/auth/login", "10.0.0.1");
        }

        assertEquals(200, enviar("POST", "/api/auth/login", "10.0.0.2").getStatus());
    }

    @Test
    void otrasRutasNoSeLimitan() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertEquals(200, enviar("GET", "/api/public/vehicles", "10.0.0.1").getStatus());
        }
    }
}