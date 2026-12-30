package pt.ua.juryflow.importer;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.error.PayloadTooLargeException;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.edition.EditionEnrolment;
import pt.ua.juryflow.edition.EditionEnrolmentRepository;
import pt.ua.juryflow.edition.EditionRepository;
import pt.ua.juryflow.importer.dto.ImportReport;
import pt.ua.juryflow.importer.dto.ImportRowResult;
import pt.ua.juryflow.importer.dto.ImportRowStatus;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/**
 * Imports students from an .xlsx file into an edition. All rows are validated first; rows are written only when the
 * import is not a dry run and every row is free of errors (all-or-nothing).
 */
@Service
public class StudentImportService {

    /** The import endpoint accepts small spreadsheets only, even though deliverables may be much larger. */
    static final long MAX_FILE_BYTES = 2L * 1024 * 1024;

    private final EditionRepository editionRepository;
    private final EditionEnrolmentRepository enrolmentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final StudentSheetReader sheetReader;
    private final PasswordGenerator passwordGenerator;
    private final AdminChangeRecorder recorder;

    StudentImportService(
            EditionRepository editionRepository,
            EditionEnrolmentRepository enrolmentRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            StudentSheetReader sheetReader,
            PasswordGenerator passwordGenerator,
            AdminChangeRecorder recorder) {
        this.recorder = recorder;
        this.editionRepository = editionRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.sheetReader = sheetReader;
        this.passwordGenerator = passwordGenerator;
    }

    @Transactional
    public ImportReport importStudents(AuthenticatedUser caller, Long editionId, MultipartFile file, boolean dryRun) {
        AccessGuard.requireAdmin(caller);
        Edition edition = editionRepository.findById(editionId)
                .orElseThrow(() -> new NotFoundException("Edition not found"));
        List<ImportRow> rows = readRows(file);

        List<PlannedRow> plan = plan(edition.getId(), rows);
        boolean hasErrors = plan.stream().anyMatch(row -> row.status() == ImportRowStatus.ERROR);
        List<ImportRowResult> results = (dryRun || hasErrors) ? describe(plan) : apply(edition, plan);
        ImportReport report = ImportReport.of(dryRun, results);
        if (!dryRun && !hasErrors) {
            recorder.record(caller, AdminChangeKind.STUDENT_IMPORT, "EDITION", edition.getId(),
                    edition.getCourse().getCode() + " " + edition.getAcademicYear(),
                    "Excel import: " + report.created() + " created, " + report.skippedExisting()
                            + " already existing, " + report.errors() + " errors");
        }
        return report;
    }

    private List<ImportRow> readRows(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("No file uploaded");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new PayloadTooLargeException("The spreadsheet is larger than 2 MB");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw new BadRequestException("Only .xlsx files are supported");
        }
        try (InputStream input = file.getInputStream()) {
            return sheetReader.read(input);
        } catch (IOException ex) {
            throw new BadRequestException("The uploaded file could not be read");
        }
    }

    private List<PlannedRow> plan(Long editionId, List<ImportRow> rows) {
        Map<String, User> byNumber = userRepository
                .findByStudentNumberIn(rows.stream().map(ImportRow::studentNumber).filter(v -> !v.isEmpty()).toList())
                .stream().collect(Collectors.toMap(User::getStudentNumber, Function.identity()));
        Map<String, User> byUsername = userRepository
                .findByUsernameIn(rows.stream().map(ImportRow::username).filter(v -> !v.isEmpty()).toList())
                .stream().collect(Collectors.toMap(User::getUsername, Function.identity()));
        Set<Long> alreadyEnrolled = byNumber.isEmpty()
                ? Set.of()
                : enrolmentRepository.findEnrolledStudentIds(
                        editionId, byNumber.values().stream().map(User::getId).toList());

        Map<String, Integer> numberSeenAt = new HashMap<>();
        Map<String, Integer> usernameSeenAt = new HashMap<>();
        List<PlannedRow> plan = new ArrayList<>();
        for (ImportRow row : rows) {
            plan.add(planRow(row, byNumber, byUsername, alreadyEnrolled, numberSeenAt, usernameSeenAt));
        }
        return plan;
    }

    private PlannedRow planRow(
            ImportRow row,
            Map<String, User> byNumber,
            Map<String, User> byUsername,
            Set<Long> alreadyEnrolled,
            Map<String, Integer> numberSeenAt,
            Map<String, Integer> usernameSeenAt) {
        List<String> problems = ImportRowValidator.validate(row);
        if (!problems.isEmpty()) {
            return PlannedRow.error(row, String.join("; ", problems));
        }
        Integer numberRow = numberSeenAt.putIfAbsent(row.studentNumber(), row.rowNumber());
        if (numberRow != null) {
            return PlannedRow.error(row, "Duplicate student_number (first used in row " + numberRow + ")");
        }
        Integer usernameRow = usernameSeenAt.putIfAbsent(row.username(), row.rowNumber());
        if (usernameRow != null) {
            return PlannedRow.error(row, "Duplicate username (first used in row " + usernameRow + ")");
        }

        User existing = byNumber.get(row.studentNumber());
        if (existing != null) {
            String enrolment = alreadyEnrolled.contains(existing.getId())
                    ? "already in this edition"
                    : "added to this edition";
            String account = existing.getUsername().equals(row.username())
                    ? "Student already exists"
                    : "Student already exists with username '" + existing.getUsername() + "'";
            return PlannedRow.skipped(row, account + "; " + enrolment, existing, !alreadyEnrolled.contains(existing.getId()));
        }
        if (byUsername.containsKey(row.username())) {
            return PlannedRow.error(row, "Username '" + row.username() + "' is already used by another account");
        }
        return PlannedRow.created(row, "New student account");
    }

    private List<ImportRowResult> describe(List<PlannedRow> plan) {
        return plan.stream().map(planned -> planned.toResult(null)).toList();
    }

    private List<ImportRowResult> apply(Edition edition, List<PlannedRow> plan) {
        List<ImportRowResult> results = new ArrayList<>();
        Set<Long> enrolNow = new HashSet<>();
        for (PlannedRow planned : plan) {
            if (planned.status() == ImportRowStatus.CREATED) {
                String password = passwordGenerator.generate();
                ImportRow row = planned.row();
                User newStudent = User.student(
                        row.username(), passwordEncoder.encode(password), row.fullName(), row.email(), row.studentNumber());
                newStudent.requirePasswordChange();
                User student = userRepository.save(newStudent);
                enrolmentRepository.save(new EditionEnrolment(edition, student));
                results.add(planned.toResult(password));
            } else {
                if (planned.enrolNow() && enrolNow.add(planned.existing().getId())) {
                    enrolmentRepository.save(new EditionEnrolment(edition, planned.existing()));
                }
                results.add(planned.toResult(null));
            }
        }
        return results;
    }

    /** A row after validation: what will happen to it if the import is applied. */
    private record PlannedRow(
            ImportRow row, ImportRowStatus status, String message, User existing, boolean enrolNow) {

        static PlannedRow error(ImportRow row, String message) {
            return new PlannedRow(row, ImportRowStatus.ERROR, message, null, false);
        }

        static PlannedRow skipped(ImportRow row, String message, User existing, boolean enrolNow) {
            return new PlannedRow(row, ImportRowStatus.SKIPPED_EXISTING, message, existing, enrolNow);
        }

        static PlannedRow created(ImportRow row, String message) {
            return new PlannedRow(row, ImportRowStatus.CREATED, message, null, false);
        }

        ImportRowResult toResult(String initialPassword) {
            return new ImportRowResult(
                    row.rowNumber(), row.studentNumber(), row.username(), status, message, initialPassword);
        }
    }
}
