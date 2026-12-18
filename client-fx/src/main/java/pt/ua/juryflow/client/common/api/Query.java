package pt.ua.juryflow.client.common.api;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds a path with an encoded query string; empty values are left out. */
public final class Query {

    private final String path;
    private final Map<String, String> params = new LinkedHashMap<>();

    private Query(String path) {
        this.path = path;
    }

    public static Query path(String path) {
        return new Query(path);
    }

    public Query param(String name, Object value) {
        if (value != null && !value.toString().isEmpty()) {
            params.put(name, value.toString());
        }
        return this;
    }

    public String build() {
        if (params.isEmpty()) {
            return path;
        }
        return path + "?" + params.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
