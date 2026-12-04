package com.proyecto.vehiculos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record AppSecurityProperties(
        int maxFailedAttempts,
        int lockMinutes,
        int loginRateLimitPerMinute,
        String adminUsername,
        String adminPassword) {

    // El toString automático de un record mostraría la contraseña; lo reemplazamos.
    @Override
    public String toString() {
        return "AppSecurityProperties[maxFailedAttempts=" + maxFailedAttempts
                + ", lockMinutes=" + lockMinutes
                + ", loginRateLimitPerMinute=" + loginRateLimitPerMinute + "]";
    }
}