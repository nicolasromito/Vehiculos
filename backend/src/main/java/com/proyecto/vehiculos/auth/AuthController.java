package com.proyecto.vehiculos.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 128) String password) {

        // Evita que la contraseña aparezca si alguien imprime el objeto en un log.
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + "]";
        }
    }

    public record UserInfoResponse(String username, String role) {
    }

    public record CsrfResponse(String headerName, String token) {
    }

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          CsrfTokenRepository csrfTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    /** Entrega el token CSRF; al pedirlo, Spring también lo deja en la cookie XSRF-TOKEN. */
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<Object> login(@Valid @RequestBody LoginRequest body,
                                        HttpServletRequest request,
                                        HttpServletResponse response) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(body.username().trim(), body.password()));

            // Anti session fixation: si ya había una sesión, se le cambia el identificador.
            if (request.getSession(false) != null) {
                request.changeSessionId();
            }

            SecurityContext context = contextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            contextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            // Se renueva el token CSRF al iniciar sesión.
            CsrfToken nuevoToken = csrfTokenRepository.generateToken(request);
            csrfTokenRepository.saveToken(nuevoToken, request, response);

            return ResponseEntity.ok(aRespuesta((AppUserDetails) authentication.getPrincipal()));
        } catch (AuthenticationException e) {
            // Mismo mensaje para usuario inexistente, contraseña incorrecta, cuenta bloqueada o deshabilitada.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Credenciales inválidas o cuenta bloqueada temporalmente"));
        }
    }

    @GetMapping("/me")
    public UserInfoResponse me(@AuthenticationPrincipal AppUserDetails user) {
        return aRespuesta(user);
    }

    private static UserInfoResponse aRespuesta(AppUserDetails user) {
        String rol = user.getAuthorities().stream()
                .findFirst()
                .map(GrantedAuthority::getAuthority)
                .map(autoridad -> autoridad.replaceFirst("^ROLE_", ""))
                .orElse("");
        return new UserInfoResponse(user.getUsername(), rol);
    }
}