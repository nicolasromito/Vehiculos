package com.proyecto.vehiculos.audit;

import com.proyecto.vehiculos.auth.AppUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    /** Largo de la columna ip_address (alcanza para una dirección IPv6). */
    private static final int LARGO_MAXIMO_IP = 45;

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /**
     * Registra una operación del usuario autenticado. Exige una transacción abierta (MANDATORY):
     * el registro se confirma o se deshace junto con la operación auditada.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(AuditAction accion, String tipoEntidad, Long idEntidad) {
        repository.save(new AuditLog(usuarioActual(), accion.name(), tipoEntidad, idEntidad, ipActual()));
    }

    private static Long usuarioActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof AppUserDetails usuario) {
            return usuario.getId();
        }
        return null;
    }

    private static String ipActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            String ip = atributos.getRequest().getRemoteAddr();
            if (ip != null && ip.length() > LARGO_MAXIMO_IP) {
                return ip.substring(0, LARGO_MAXIMO_IP);
            }
            return ip;
        }
        return null;
    }
}