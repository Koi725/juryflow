package pt.ua.juryflow.demo;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class DemoDataSeederTest {

    private DemoDataSeeder seederWithPassword(String password) {
        // Dependencies are never reached: the seeder refuses to start without a usable password first.
        return new DemoDataSeeder(new DemoProperties(password), null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void refusesToRunWithoutADemoPassword() {
        assertThatThrownBy(() -> seederWithPassword("").run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DEMO_PASSWORD");
    }

    @Test
    void refusesAShortDemoPassword() {
        assertThatThrownBy(() -> seederWithPassword("short").run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class);
    }
}
