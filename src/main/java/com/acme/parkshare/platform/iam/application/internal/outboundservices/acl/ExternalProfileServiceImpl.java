package com.acme.parkshare.platform.iam.application.internal.outboundservices.acl;

import com.acme.parkshare.platform.profile.application.commandservices.ProfileCommandService;
import com.acme.parkshare.platform.profile.application.commandservices.VerificationDocumentCommandService;
import com.acme.parkshare.platform.profile.application.commands.CreateProfileCommand;
import com.acme.parkshare.platform.profile.application.commands.CreateVerificationDocumentCommand;
import com.acme.parkshare.platform.profile.domain.repositories.VerificationDocumentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/** Anti-corruption adapter that talks to the profile context through its command service. */
@Service
public class ExternalProfileServiceImpl implements ExternalProfileService {

    private static final List<String> DOCUMENT_TYPES =
            List.of("national-id", "driver-license", "vehicle-registration");

    private final ProfileCommandService profileCommandService;
    private final VerificationDocumentCommandService documentCommandService;
    private final VerificationDocumentRepository documentRepository;

    public ExternalProfileServiceImpl(ProfileCommandService profileCommandService,
                                      VerificationDocumentCommandService documentCommandService,
                                      VerificationDocumentRepository documentRepository) {
        this.profileCommandService = profileCommandService;
        this.documentCommandService = documentCommandService;
        this.documentRepository = documentRepository;
    }

    @Override
    public Optional<Long> createProfileFor(String fullName) {
        var result = profileCommandService.handle(new CreateProfileCommand(fullName, "", "", "sedan"));
        var profileId = result.toOptional().map(profile -> profile.getId());
        profileId.ifPresent(this::ensureDocuments);
        return profileId;
    }

    @Override
    public void ensureDocuments(Long profileId) {
        if (profileId == null || !documentRepository.findAllByProfileId(profileId).isEmpty()) {
            return;
        }
        DOCUMENT_TYPES.forEach(type ->
                documentCommandService.handle(new CreateVerificationDocumentCommand(profileId, type, null)));
    }
}
