package pt.ua.juryflow.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PasswordGeneratorTest {

    private final PasswordGenerator generator = new PasswordGenerator();

    @Test
    void generatesLongPasswordsWithoutLookAlikeCharacters() {
        for (int i = 0; i < 200; i++) {
            assertThat(generator.generate())
                    .hasSize(PasswordGenerator.LENGTH)
                    .matches("[A-HJ-NP-Za-km-z2-9]+");
        }
    }

    @Test
    void generatedPasswordsDiffer() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            seen.add(generator.generate());
        }
        assertThat(seen).hasSize(100);
    }
}
