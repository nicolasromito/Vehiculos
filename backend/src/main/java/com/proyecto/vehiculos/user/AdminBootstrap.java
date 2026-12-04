package com.proyecto.vehiculos.user;

import com.proyecto.vehiculos.config.AppSecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private static final Pattern USERNAME_VALIDO = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final int PASSWORD_MIN = 16;
    private static final int PASSWORD_MAX = 128;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AppSecurityProperties props;

    public AdminBootstrap(UserRepository users, PasswordEncoder encoder, AppSecurityProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = props.adminUsername();
        String password = props.adminPassword();

        if (esVacio(username) || esVacio(password)) {
            log.info("Sin credenciales de administrador inicial en el entorno: no se crea ningún usuario");
            return;
        }

        if (users.existsByRole(Role.ADMIN)) {
            log.info("Ya existe un administrador: se ignoran ADMIN_USERNAME y ADMIN_PASSWORD");
            return;
        }

        String usuario = username.trim();
        if (!USERNAME_VALIDO.matcher(usuario).matches()) {
            throw new IllegalStateException(
                    "ADMIN_USERNAME inválido: usar de 3 a 50 caracteres entre letras, números, punto, guion y guion bajo");
        }
        if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD inválida: debe tener entre " + PASSWORD_MIN + " y " + PASSWORD_MAX + " caracteres");
        }

        try {
            users.save(new User(usuario, encoder.encode(password), Role.ADMIN));
            log.info("Administrador inicial creado: {}", usuario);
        } catch (DataIntegrityViolationException e) {
            // El índice único de la base impide un segundo ADMIN (por ejemplo, dos instancias arrancando a la vez)
            log.info("El administrador ya fue creado por otro proceso");
        }
    }

    private static boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }
}