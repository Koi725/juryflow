package pt.ua.juryflow.milestone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.milestone.dto.MilestoneRequest;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class MilestoneServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);
    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
    private final Instant deadline = Instant.parse("2026-03-01T23:59:00Z");

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private MilestoneRepository milestoneRepository;
    @InjectMocks
    private MilestoneService service;

    @Test
    void appendsAfterTheLastPositionWhenNoneIsGiven() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.maxPosition(5L)).thenReturn(2);
        when(milestoneRepository.save(any(Milestone.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.create(admin, 5L, new MilestoneRequest(" Final ", null, deadline, null, null));

        assertThat(response.position()).isEqualTo(3);
        assertThat(response.name()).isEqualTo("Final");
    }

    @Test
    void usesTheGivenPosition() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.save(any(Milestone.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.create(admin, 5L, new MilestoneRequest("Final", "d", deadline, 7, null)).position()).isEqualTo(7);
        verify(milestoneRepository, never()).maxPosition(5L);
    }

    @Test
    void duplicateNameIsAConflict() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.existsByEditionIdAndNameIgnoreCase(5L, "Final")).thenReturn(true);

        assertThatThrownBy(() -> service.create(admin, 5L, new MilestoneRequest("Final", "d", deadline, null, null)))
                .isInstanceOf(ConflictException.class);
        verify(milestoneRepository, never()).save(any());
    }

    @Test
    void updateKeepsPositionWhenOmittedAndRejectsNameOfAnotherMilestone() {
        Milestone milestone = new Milestone(edition, "Old", "d", deadline, 4, MilestoneType.INTERMEDIATE);
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(milestone));

        service.update(admin, 5L, 9L, new MilestoneRequest("New", "d", deadline, null, null));
        assertThat(milestone.getPosition()).isEqualTo(4);
        assertThat(milestone.getName()).isEqualTo("New");

        when(milestoneRepository.existsByEditionIdAndNameIgnoreCaseAndIdNot(5L, "Taken", 9L)).thenReturn(true);
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, new MilestoneRequest("Taken", "d", deadline, null, null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void milestoneOfAnotherEditionIsNotFound() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(NotFoundException.class);
        verify(milestoneRepository, never()).delete(any());
    }

    @Test
    void nonAdminsAreRefused() {
        var request = new MilestoneRequest("x", "d", deadline, null, null);
        assertThatThrownBy(() -> service.list(student, 5L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.create(student, 5L, request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(student, 5L, 9L, request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(student, 5L, 9L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(editionRepository, milestoneRepository);
    }
}
