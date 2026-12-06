package pe.agropesa.accounts.domain;

/**
 * Anti-corruption layer port: the domain asks "verify this token" and gets an {@link ExternalIdentity}
 * without knowing Google's claims or token format.
 */
public interface ExternalIdentityVerifier {

    /**
     * @param token ID token issued by the provider
     * @return the verified identity
     * @throws InvalidCredentialsException when the token is invalid or expired
     */
    ExternalIdentity verify(String token);

    /** @return {@code true} when the integration has its client id configured */
    boolean isConfigured();
}
