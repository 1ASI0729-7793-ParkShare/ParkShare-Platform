package com.acme.parkshare.platform.iam.application.internal.commandservices;

import com.acme.parkshare.platform.iam.application.commandservices.UserCommandService;
import com.acme.parkshare.platform.iam.application.internal.outboundservices.acl.ExternalProfileService;
import com.acme.parkshare.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.acme.parkshare.platform.iam.application.internal.outboundservices.tokens.TokenService;
import com.acme.parkshare.platform.iam.domain.model.aggregates.User;
import com.acme.parkshare.platform.iam.application.commands.SignInCommand;
import com.acme.parkshare.platform.iam.application.commands.SignUpCommand;
import com.acme.parkshare.platform.iam.domain.repositories.RoleRepository;
import com.acme.parkshare.platform.iam.domain.repositories.UserRepository;
import com.acme.parkshare.platform.shared.application.result.ApplicationError;
import com.acme.parkshare.platform.shared.application.result.Result;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * User command service implementation.
 */
@Service
public class UserCommandServiceImpl implements UserCommandService {

    private final UserRepository userRepository;
    private final HashingService hashingService;
    private final TokenService tokenService;
    private final RoleRepository roleRepository;
    private final ExternalProfileService externalProfileService;

    public UserCommandServiceImpl(
            UserRepository userRepository,
            HashingService hashingService,
            TokenService tokenService,
            RoleRepository roleRepository,
            ExternalProfileService externalProfileService) {
        this.userRepository = userRepository;
        this.hashingService = hashingService;
        this.tokenService = tokenService;
        this.roleRepository = roleRepository;
        this.externalProfileService = externalProfileService;
    }

    @Override
    public Result<ImmutablePair<User, String>, ApplicationError> handle(SignInCommand command) {
        var user = userRepository.findByUsername(command.username());
        if (user.isEmpty()) {
            return Result.failure(new ApplicationError("INVALID_CREDENTIALS", "Invalid username or password"));
        }
        if (!hashingService.matches(command.password(), user.get().getPassword())) {
            return Result.failure(new ApplicationError("INVALID_CREDENTIALS", "Invalid username or password"));
        }
        var account = user.get();
        if (account.getProfileId() == null) {
            // Account created before profiles were linked: give it its own profile now.
            var profileId = externalProfileService.createProfileFor(account.getUsername());
            if (profileId.isPresent()) {
                account = userRepository.save(account.assignProfile(profileId.get()));
            }
        }
        if (account.getProfileId() != null) {
            externalProfileService.ensureDocuments(account.getProfileId());
        }
        var token = tokenService.generateToken(account.getUsername());
        return Result.success(ImmutablePair.of(account, token));
    }

    @Override
    @Transactional
    public Result<User, ApplicationError> handle(SignUpCommand command) {
        if (command == null || command.username() == null || command.username().isBlank()
                || command.password() == null || command.password().isBlank()) {
            return Result.failure(ApplicationError.validationError("credentials", "Username and password are required"));
        }
        if (userRepository.existsByUsername(command.username())) {
            return Result.failure(ApplicationError.conflict("User", "Username already exists"));
        }
        var requestedRoles = command.roles() == null || command.roles().isEmpty()
                ? java.util.List.of(com.acme.parkshare.platform.iam.domain.model.entities.Role.getDefaultRole())
                : command.roles();
        var roles = requestedRoles.stream()
                .map(role -> roleRepository.findByName(role.getName()))
                .toList();

        if (roles.stream().anyMatch(java.util.Optional::isEmpty)) {
            return Result.failure(ApplicationError.notFound("Role", "one or more role names"));
        }

        var resolvedRoles = roles.stream()
                .map(java.util.Optional::get)
                .toList();

        var profileId = externalProfileService.createProfileFor(command.username());
        if (profileId.isEmpty()) {
            return Result.failure(ApplicationError.validationError("profile", "The user profile could not be created"));
        }

        var user = new User(command.username(), hashingService.encode(command.password()), resolvedRoles);
        user.assignProfile(profileId.get());
        try {
            return Result.success(userRepository.save(user));
        } catch (DataIntegrityViolationException exception) {
            return Result.failure(ApplicationError.conflict("User", "Username already exists"));
        }
    }
}
