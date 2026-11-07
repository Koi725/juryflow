package pt.ua.juryflow.defence;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.user.User;

@Entity
@Table(name = "defence_jury")
public class DefenceJuryMember extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "defence_id", nullable = false)
    private Defence defence;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "professor_id", nullable = false)
    private User professor;

    protected DefenceJuryMember() {
        // required by JPA
    }

    DefenceJuryMember(Defence defence, User professor) {
        this.defence = defence;
        this.professor = professor;
    }

    public User getProfessor() {
        return professor;
    }
}
