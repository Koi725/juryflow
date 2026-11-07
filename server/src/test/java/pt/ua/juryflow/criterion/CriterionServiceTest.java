package pt.ua.juryflow.criterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.criterion.dto.CriteriaReplaceRequest;
import pt.ua.juryflow.criterion.dto.CriteriaResponse;
import pt.ua.juryflow.criterion.dto.CriterionRequest;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.grading.JurySubmissionRepository;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class CriterionServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);
    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private CriterionRepository criterionRepository;
    @Mock
    private JurySubmissionRepository submissionRepository;
    @InjectMocks
    private CriterionService service;

    private static CriterionRequest request(String name, String weight) {
        return new CriterionRequest(name, new BigDecimal(weight), BigDecimal.ZERO, new BigDecimal("20"), null);
    }

    @Test
    void createAcceptsATotalOfExactly100() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("60"));
        when(criterionRepository.maxPosition(5L)).thenReturn(1);
        when(criterionRepository.save(any(Criterion.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.create(admin, 5L, request("Presentation", "40"));

        assertThat(response.weight()).isEqualByComparingTo("40");
        assertThat(response.position()).isEqualTo(2);
    }

    @Test
    void createRefusesATotalAbove100() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("60"));

        assertThatThrownBy(() -> service.create(admin, 5L, request("Presentation", "40.01")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("more than 100");
        verify(criterionRepository, never()).save(any());
    }

    @Test
    void createRefusesADuplicateName() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.existsByEditionIdAndNameIgnoreCase(5L, "Content")).thenReturn(true);

        assertThatThrownBy(() -> service.create(admin, 5L, request("Content", "10"))).isInstanceOf(ConflictException.class);
    }

    @Test
    void updateIgnoresTheCriterionsOwnOldWeightWhenCheckingTheTotal() {
        Criterion criterion = new Criterion(edition, "Content", new BigDecimal("60"), BigDecimal.ZERO, new BigDecimal("20"), 1);
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.of(criterion));
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("100"));

        service.update(admin, 5L, 9L, request("Content", "60"));
        assertThat(criterion.getWeight()).isEqualByComparingTo("60");

        assertThatThrownBy(() -> service.update(admin, 5L, 9L, request("Content", "60.01")))
                .isInstanceOf(BadRequestException.class);
        assertThat(criterion.getWeight()).isEqualByComparingTo("60");
    }

    @Test
    void replaceAllRequiresExactly100() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));

        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "50"), request("B", "49.99")))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("add up to 100");
        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "60"), request("B", "40.01")))))
                .isInstanceOf(BadRequestException.class);
        verify(criterionRepository, never()).deleteByEditionId(5L);
    }

    @Test
    void replaceAllRejectsDuplicateNames() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));

        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "50"), request(" a ", "50")))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate");
    }

    @Test
    void replaceAllReplacesTheWholeSetAndNumbersPositions() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByEditionIdOrderByPositionAscIdAsc(5L)).thenReturn(List.of());
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("100"));

        var response = service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "70"), request("B", "30"))));

        verify(criterionRepository).deleteByEditionId(5L);
        verify(criterionRepository, times(2)).save(any(Criterion.class));
        assertThat(response.complete()).isTrue();
    }

    @Test
    void responseIsOnlyCompleteAtExactly100() {
        assertThat(CriteriaResponse.of(List.of(), new BigDecimal("100.00"), false).complete()).isTrue();
        assertThat(CriteriaResponse.of(List.of(), new BigDecimal("99.99"), false).complete()).isFalse();
        assertThat(CriteriaResponse.of(List.of(), BigDecimal.ZERO, false).complete()).isFalse();
    }

    @Test
    void criterionOfAnotherEditionIsNotFound() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByIdAndEditionId(9L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, request("A", "10"))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void nonAdminsAreRefused() {
        var one = request("A", "10");
        assertThatThrownBy(() -> service.list(professor, 5L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.create(professor, 5L, one)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(professor, 5L, 9L, one)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(professor, 5L, 9L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.replaceAll(professor, 5L, new CriteriaReplaceRequest(List.of(one))))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(editionRepository, criterionRepository);
    }

    @Test
    void everyChangeIsRefusedOnceASheetWasSubmittedInTheEdition() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(submissionRepository.existsForEdition(5L)).thenReturn(true);
        var one = request("A", "10");

        assertThatThrownBy(() -> service.create(admin, 5L, one)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "CRITERIA_LOCKED");
        assertThatThrownBy(() -> service.update(admin, 5L, 9L, one)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "CRITERIA_LOCKED");
        assertThatThrownBy(() -> service.delete(admin, 5L, 9L)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "CRITERIA_LOCKED");
        assertThatThrownBy(() -> service.replaceAll(admin, 5L,
                new CriteriaReplaceRequest(List.of(request("A", "100"))))).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "CRITERIA_LOCKED");

        verify(criterionRepository, never()).save(any());
        verify(criterionRepository, never()).delete(any());
        verify(criterionRepository, never()).deleteByEditionId(any());
    }

    @Test
    void listingReportsTheLock() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(criterionRepository.findByEditionIdOrderByPositionAscIdAsc(5L)).thenReturn(List.of());
        when(criterionRepository.totalWeight(5L)).thenReturn(new BigDecimal("100"));
        when(submissionRepository.existsForEdition(5L)).thenReturn(true);

        assertThat(service.list(admin, 5L).locked()).isTrue();
    }
}
