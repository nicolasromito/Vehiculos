package com.proyecto.vehiculos.security;

import com.proyecto.vehiculos.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Inicio y cierre de sesión, token CSRF y límite de intentos por IP. */
class AuthFlowSecurityTest extends SecurityTestSupport {

    private static final AtomicInteger SIGUIENTE_IP = new AtomicInteger(1);

    /** El límite por IP se comparte entre pruebas: cada una usa una dirección distinta. */
    private static RequestPostProcessor ipNueva() {
        return desdeIp("10.20.0." + SIGUIENTE_IP.getAndIncrement());
    }

    private static MockHttpServletRequestBuilder login(String usuario, String contrasena) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + usuario + "\",\"password\":\"" + contrasena + "\"}");
    }

    // ------------------------------------------------------------------ login

    @Test
    void loginCorrectoDevuelveElUsuarioYRenuevaElTokenCsrf() throws Exception {
        MvcResult resultado = mvc.perform(login(USUARIO, CONTRASENA).with(conCsrf()).with(ipNueva()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USUARIO))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();

        assertTrue(resultado.getResponse().getHeaders("Set-Cookie").stream()
                .anyMatch(cookie -> cookie.startsWith("XSRF-TOKEN=")));
    }

    @Test
    void contrasenaIncorrectaDevuelve401() throws Exception {
        mvc.perform(login(USUARIO, "incorrecta").with(conCsrf()).with(ipNueva()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void usuarioInexistenteYContrasenaIncorrectaDanLaMismaRespuesta() throws Exception {
        String conUsuarioReal = mvc.perform(login(USUARIO, "incorrecta").with(conCsrf()).with(ipNueva()))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        String conUsuarioInexistente = mvc.perform(login("nadie", "incorrecta").with(conCsrf()).with(ipNueva()))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        // Si fueran distintas, alguien podría descubrir qué usuarios existen.
        assertEquals(conUsuarioReal, conUsuarioInexistente);
    }

    @Test
    void loginSinTokenCsrfDevuelve403AunqueLasCredencialesSeanCorrectas() throws Exception {
        mvc.perform(login(USUARIO, CONTRASENA).with(ipNueva()))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginSinContrasenaDevuelve400() throws Exception {
        mvc.perform(login(USUARIO, "").with(conCsrf()).with(ipNueva()))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------- me

    @Test
    void meDevuelveElUsuarioLogueado() throws Exception {
        mvc.perform(get("/api/auth/me").session(sesion(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("usuario-de-prueba"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void meSinSesionDevuelve401() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ csrf

    @Test
    void cualquieraPuedePedirElTokenCsrf() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.token").exists());
    }

    // ---------------------------------------------------------------- logout

    @Test
    void logoutSinTokenCsrfDevuelve403() throws Exception {
        mvc.perform(post("/api/auth/logout").session(sesion(Role.ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutConTokenDevuelve204YLaSesionDejaDeServir() throws Exception {
        MockHttpSession sesion = sesion(Role.ADMIN);

        mvc.perform(post("/api/auth/logout").session(sesion).with(conCsrf()))
                .andExpect(status().isNoContent());

        // La misma sesión ya no sirve para nada.
        mvc.perform(get("/api/auth/me").session(sesion))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------ límite por IP

    @Test
    void elIntentoNumeroOnceDesdeLaMismaIpRecibe429() throws Exception {
        RequestPostProcessor ipAtacante = desdeIp("198.51.100.7");

        for (int i = 0; i < 10; i++) {
            mvc.perform(login("nadie", "mala").with(conCsrf()).with(ipAtacante))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(login("nadie", "mala").with(conCsrf()).with(ipAtacante))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.error").exists());

        // Otra IP no se ve afectada.
        mvc.perform(login("nadie", "mala").with(conCsrf()).with(desdeIp("198.51.100.8")))
                .andExpect(status().isUnauthorized());
    }
}