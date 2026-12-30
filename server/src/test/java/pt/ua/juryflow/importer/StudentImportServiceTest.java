package pt.ua.juryflow.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionEnrolment;
import pt.ua.juryflow.edition.EditionEnrolmentRepository;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.importer.dto.ImportReport;
import pt.ua.juryflow.importer.dto.ImportRowStatus;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private EditionEnrolmentRepository enrolmentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private PasswordGenerator passwordGenerator;
    @Mock
    private AdminChangeRecorder recorder;

    private StudentImportService service;
    private Edition edition;

    @BeforeEach
    void setUp() {
        service = new StudentImportService(
                editionRepository, enrolmentRepository, userRepository, passwordEncoder,
                new StudentSheetReader(), passwordGenerator, recorder);
        edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
        ReflectionTestUtils.setField(edition, "id", 5L);
    }

    private static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "students.xlsx", "application/octet-stream", bytes);
    }

    private static byte[] sheet(List<?>... rows) {
        return XlsxFixture.students(List.of(rows));
    }

    private static User existing(long id, String number, String username) {
        User user = User.student(username, "h", "Existing", "e@ua.pt", number);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private void stubEditionAndNoExistingUsers() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByStudentNumberIn(any())).thenReturn(List.of());
        when(userRepository.findByUsernameIn(any())).thenReturn(List.of());
    }

    @Test
    void dryRunReportsButNeverWrites() {
        stubEditionAndNoExistingUsers();

        ImportReport report = service.importStudents(admin, 5L,
                file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), true);

        assertThat(report.dryRun()).isTrue();
        assertThat(report.committed()).isFalse();
        assertThat(report.created()).isEqualTo(1);
        assertThat(report.rows().get(0).status()).isEqualTo(ImportRowStatus.CREATED);
        assertThat(report.rows().get(0).initialPassword()).isNull();
        verify(userRepository, never()).save(any());
        verify(enrolmentRepository, never()).save(any());
        verifyNoInteractions(passwordGenerator, passwordEncoder);
    }

    @Test
    void realImportCreatesAndEnrolsStudentsWithGeneratedPasswords() {
        stubEditionAndNoExistingUsers();
        when(passwordGenerator.generate()).thenReturn("Gen3ratedPw1");
        when(passwordEncoder.encode("Gen3ratedPw1")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        ImportReport report = service.importStudents(admin, 5L,
                file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), false);

        assertThat(report.committed()).isTrue();
        assertThat(report.rows().get(0).initialPassword()).isEqualTo("Gen3ratedPw1");
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(saved.getValue().getStudentNumber()).isEqualTo("1");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.STUDENT);
        verify(enrolmentRepository).save(any(EditionEnrolment.class));
    }

    @Test
    void anyErrorBlocksTheWholeImport() {
        stubEditionAndNoExistingUsers();

        ImportReport report = service.importStudents(admin, 5L, file(sheet(
                XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"),
                XlsxFixture.row("2", "", "ana@ua.pt", "rui"))), false);

        assertThat(report.committed()).isFalse();
        assertThat(report.created()).isEqualTo(1);
        assertThat(report.errors()).isEqualTo(1);
        assertThat(report.rows().get(1).message()).isEqualTo("full_name is required");
        verify(userRepository, never()).save(any());
        verify(enrolmentRepository, never()).save(any());
    }

    @Test
    void existingStudentIsSkippedAndEnrolledWhenNotYetInTheEdition() {
        User ana = existing(10L, "1", "ana");
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByStudentNumberIn(any())).thenReturn(List.of(ana));
        when(userRepository.findByUsernameIn(any())).thenReturn(List.of(ana));
        when(enrolmentRepository.findEnrolledStudentIds(any(), any())).thenReturn(Set.of());

        ImportReport report = service.importStudents(admin, 5L,
                file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), false);

        assertThat(report.skippedExisting()).isEqualTo(1);
        assertThat(report.rows().get(0).message()).isEqualTo("Student already exists; added to this edition");
        verify(userRepository, never()).save(any());
        verify(enrolmentRepository, times(1)).save(any(EditionEnrolment.class));
    }

    @Test
    void existingStudentAlreadyInTheEditionIsLeftAlone() {
        User ana = existing(10L, "1", "other-username");
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByStudentNumberIn(any())).thenReturn(List.of(ana));
        when(userRepository.findByUsernameIn(any())).thenReturn(List.of());
        when(enrolmentRepository.findEnrolledStudentIds(any(), any())).thenReturn(Set.of(10L));

        ImportReport report = service.importStudents(admin, 5L,
                file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), false);

        assertThat(report.rows().get(0).status()).isEqualTo(ImportRowStatus.SKIPPED_EXISTING);
        assertThat(report.rows().get(0).message())
                .isEqualTo("Student already exists with username 'other-username'; already in this edition");
        verify(enrolmentRepository, never()).save(any());
    }

    @Test
    void usernameOfADifferentAccountIsAnError() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByStudentNumberIn(any())).thenReturn(List.of());
        when(userRepository.findByUsernameIn(any())).thenReturn(List.of(existing(10L, "999", "ana")));

        ImportReport report = service.importStudents(admin, 5L,
                file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), true);

        assertThat(report.rows().get(0).status()).isEqualTo(ImportRowStatus.ERROR);
        assertThat(report.rows().get(0).message()).contains("already used by another account");
    }

    @Test
    void duplicatesInsideTheFileAreErrorsOnTheLaterRow() {
        stubEditionAndNoExistingUsers();

        ImportReport report = service.importStudents(admin, 5L, file(sheet(
                XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"),
                XlsxFixture.row("1", "Ana 2", "ana2@ua.pt", "ana2"),
                XlsxFixture.row("3", "Ana 3", "ana3@ua.pt", "ana"))), true);

        assertThat(report.rows().get(0).status()).isEqualTo(ImportRowStatus.CREATED);
        assertThat(report.rows().get(1).message()).isEqualTo("Duplicate student_number (first used in row 2)");
        assertThat(report.rows().get(2).message()).isEqualTo("Duplicate username (first used in row 2)");
    }

    @Test
    void rejectsMissingEmptyAndNonXlsxFiles() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));

        assertThatThrownBy(() -> service.importStudents(admin, 5L, null, false)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.importStudents(admin, 5L, file(new byte[0]), false))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.importStudents(admin, 5L,
                new MockMultipartFile("file", "students.csv", "text/csv", "a,b".getBytes()), false))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Only .xlsx files are supported");
        verifyNoInteractions(userRepository);
    }

    @Test
    void unknownEditionIsNotFound() {
        when(editionRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.importStudents(admin, 5L, file(new byte[] {1}), false))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void realImportRecordsOneEntryWithCountsAndNoPasswords() {
        stubEditionAndNoExistingUsers();
        when(passwordGenerator.generate()).thenReturn("Gen3ratedPw1");
        when(passwordEncoder.encode("Gen3ratedPw1")).thenReturn("hashed-secret");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        service.importStudents(admin, 5L, file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), false);

        ArgumentCaptor<String> summary = ArgumentCaptor.forClass(String.class);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.STUDENT_IMPORT), eq("EDITION"), eq(5L),
                eq("PRJ 2025/2026"), summary.capture());
        verifyNoMoreInteractions(recorder);
        assertThat(summary.getValue()).contains("1 created")
                .doesNotContain("Gen3ratedPw1").doesNotContain("hashed-secret");
    }

    @Test
    void dryRunBlockedImportAndFailuresRecordNothing() {
        stubEditionAndNoExistingUsers();

        service.importStudents(admin, 5L, file(sheet(XlsxFixture.row("1", "Ana", "ana@ua.pt", "ana"))), true);
        service.importStudents(admin, 5L, file(sheet(XlsxFixture.row("2", "", "x@ua.pt", "rui"))), false);
        assertThatThrownBy(() -> service.importStudents(admin, 5L, null, false)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.importStudents(professor, 5L, file(new byte[] {1}), false))
                .isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void unknownEditionRecordsNothing() {
        when(editionRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.importStudents(admin, 5L, file(new byte[] {1}), false))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(recorder);
    }

    @Test
    void nonAdminsAreRefusedBeforeTheFileIsLookedAt() {
        assertThatThrownBy(() -> service.importStudents(professor, 5L, file(new byte[] {1}), false))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(editionRepository, userRepository, enrolmentRepository);
    }
}
