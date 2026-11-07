package pt.ua.juryflow.deliverable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import pt.ua.juryflow.milestone.MilestoneType;

/** Read-only view of a deliverable version without the file bytes. */
@Entity
@Immutable
@Table(name = "deliverables")
public class Deliverable {

    @Id
    private Long id;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "milestone_id")
    private Long milestoneId;

    @Enumerated(EnumType.STRING)
    private MilestoneType kind;

    private int version;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "size_bytes")
    private long sizeBytes;

    private String sha256;

    private String notes;

    private boolean late;

    @Column(name = "submitted_by")
    private Long submittedBy;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    protected Deliverable() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getMilestoneId() {
        return milestoneId;
    }

    public MilestoneType getKind() {
        return kind;
    }

    public int getVersion() {
        return version;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256() {
        return sha256;
    }

    public String getNotes() {
        return notes;
    }

    public boolean isLate() {
        return late;
    }

    public Long getSubmittedBy() {
        return submittedBy;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
