package com.proyecto.vehiculos.security;

import com.proyecto.vehiculos.auth.AppUserDetails;
import com.proyecto.vehiculos.auth.AuthController;
import com.proyecto.vehiculos.common.ApiExceptionHandler;
import com.proyecto.vehiculos.config.AppSecurityProperties;
import com.proyecto.vehiculos.config.AuthConfig;
import com.proyecto.vehiculos.config.PasswordConfig;
import com.proyecto.vehiculos.config.SecurityConfig;
import com.proyecto.vehiculos.image.AdminVehicleImageController;   // NUEVO
import com.proyecto.vehiculos.image.VehicleImageService;           // NUEVO
import com.proyecto.vehiculos.user.Role;
import com.proyecto.vehiculos.user.User;
import com.proyecto.vehiculos.vehicle.AdminVehicleController;
import com.proyecto.vehiculos.vehicle.PublicVehicleController;
import com.proyecto.vehiculos.vehicle.VehicleService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import com.proyecto.vehiculos.image.ImageMapper;
import com.proyecto.vehiculos.storage.StorageService;
import org.mockito.ArgumentMatchers;
/**
 * Entorno común de las pruebas de seguridad: usa la configuración de seguridad REAL
 * (cadena de filtros, CSRF, roles) con los servicios simulados. No necesita base de datos.
 */
@SpringJUnitWebConfig(SecurityTestSupport.TestConfig.class)
abstract class SecurityTestSupport {

    protected static final String USUARIO = "admin";
    protected static final String CONTRASENA = "ContrasenaDePrueba123";

    @TestConfiguration
    @EnableWebMvc
    @Import({
            SecurityConfig.class,
            AuthConfig.class,
            PasswordConfig.class,
            AuthController.class,
            AdminVehicleController.class,
            AdminVehicleImageController.class,
            ImageMapper.class,
            PublicVehicleController.class,
            ApiExceptionHandler.class
    })
    static class TestConfig {

        @Bean
        AppSecurityProperties appSecurityProperties() {
            return new AppSecurityProperties(5, 15, 10, "", "");
        }

        @Bean
        VehicleService vehicleService() {
            return Mockito.mock(VehicleService.class);
        }

        @Bean
        VehicleImageService vehicleImageService() {
            return Mockito.mock(VehicleImageService.class);
        }

        @Bean
        UserDetailsService userDetailsService(PasswordEncoder encoder) {
            String hash = encoder.encode(CONTRASENA);
            // Objeto nuevo en cada consulta: Spring borra el hash del objeto después de autenticar.
            return username -> {
                if (USUARIO.equalsIgnoreCase(username)) {
                    return new AppUserDetails(new User(USUARIO, hash, Role.ADMIN));
                }
                throw new UsernameNotFoundException("Usuario no encontrado");
            };
        }
                //almacenamiento simulado que arma URLs predecibles
        @Bean
        StorageService storageService() {
            StorageService almacenamiento = Mockito.mock(StorageService.class);
            Mockito.when(almacenamiento.publicUrl(ArgumentMatchers.anyString()))
                    .thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
            return almacenamiento;
        }
    }

    @Autowired
    protected WebApplicationContext context;

    @Autowired
    protected VehicleService vehicleService;

    // NUEVO
    @Autowired
    protected VehicleImageService vehicleImageService;

    protected MockMvc mvc;

    @BeforeEach
    void prepararMvc() {
        Mockito.reset(vehicleService, vehicleImageService);   // NUEVO: se reinicia también el de fotos
        FilterChainProxy cadenaDeSeguridad =
                context.getBean("springSecurityFilterChain", FilterChainProxy.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(cadenaDeSeguridad).build();
    }

    /** Sesión HTTP de un usuario ya autenticado con el rol indicado. */
    protected static MockHttpSession sesion(Role rol) {
        AppUserDetails detalles = new AppUserDetails(new User("usuario-de-prueba", "hash", rol));
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                detalles, null, detalles.getAuthorities()));
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexto);
        return sesion;
    }

    /** Agrega un token CSRF válido (cookie y cabecera coinciden), como hace el frontend. */
    protected static RequestPostProcessor conCsrf() {
        return request -> {
            request.setCookies(new Cookie("XSRF-TOKEN", "token-de-prueba"));
            request.addHeader("X-XSRF-TOKEN", "token-de-prueba");
            return request;
        };
    }

    /** Hace que la petición parezca venir de otra dirección IP. */
    protected static RequestPostProcessor desdeIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}