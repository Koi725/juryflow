package pt.ua.juryflow.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class ProductionSettingsValidatorTest {

    private static final String STRONG_PASSWORD = "Vx7!mQ2#pL9zRt4";

    private static MockEnvironment env(String password, String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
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
    void passesWithAStrongAdminPassword(String profile) {
        assertThatCode(() -> validator(env(STRONG_PASSWORD, profile)).validate()).doesNotThrowAnyException();
    }

    @Test
    void passesWithoutAnAdminPasswordOnceTheFirstAdminExists() {
        assertThatCode(() -> validator(env(null, "prod")).validate()).doesNotThrowAnyException();
        assertThatCode(() -> validator(env("   ", "prod")).validate()).doesNotThrowAnyException();
    }

    @Test
    void shortAdminPasswordFails() {
        assertThatThrownBy(() -> validator(env("Short1!", "prod")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_PASSWORD")
                .hasMessageContaining("too short");
    }

    @ParameterizedTest
    @ValueSource(strings = {"changeme", "password", "administrator", "1234567890", "passwordpassword"})
    void weakAdminPasswordFails(String password) {
        assertThat(validator(env(password, "prod")).problems()).hasSize(1);
    }

    @Test
    void productionTogetherWithDemoFails() {
        assertThatThrownBy(() -> validator(env(STRONG_PASSWORD, "prod", "demo")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("demo");
    }

    @Test
    void allProblemsAreListedTogetherWithoutValues() {
        assertThatThrownBy(() -> validator(env("password", "prod", "demo")).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("demo")
                .hasMessageContaining("ADMIN_PASSWORD");
    }

    @Test
    void nonProductionProfilesAreNotValidated() {
        assertThatCode(() -> validator(env(null)).validate()).doesNotThrowAnyException();
        assertThatCode(() -> validator(env("x", "demo")).validate()).doesNotThrowAnyException();
        assertThatCode(() -> validator(env(null, "test")).validate()).doesNotThrowAnyException();
        assertThat(validator(env(null, "demo")).isProduction()).isFalse();
    }
}
