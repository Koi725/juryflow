package pt.ua.juryflow.client.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ServerAddressTest {

    @Test
    void httpsIsAcceptedWithoutWarning() {
        ServerAddress address = ServerAddress.parse("  https://juryflow.example.com/  ");
        assertThat(address.url()).isEqualTo("https://juryflow.example.com");
        assertThat(address.needsWarning()).isFalse();
        assertThat(ServerAddress.parse("HTTPS://juryflow.example.com:8443").needsWarning()).isFalse();
    }

    @Test
    void plainHttpIsFineOnThisComputer() {
        assertThat(ServerAddress.parse("http://localhost:8080").needsWarning()).isFalse();
        assertThat(ServerAddress.parse("http://127.0.0.1:8080/").url()).isEqualTo("http://127.0.0.1:8080");
        assertThat(ServerAddress.parse("http://[::1]:8080").needsWarning()).isFalse();
    }

    @Test
    void plainHttpToAnotherComputerNeedsAWarning() {
        assertThat(ServerAddress.parse("http://example.com").needsWarning()).isTrue();
        assertThat(ServerAddress.parse("http://192.168.1.20:8080").needsWarning()).isTrue();
        assertThat(ServerAddress.parse("http://localhost.example.com").needsWarning()).isTrue();
        assertThat(ServerAddress.WARNING).contains("https");
    }

    @Test
    void otherSchemesAndBlankAreRejectedInPlainWords() {
        for (String bad : new String[] {"ftp://example.com", "juryflow.example.com", "", "   ", null, "https://", "http://bad host"}) {
            assertThatThrownBy(() -> ServerAddress.parse(bad)).isInstanceOf(ConfigException.class)
                    .satisfies(e -> assertThat(e.getMessage()).isNotBlank().doesNotContain("Exception"));
        }
    }
}
