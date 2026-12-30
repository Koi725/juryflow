package pt.ua.juryflow.client.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import javax.net.ssl.SSLHandshakeException;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.client.common.config.ConfigException;
import pt.ua.juryflow.client.local.StartupProblem.Kind;

class StartupProblemTest {

    private static final String TECHNICAL = "Exception: org.postgresql jdbc:postgresql localhost:5432 /Users/x/server.jar server.log";

    private static void assertPlain(StartupProblem p) {
        for (String text : List.of(p.title(), p.advice(), p.message())) {
            assertThat(text).isNotBlank().doesNotContain("Exception").doesNotContain("java.").doesNotContain("org.")
                    .doesNotContain("\tat ").doesNotContain("Caused by").doesNotContain("jdbc").doesNotContain(".jar")
                    .doesNotContain("HTTP ");
            assertThat(text).doesNotContainPattern("\\b[a-z]+\\.[a-z]+\\.[A-Z]\\w+");
        }
    }

    @Test
    void serverDownFromRefusedConnectionOrDeadProcess() {
        assertThat(StartupProblem.from(new ConnectException("Connection refused: " + TECHNICAL)).kind()).isEqualTo(Kind.SERVER_DOWN);
        assertThat(StartupProblem.from(new LocalServerException("The server stopped during startup", Kind.SERVER_DOWN)).kind())
                .isEqualTo(Kind.SERVER_DOWN);
        assertPlain(StartupProblem.from(new ConnectException(TECHNICAL)));
    }

    @Test
    void databaseDownFromTheLogOfTheDeadServer() {
        assertThat(StartupProblem.fromLog("Connection to localhost:5432 refused")).isEqualTo(Kind.DATABASE_DOWN);
        assertThat(StartupProblem.fromLog("FATAL: password authentication failed for user")).isEqualTo(Kind.DATABASE_DOWN);
        assertThat(StartupProblem.fromLog("FATAL: database \"juryflow\" does not exist")).isEqualTo(Kind.DATABASE_DOWN);
        assertThat(StartupProblem.fromLog("something else")).isNull();
        StartupProblem p = StartupProblem.from(new LocalServerException(TECHNICAL, Kind.DATABASE_DOWN));
        assertThat(p.kind()).isEqualTo(Kind.DATABASE_DOWN);
        assertPlain(p);
    }

    @Test
    void wrongAddressFromUnknownHostBadUriOrCertificate() {
        assertThat(StartupProblem.from(new UnknownHostException("nope.example")).kind()).isEqualTo(Kind.WRONG_ADDRESS);
        assertThat(StartupProblem.from(new IllegalArgumentException("Illegal character in authority")).kind()).isEqualTo(Kind.WRONG_ADDRESS);
        assertThat(StartupProblem.from(new SSLHandshakeException("PKIX path building failed")).kind()).isEqualTo(Kind.WRONG_ADDRESS);
        assertPlain(StartupProblem.from(new UnknownHostException(TECHNICAL)));
    }

    @Test
    void timeoutFromHttpTimeoutOrLocalStartup() {
        assertThat(StartupProblem.from(new HttpTimeoutException("request timed out")).kind()).isEqualTo(Kind.TIMEOUT);
        assertThat(StartupProblem.from(new LocalServerException("did not answer within 5 seconds", Kind.TIMEOUT)).kind())
                .isEqualTo(Kind.TIMEOUT);
        assertPlain(StartupProblem.from(new HttpTimeoutException(TECHNICAL)));
    }

    @Test
    void causeChainIsFollowed() {
        assertThat(StartupProblem.from(new RuntimeException("wrapper", new ConnectException("x"))).kind()).isEqualTo(Kind.SERVER_DOWN);
    }

    @Test
    void configProblemsAndUnknownFailuresAreStillPlain() {
        StartupProblem config = StartupProblem.from(new ConfigException("local.port must be a number: " + TECHNICAL));
        assertThat(config.kind()).isEqualTo(Kind.SETTINGS);
        assertPlain(config);
        StartupProblem other = StartupProblem.from(new IllegalStateException(TECHNICAL));
        assertThat(other.kind()).isEqualTo(Kind.OTHER);
        assertPlain(other);
        assertThat(StartupProblem.from(new LocalServerException("plain text only")).kind()).isEqualTo(Kind.OTHER);
    }

    @Test
    void everyKindHasPlainWording() {
        for (Kind kind : Kind.values()) {
            StartupProblem p = StartupProblem.of(kind);
            assertThat(p.kind()).isEqualTo(kind);
            assertPlain(p);
        }
    }

    @Test
    void probeReasonsMapToKinds() {
        assertThat(StartupProblem.fromProbe("HttpConnectTimeoutException: x")).isEqualTo(Kind.TIMEOUT);
        assertThat(StartupProblem.fromProbe("UnknownHostException: x")).isEqualTo(Kind.WRONG_ADDRESS);
        assertThat(StartupProblem.fromProbe("ConnectException: refused")).isEqualTo(Kind.SERVER_DOWN);
        assertThat(StartupProblem.fromProbe(null)).isEqualTo(Kind.SERVER_DOWN);
    }
}
