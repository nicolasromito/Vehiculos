package com.proyecto.vehiculos.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiExceptionHandlerTest {

    record Datos(@NotBlank String nombre) {
    }

    @RestController
    @RequestMapping("/t")
    static class ControladorDePrueba {

        @GetMapping("/no-encontrado")
        String noEncontrado() {
            throw new NotFoundException("Vehículo 99");
        }

        @GetMapping("/explota")
        String explota() {
            throw new IllegalStateException("detalle secreto de la base");
        }

        @GetMapping("/conflicto")
        String conflicto() {
            throw new DataIntegrityViolationException("viola ck_vehicles_price");
        }

        @GetMapping("/prohibido")
        String prohibido() {
            throw new AccessDeniedException("sin permiso");
        }

        @GetMapping("/numero/{id}")
        String numero(@PathVariable Long id) {
            return "ok";
        }

        @PostMapping("/validar")
        String validar(@Valid @RequestBody Datos datos) {
            return "ok";
        }
    }

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ControladorDePrueba())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    private static boolean tieneCausa(Throwable error, Class<? extends Throwable> tipo) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (tipo.isInstance(t)) {
                return true;
            }
        }
        return false;
    }

    @Test
    void recursoInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/t/no-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists())
                .andExpect(content().string(not(containsString("99"))));
    }

    @Test
    void conflictoDevuelve409SinNombrarLaRestriccion() throws Exception {
        mvc.perform(get("/t/conflicto"))
                .andExpect(status().isConflict())
                .andExpect(content().string(not(containsString("ck_vehicles_price"))));
    }

    @Test
    void datosInvalidosDevuelve400ConElCampo() throws Exception {
        mvc.perform(post("/t/validar").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.nombre").exists());
    }

    @Test
    void jsonMalArmadoDevuelve400() throws Exception {
        mvc.perform(post("/t/validar").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void idNoNumericoDevuelve400() throws Exception {
        mvc.perform(get("/t/numero/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void errorInesperadoDevuelve500SinDetalles() throws Exception {
        mvc.perform(get("/t/explota"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secreto"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));
    }

    @Test
    void metodoNoPermitidoDevuelve405ConLaCabeceraAllow() throws Exception {
        mvc.perform(get("/t/validar"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"));
    }

    @Test
    void loDePermisosNoSeConvierteEn500() {
        Exception error = assertThrows(Exception.class, () -> mvc.perform(get("/t/prohibido")));

        assertTrue(tieneCausa(error, AccessDeniedException.class));
    }
}