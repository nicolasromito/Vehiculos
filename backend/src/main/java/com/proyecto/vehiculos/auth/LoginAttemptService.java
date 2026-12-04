package com.proyecto.vehiculos.auth;

import com.proyecto.vehiculos.config.AppSecurityProperties;
import com.proyecto.vehiculos.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final UserRepository users;
    private final AppSecurityProperties props;

    public LoginAttemptService(UserRepository users, AppSecurityProperties props) {
        this.users = users;
        this.props = props;
    }

    /** Suma un intento fallido; si llega al máximo, bloquea la cuenta. Si el usuario no existe, no hace nada. */
    @Transactional
    public void registrarFallo(String username) {
        users.findWithLockByUsernameIgnoreCase(username).ifPresent(user -> {
            int intentos = user.getFailedAttempts() + 1;
            if (intentos >= props.maxFailedAttempts()) {
                user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(props.lockMinutes())));
                user.setFailedAttempts(0);
                log.warn("Cuenta bloqueada por {} minutos tras demasiados intentos fallidos", props.lockMinutes());
            } else {
                user.setFailedAttempts(intentos);
            }
        });
    }

    /** Un login correcto reinicia el contador y limpia cualquier bloqueo vencido. */
    @Transactional
    public void registrarExito(String username) {
        users.findWithLockByUsernameIgnoreCase(username).ifPresent(user -> {
            if (user.getFailedAttempts() != 0 || user.getLockedUntil() != null) {
                user.setFailedAttempts(0);
                user.setLockedUntil(null);
            }
        });
    }
}