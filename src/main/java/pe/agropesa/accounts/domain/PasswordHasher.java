package pe.agropesa.accounts.domain;

/** Port: hashes and checks passwords. The domain does not know the algorithm (BCrypt in infrastructure). */
public interface PasswordHasher {

    /**
     * @param rawPassword password typed by the user
     * @return the hash to store
     */
    String hash(String rawPassword);

    /**
     * @param rawPassword password typed by the user
     * @param hash        stored hash
     * @return {@code true} when the password matches the hash
     */
    boolean matches(String rawPassword, String hash);
}
