package pt.ua.juryflow.client.common.text;

import com.fasterxml.jackson.core.type.TypeReference;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import pt.ua.juryflow.client.common.api.Json;

/** Reads the JSON copy files under resources text/ (help, statuses, error messages). */
final class TextResources {

    private TextResources() {
    }

    static <T> T read(String name, TypeReference<T> type) {
        try (InputStream in = TextResources.class.getResourceAsStream("/pt/ua/juryflow/client/text/" + name)) {
            if (in == null) {
                throw new IllegalStateException("Missing text resource " + name);
            }
            return Json.mapper().readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read text resource " + name, e);
        }
    }
}
