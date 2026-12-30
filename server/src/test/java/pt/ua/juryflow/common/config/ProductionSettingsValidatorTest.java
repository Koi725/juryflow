package pt.ua.juryflow.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class ProductionSettingsValidatorTest {

    private static final String STRONG_SECRET = "k3Jx9-Qp2vLm8Zr4Tn7Wd1Fh6Bs0Yc5A";
    private static final String STRONG_PASSWORD = "Vx7!mQ2#pL9zRt4";

    private static MockEnvironment env(String secret, String password, String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        if (secret != null) {
            env.setProperty(ProductionSettingsValidator.TOKEN_SECRET_KEY, secret);
        }
        if (password != null) {
            env.setProperty(ProductionSettingsValidator.ADMIN_PASSWORD_KEY, password);
        }
        return env;
    }

    private static ProductionSettingsValidator validator(MockEnvironment env) {
        return new ProductionSettingsValidator(env);
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "production"})
    void passesWithStrongSettings(String profile) {
        assertThatCode(() -> validator(env(STRONG_SECRET, STRONG_PASSWORD, profile)).validate())
                .doesNotThrowAnyException();
    }

    @Test
    void missingTokenSecretFails() {
        assertThatThrownBy(() -> validator(env(null, STRONG_PASSWORD, "prod")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TOKEN_SECRET")
                .hasMessageContaining("missing");
    }

    @Test
    void blankTokenSecretFails() {
        assertThat(validator(env("   ", STRONG_PASSWORD, "prod")).problems()).hasSize(1);
    }

    @Test
    void shortTokenSecretFails() {
        assertThatThrownBy(() -> validator(env("Ab3$xY9", STRONG_PASSWORD, "production")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("too short");
    }

    @ParameterizedTest
    @ValueSource(strings = {"changeme", "secret", "password", "changemechangemechangemechangeme",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "PASSWORDPASSWORDPASSWORDPASSWORD"})
    void weakTokenSecretFails(String secret) {
        assertThat(validator(env(secret, STRONG_PASSWORD, "prod")).problems()).hasSize(1);
    }

    @Test
    void missingAdminPasswordFails() {
        assertThatThrownBy(() -> validator(env(STRONG_SECRET, null, "prod")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD")
                .hasMessageContaining("missing");
    }

    @Test
    void shortAdminPasswordFails() {
        assertThat(validator(env(STRONG_SECRET, "Short1!", "prod")).problems()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"changeme", "password", "administrator", "1234567890", "passwordpassword"})
    void weakAdminPasswordFails(String password) {
        assertThat(validator(env(STRONG_SECRET, password, "prod")).problems()).hasSize(1);
    }

    @Test
    void productionTogetherWithDemoFails() {
        assertThatThrownBy(() -> validator(env(STRONG_SECRET, STRONG_PASSWORD, "prod", "demo")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("demo");
    }

    @Test
    void allProblemsAreListedTogetherWithoutValues() {
        assertThatThrownBy(() -> validator(env("secret", "password", "prod", "demo")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("demo")
                .hasMessageContaining("TOKEN_SECRET")
                .hasMessageContaining("ADMIN_PASSWORD");
    }

    @Test
    void nonProductionProfilesAreNotValidated() {
        assertThatCode(() -> validator(env(null, null)).validate()).doesNotThrowAnyException();
        assertThatCode(() -> validator(env("secret", "x", "demo")).validate()).doesNotThrowAnyException();
        assertThatCode(() -> validator(env(null, null, "test")).validate()).doesNotThrowAnyException();
        assertThat(validator(env(null, null, "demo")).isProduction()).isFalse();
    }
}
