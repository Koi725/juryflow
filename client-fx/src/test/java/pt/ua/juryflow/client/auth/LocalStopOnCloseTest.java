package pt.ua.juryflow.client.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.JuryFlowApp;

/** Closing the window still stops the local server. */
class LocalStopOnCloseTest {

    @AfterEach
    void restore() {
        JuryFlowApp.useServerStopper(null);
    }

    @Test
    void closingTheAppStopsTheServer() {
        AtomicInteger stopped = new AtomicInteger();
        JuryFlowApp.useServerStopper(stopped::incrementAndGet);
        new JuryFlowApp().stop();
        assertThat(stopped.get()).isEqualTo(1);
    }

    @Test
    void theDefaultStopperIsSafeWhenNothingWasStarted() {
        JuryFlowApp.useServerStopper(null);
        new JuryFlowApp().stop();
    }
}
