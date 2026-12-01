package com.acme.parkshare.platform.iam.interfaces.rest.resources;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Resource returned after successful authentication.
 *
 * <p>Contains the authenticated user identifier, username, and the bearer token to be used in
 * subsequent API calls.</p>
 */
@Schema(
    name = "AuthenticatedUserResponse",
    description = "Authenticated user information with JWT token",
    example = "{\"id\": 1, \"username\": \"john.doe\", \"roles\": [\"ROLE_DRIVER\"], \"profileId\": 1, \"token\": \"eyJhbGciOiJIUzI1NiIs...\"}"
)
public record AuthenticatedUserResource(
    @Schema(description = "User unique identifier", example = "1")
    Long id,

    @Schema(description = "User username", example = "john.doe")
    String username,

    @Schema(description = "JWT Bearer token for authentication", example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...")
    String token,

    @Schema(description = "Roles assigned to the user", example = "[\"ROLE_DRIVER\"]")
    List<String> roles,

    @Schema(description = "Profile (driver/owner data) linked to the account", example = "1")
    Long profileId
) {
}
