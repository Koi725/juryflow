package pt.ua.juryflow.criterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.criterion.dto.CriteriaReplaceRequest;
import pt.ua.juryflow.criterion.dto.CriterionRequest;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.grading.JurySubmissionRepository;
import pt.ua.juryflow.user.Role;

/** Admin change records written by {@link CriterionService}. */
@ExtendWith(MockitoExtension.class)
class CriterionRecordingTest {

    private static final String LABEL = "PRJ 2025/2026";

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);
    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private CriterionRepository criterionRepository;
    @Mock
    private JurySubmissionRepository submissionRepository;
    @Mock
    private AdminChangeRecorder recorder;

    private CriterionService service;

    @BeforeEach
    void setUp() {
        service = new CriterionService(editionRepository, criterionRepository, submissionRepository, recorder);
        ReflectionTestUtils.setField(edition, "id", 5L);
    }

    private static CriterionRequest request(String name, String weight) {
        return new CriterionRequest(name, new BigDecimal(weight), BigDecimal.ZERO, new BigDecimal("20"), null);
    }

    private Criterion stored(String name, String weight) {
        return new Criterion(edition, name, new BigDecimal(weight), BigDecimal.ZERO, new BigDecimal("20"), 1);
    }

    @Test
    void createRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("60"));
        when(criterionRepository.maxPosition(5L)).thenReturn(1);
        when(criterionRepository.save(any(Criterion.class))).thenAnswer(call -> call.getArgument(0));

        service.create(admin, 5L, request("Presentation", "40"));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.CRITERIA_CHANGED), eq("EDITION"), eq(5L),
                eq(LABEL), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void updateRecordsBeforeAndAfter() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(stored("Content", "60")));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("100"));

        service.update(admin, 5L, 9L, request("Content", "50"));

        ArgumentCaptor<String> summary = ArgumentCaptor.forClass(String.class);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.CRITERIA_CHANGED), eq("EDITION"), eq(5L),
                eq(LABEL), summary.capture());
        verifyNoMoreInteractions(recorder);
        assertThat(summary.getValue()).contains("weight 60").contains("weight 50");
    }

    @Test
    void deleteRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(stored("Content", "60")));

        service.delete(admin, 5L, 9L);

        verify(recorder).record(eq(admin), eq(AdminChangeKind.CRITERIA_CHANGED), eq("EDITION"), eq(5L),
                eq(LABEL), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void replaceAllRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByEditionIdOrderByPositionAscIdAsc(5L)).thenReturn(List.of());
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("100"));

        service.replaceAll(admin, 5L, new CriteriaReplaceRequest(List.of(request("A", "70"), request("B", "30"))));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.CRITERIA_CHANGED), eq("EDITION"), eq(5L),
                eq(LABEL), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedCriteriaChangesRecordNothing() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("60"));
        when(criterionRepository.existsByEditionIdAndNameIgnoreCase(eq(5L), anyString())).thenReturn(false);
        when(criterionRepository.existsByEditionIdAndNameIgnoreCase(5L, "Content")).thenReturn(true);
        when(criterionRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(admin, 5L, request("Presentation", "40.01")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.create(admin, 5L, request("Content", "10")))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, request("A", "10"))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "50"), request("B", "49")))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.create(professor, 5L, request("A", "10"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(professor, 5L, 9L)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void lockedCriteriaRecordNothing() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(submissionRepository.existsForEdition(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(admin, 5L, request("A", "10"))).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, request("A", "10"))).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "100"))))).isInstanceOf(ConflictException.class);

        verifyNoInteractions(recorder);
    }
}
