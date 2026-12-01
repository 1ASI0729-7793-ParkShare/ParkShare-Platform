package com.acme.parkshare.platform.iam.application.internal.outboundservices.acl;

import com.acme.parkshare.platform.profile.application.commandservices.ProfileCommandService;
import com.acme.parkshare.platform.profile.application.commands.CreateProfileCommand;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Anti-corruption adapter that talks to the profile context through its command service. */
@Service
public class ExternalProfileServiceImpl implements ExternalProfileService {

    private final ProfileCommandService profileCommandService;

    public ExternalProfileServiceImpl(ProfileCommandService profileCommandService) {
        this.profileCommandService = profileCommandService;
    }

    @Override
    public Optional<Long> createProfileFor(String fullName) {
        var result = profileCommandService.handle(new CreateProfileCommand(fullName, "", "", "sedan"));
        return result.toOptional().map(profile -> profile.getId());
    }
}
