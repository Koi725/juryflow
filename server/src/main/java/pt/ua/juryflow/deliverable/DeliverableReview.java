package pt.ua.juryflow.deliverable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import pt.ua.juryflow.user.User;

/** A supervisor's acknowledgement or comment on one deliverable version. */
@Entity
@Table(name = "deliverable_reviews")
public class DeliverableReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deliverable_id", nullable = false, updatable = false)
    private Long deliverableId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(nullable = false, updatable = false)
    private boolean acknowledged;

    @Column(updatable = false, length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DeliverableReview() {
        // required by JPA
    }

    private DeliverableReview(Long deliverableId, User author, boolean acknowledged, String comment, Instant at) {
        this.deliverableId = deliverableId;
        this.author = author;
        this.acknowledged = acknowledged;
        this.comment = comment;
        this.createdAt = at;
    }

    public static DeliverableReview acknowledge(Long deliverableId, User author, Instant at) {
        return new DeliverableReview(deliverableId, author, true, null, at);
    }

    public static DeliverableReview comment(Long deliverableId, User author, String text, Instant at) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("comment must not be blank");
        }
        return new DeliverableReview(deliverableId, author, false, text.trim(), at);
    }

    public Long getId() {
        return id;
    }

    public Long getDeliverableId() {
        return deliverableId;
    }

    public User getAuthor() {
        return author;
    }

    public boolean isAcknowledged() {
        return acknowledged;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
