package com.acme.parkshare.platform.shared.infrastructure.seed;

import com.acme.parkshare.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.acme.parkshare.platform.iam.domain.model.aggregates.User;
import com.acme.parkshare.platform.iam.domain.model.valueobjects.Roles;
import com.acme.parkshare.platform.iam.domain.repositories.RoleRepository;
import com.acme.parkshare.platform.iam.domain.repositories.UserRepository;
import com.acme.parkshare.platform.profile.application.commandservices.ProfileCommandService;
import com.acme.parkshare.platform.profile.application.commands.CreateProfileCommand;
import com.acme.parkshare.platform.profile.domain.repositories.ProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds IAM accounts after roles (order 1) and demo profiles (order 2) exist.
 * <ul>
 *   <li>Demo accounts linked to the demo profiles (only when {@code app.seed.enabled=true}):
 *   {@code carlos.mendoza} (owner, profile 1) and {@code mateo.silva} (driver, profile 2).</li>
 *   <li>An ADMIN account when {@code IAM_ADMIN_USERNAME} and {@code IAM_ADMIN_PASSWORD} are set.</li>
 * </ul>
 */
@Slf4j
@Component
public class IamDataSeeder {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final HashingService hashingService;
    private final ProfileRepository profileRepository;
    private final ProfileCommandService profileCommandService;
    private final boolean seedEnabled;
    private final String demoPassword;
    private final String adminUsername;
    private final String adminPassword;

    public IamDataSeeder(UserRepository userRepository,
                         RoleRepository roleRepository,
                         HashingService hashingService,
                         ProfileRepository profileRepository,
                         ProfileCommandService profileCommandService,
                         @Value("${app.seed.enabled:false}") boolean seedEnabled,
                         @Value("${app.seed.demo-password:ParkShare123}") String demoPassword,
                         @Value("${app.iam.admin.username:}") String adminUsername,
                         @Value("${app.iam.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.hashingService = hashingService;
        this.profileRepository = profileRepository;
        this.profileCommandService = profileCommandService;
        this.seedEnabled = seedEnabled;
        this.demoPassword = demoPassword;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @EventListener
    @Order(3)
    public void on(ApplicationReadyEvent event) {
        if (seedEnabled) {
            seedUser("carlos.mendoza", demoPassword, Roles.ROLE_OWNER, 1L);
            seedUser("mateo.silva", demoPassword, Roles.ROLE_DRIVER, 2L);
        }
        if (!adminUsername.isBlank() && !adminPassword.isBlank()) {
            seedAdmin();
        }
    }

    private void seedAdmin() {
        if (userRepository.existsByUsername(adminUsername)) {
            return;
        }
        var created = profileCommandService.handle(new CreateProfileCommand("Administrador", "", "", "sedan"));
        var profileId = created.toOptional().map(profile -> profile.getId());
        if (profileId.isEmpty()) {
            log.warn("Admin account not created: its profile could not be created");
            return;
        }
        seedUser(adminUsername, adminPassword, Roles.ROLE_ADMIN, profileId.get());
    }

    private void seedUser(String username, String password, Roles role, Long profileId) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        if (profileRepository.findById(profileId).isEmpty()) {
            log.warn("Account {} not created: profile {} does not exist", username, profileId);
            return;
        }
        var roleEntity = roleRepository.findByName(role);
        if (roleEntity.isEmpty()) {
            log.warn("Account {} not created: role {} is not seeded", username, role);
            return;
        }
        var user = new User(username, hashingService.encode(password), List.of(roleEntity.get()));
        user.assignProfile(profileId);
        userRepository.save(user);
        log.info("Seeded {} account {}", role, username);
    }
}
