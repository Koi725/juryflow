package pt.ua.juryflow.criterion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.edition.Edition;

/** One grading criterion of an edition: a weight (percent of the total) and the scale scores are given on. */
@Entity
@Table(name = "criteria")
public class Criterion extends AuditedEntity {

    public static final BigDecimal MAX_WEIGHT = new BigDecimal("100");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal weight;

    @Column(name = "scale_min", nullable = false, precision = 6, scale = 2)
    private BigDecimal scaleMin;

    @Column(name = "scale_max", nullable = false, precision = 6, scale = 2)
    private BigDecimal scaleMax;

    @Column(nullable = false)
    private int position;

    protected Criterion() {
        // required by JPA
    }

    public Criterion(
            Edition edition,
            String name,
            BigDecimal weight,
            BigDecimal scaleMin,
            BigDecimal scaleMax,
            int position) {
        if (edition == null) {
            throw new IllegalArgumentException("edition must not be null");
        }
        this.edition = edition;
        update(name, weight, scaleMin, scaleMax, position);
    }

    public void update(String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax, int position) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (weight == null || weight.signum() <= 0 || weight.compareTo(MAX_WEIGHT) > 0) {
            throw new IllegalArgumentException("weight must be greater than 0 and at most 100");
        }
        if (scaleMin == null || scaleMax == null || scaleMin.compareTo(scaleMax) >= 0) {
            throw new IllegalArgumentException("scaleMin must be lower than scaleMax");
        }
        if (position < 1) {
            throw new IllegalArgumentException("position must be at least 1");
        }
        this.name = name.trim();
        this.weight = weight;
        this.scaleMin = scaleMin;
        this.scaleMax = scaleMax;
        this.position = position;
    }

    public Edition getEdition() {
        return edition;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public BigDecimal getScaleMin() {
        return scaleMin;
    }

    public BigDecimal getScaleMax() {
        return scaleMax;
    }

    public int getPosition() {
        return position;
    }
}
