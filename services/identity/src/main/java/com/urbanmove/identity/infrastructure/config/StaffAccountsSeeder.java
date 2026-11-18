package com.urbanmove.identity.infrastructure.config;

import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.port.out.CredentialRepository;
import com.urbanmove.identity.domain.port.out.IdentityEventPublisher;
import com.urbanmove.identity.domain.port.out.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Crea al arrancar una cuenta de administración y otra de mantenimiento si no existen, para poder usar la app de
 * mantenimiento y dar de alta más personal. La contraseña viene de STAFF_DEFAULT_PASSWORD (valor de desarrollo
 * por defecto; en un despliegue real se define por entorno). Nunca se escribe la contraseña en los logs.
 */
@Component
public class StaffAccountsSeeder implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(StaffAccountsSeeder.class);

    private final CredentialRepository repository;
    private final PasswordHasher hasher;
    private final IdentityEventPublisher events;
    private final String adminEmail;
    private final String maintenanceEmail;
    private final String password;

    public StaffAccountsSeeder(CredentialRepository repository, PasswordHasher hasher, IdentityEventPublisher events,
                               @Value("${urbanmove.staff.admin-email}") String adminEmail,
                               @Value("${urbanmove.staff.maintenance-email}") String maintenanceEmail,
                               @Value("${urbanmove.staff.default-password}") String password) {
        this.repository = repository;
        this.hasher = hasher;
        this.events = events;
        this.adminEmail = adminEmail;
        this.maintenanceEmail = maintenanceEmail;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(adminEmail, Role.ADMIN, "Administración");
        seed(maintenanceEmail, Role.MAINTENANCE, "Equipo de mantenimiento");
    }

    private void seed(String email, Role role, String fullName) {
        if (repository.existsByEmail(email)) {
            return;
        }
        try {
            Credential saved = repository.save(Credential.register(email, hasher.hash(password), role));
            events.userRegistered(saved, fullName, null);
            LOG.info("Cuenta interna creada: {} ({})", email, role);
        } catch (RuntimeException e) {
            // No impide arrancar: se reintentará en el siguiente arranque.
            LOG.warn("No se pudo crear la cuenta interna {}: {}", email, e.getMessage());
        }
    }
}
