package pt.ua.juryflow.milestone;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.milestone.dto.MilestoneRequest;
import pt.ua.juryflow.user.Role;

/** Admin change records written by {@link MilestoneService}. */
@ExtendWith(MockitoExtension.class)
class MilestoneRecordingTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);
    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
    private final Instant deadline = Instant.parse("2026-03-01T23:59:00Z");

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private MilestoneRepository milestoneRepository;
    @Mock
    private AdminChangeRecorder recorder;

    private MilestoneService service;

    @BeforeEach
    void setUp() {
        service = new MilestoneService(editionRepository, milestoneRepository, recorder);
    }

    private Milestone stored(String name) {
        Milestone milestone = new Milestone(edition, name, "d", deadline, 4, MilestoneType.INTERMEDIATE);
        ReflectionTestUtils.setField(milestone, "id", 9L);
        return milestone;
    }

    @Test
    void createRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.maxPosition(5L)).thenReturn(0);
        when(milestoneRepository.save(any(Milestone.class))).thenAnswer(call -> {
            Milestone saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 9L);
            return saved;
        });

        service.create(admin, 5L, new MilestoneRequest("Kickoff", "d", deadline, null, null));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.MILESTONE_CHANGED), eq("MILESTONE"), eq(9L),
                eq("Kickoff"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void updateRecordsBeforeAndAfter() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(stored("Old")));

        service.update(admin, 5L, 9L, new MilestoneRequest("New", "d", deadline, null, null));

        org.mockito.ArgumentCaptor<String> summary = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.MILESTONE_CHANGED), eq("MILESTONE"), eq(9L),
                eq("New"), summary.capture());
        verifyNoMoreInteractions(recorder);
        org.assertj.core.api.Assertions.assertThat(summary.getValue()).contains("'Old'").contains("'New'");
    }

    @Test
    void deleteRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(stored("Old")));

        service.delete(admin, 5L, 9L);

        verify(recorder).record(eq(admin), eq(AdminChangeKind.MILESTONE_CHANGED), eq("MILESTONE"), eq(9L),
                eq("Old"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedMilestoneChangesRecordNothing() {
        var request = new MilestoneRequest("Taken", "d", deadline, null, null);
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(milestoneRepository.existsByEditionIdAndNameIgnoreCase(5L, "Taken")).thenReturn(true);
        when(milestoneRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(admin, 5L, request)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.create(student, 5L, request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(student, 5L, 9L, request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(student, 5L, 9L)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }
}
