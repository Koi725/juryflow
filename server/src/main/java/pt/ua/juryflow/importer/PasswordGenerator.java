package pt.ua.juryflow.importer;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Random initial passwords for imported accounts. Avoids look-alike characters (0/O, 1/l/I). */
@Component
class PasswordGenerator {

    static final int LENGTH = 12;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final SecureRandom random = new SecureRandom();

    String generate() {
        StringBuilder password = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
