package com.proyecto.vehiculos.auth;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Limita los intentos de login por IP. Solo actúa sobre POST /api/auth/login.
 * No es un @Component a propósito: se agrega a la cadena de seguridad en SecurityConfig,
 * para que corra antes que las demás verificaciones.
 */
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimitFilter.class);

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final long INACTIVIDAD_PARA_LIMPIAR_MS = Duration.ofMinutes(10).toMillis();
    private static final long LIMPIEZA_CADA_MS = Duration.ofMinutes(1).toMillis();

    private static final class Entrada {
        final Bucket bucket;
        volatile long ultimoUsoMs;

        Entrada(Bucket bucket) {
            this.bucket = bucket;
        }
    }

    private final int limitePorMinuto;
    private final ConcurrentHashMap<String, Entrada> entradas = new ConcurrentHashMap<>();
    private volatile long ultimaLimpiezaMs = System.currentTimeMillis();

    public LoginRateLimitFilter(int limitePorMinuto) {
        this.limitePorMinuto = limitePorMinuto;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod()) && LOGIN_PATH.equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long ahora = System.currentTimeMillis();
        limpiarSiCorresponde(ahora);

        String ip = request.getRemoteAddr();
        Entrada entrada = entradas.computeIfAbsent(ip, k -> new Entrada(nuevoBucket()));
        entrada.ultimoUsoMs = ahora;

        ConsumptionProbe resultado = entrada.bucket.tryConsumeAndReturnRemaining(1);
        if (resultado.isConsumed()) {
            chain.doFilter(request, response);
            return;
        }

        long segundos = TimeUnit.NANOSECONDS.toSeconds(resultado.getNanosToWaitForRefill()) + 1;
        log.debug("Límite de intentos de login superado para una IP");
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(segundos));
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"Demasiados intentos. Intentá de nuevo en unos minutos.\"}");
    }

    private Bucket nuevoBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(limitePorMinuto)
                        .refillGreedy(limitePorMinuto, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    /** Borra las IP que no intentaron nada en un buen rato, para que el mapa no crezca sin límite. */
    private void limpiarSiCorresponde(long ahora) {
        if (ahora - ultimaLimpiezaMs < LIMPIEZA_CADA_MS) {
            return;
        }
        ultimaLimpiezaMs = ahora;
        long limite = ahora - INACTIVIDAD_PARA_LIMPIAR_MS;
        entradas.entrySet().removeIf(e -> e.getValue().ultimoUsoMs < limite);
    }
}