package pt.ua.juryflow.deliverable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import pt.ua.juryflow.milestone.MilestoneType;

/**
 * The stored file of one deliverable version, including its bytes. Used to write and to download; lists use the
 * lightweight {@link Deliverable} view of the same table so that file contents are never loaded by accident.
 * Versions are never changed: replacing a deliverable adds a row with the next version number.
 */
@Entity
@Table(name = "deliverables")
public class DeliverableFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private Long projectId;

    @Column(name = "milestone_id", updatable = false)
    private Long milestoneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private MilestoneType kind;

    @Column(nullable = false, updatable = false)
    private int version;

    @Column(name = "file_name", nullable = false, updatable = false, length = 255)
    private String fileName;

    @Column(name = "content_type", nullable = false, updatable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(nullable = false, updatable = false, length = 64)
    private String sha256;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false, updatable = false, columnDefinition = "bytea")
    private byte[] content;

    @Column(nullable = false, updatable = false, length = 500)
    private String notes;

    @Column(nullable = false, updatable = false)
    private boolean late;

    @Column(name = "submitted_by", nullable = false, updatable = false)
    private Long submittedBy;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    protected DeliverableFile() {
        // required by JPA
    }

    DeliverableFile(
            Long projectId,
            Long milestoneId,
            MilestoneType kind,
            int version,
            String fileName,
            String contentType,
            byte[] content,
            String sha256,
            String notes,
            boolean late,
            Long submittedBy,
            Instant submittedAt) {
        this.projectId = projectId;
        this.milestoneId = milestoneId;
        this.kind = kind;
        this.version = version;
        this.fileName = fileName;
        this.contentType = contentType;
        this.content = content;
        this.sizeBytes = content.length;
        this.sha256 = sha256;
        this.notes = notes;
        this.late = late;
        this.submittedBy = submittedBy;
        this.submittedAt = submittedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getContent() {
        return content;
    }
}
