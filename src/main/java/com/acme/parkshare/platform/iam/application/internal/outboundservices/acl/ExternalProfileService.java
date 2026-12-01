package com.acme.parkshare.platform.iam.application.internal.outboundservices.acl;

import java.util.Optional;

/**
 * Outbound port of the IAM context towards the profile context.
 * Creates the profile that backs a newly registered account.
 */
public interface ExternalProfileService {

    /**
     * Creates an empty profile for a new account.
     *
     * @param fullName display name of the profile (the username at sign-up time)
     * @return the id of the created profile, or empty when it could not be created
     */
    Optional<Long> createProfileFor(String fullName);
}
