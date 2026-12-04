package com.proyecto.vehiculos.auth;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationEventsListener {

    private final LoginAttemptService attempts;

    public AuthenticationEventsListener(LoginAttemptService attempts) {
        this.attempts = attempts;
    }

    @EventListener
    public void alFallar(AuthenticationFailureBadCredentialsEvent event) {
        attempts.registrarFallo(event.getAuthentication().getName());
    }

    @EventListener
    public void alAutenticar(AuthenticationSuccessEvent event) {
        attempts.registrarExito(event.getAuthentication().getName());
    }
}