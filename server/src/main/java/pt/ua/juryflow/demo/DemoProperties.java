package pt.ua.juryflow.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings of the "demo" profile. The password comes from the DEMO_PASSWORD environment variable. */
@ConfigurationProperties("juryflow.demo")
public record DemoProperties(@DefaultValue("") String password) {
}
