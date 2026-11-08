package pt.ua.juryflow.audit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** How long login audit rows are kept ({@code AUDIT_RETENTION_DAYS}). */
@ConfigurationProperties("juryflow.audit")
public record AuditProperties(@DefaultValue("365") int retentionDays) {

    public AuditProperties {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("juryflow.audit.retention-days (AUDIT_RETENTION_DAYS) must be at least 1");
        }
    }
}
