package pt.ua.juryflow.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Browser origins allowed to call the API. The desktop app sends exactly "app://juryflow". */
@ConfigurationProperties("juryflow.cors")
public record CorsProperties(@DefaultValue({"http://localhost:3000", "app://juryflow"}) List<String> allowedOrigins) {
}
