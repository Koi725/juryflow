package pt.ua.juryflow.defence;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.auth.AccessGuard;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.defence.dto.DefenceResponse;
import pt.ua.juryflow.defence.dto.DefenceWithProjectResponse;
import pt.ua.juryflow.defence.dto.ScheduleDefenceRequest;
import pt.ua.juryflow.defence.dto.SessionRequest;
import pt.ua.juryflow.defence.dto.SessionResponse;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectPolicy;
import pt.ua.juryflow.project.ProjectRelations;
import pt.ua.juryflow.project.ProjectWorkflowService;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.project.dto.ProjectResponse;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.PersonRef;

/** Scheduling a defence and recording its session. */
@Service
public class DefenceService {

    static final int MAX_NOTE = 1000;

    private final ProjectAccess access;
    private final ProjectWorkflowService workflow;
    private final DefenceRepository defenceRepository;
    private final DefenceSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public DefenceService(
            ProjectAccess access,
            ProjectWorkflowService workflow,
            DefenceRepository defenceRepository,
            DefenceSessionRepository sessionRepository,
            UserRepository userRepository,
            Clock clock) {
        this.access = access;
        this.workflow = workflow;
        this.defenceRepository = defenceRepository;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /** Supervisor or admin sets date, room and jury. FINAL_SUBMITTED becomes DEFENCE_SCHEDULED; it may be redone until the session is closed. */
    @Transactional
    public DefenceResponse schedule(AuthenticatedUser caller, Long projectId, ScheduleDefenceRequest request) {
        AccessGuard.requireProfessor(caller);
        // The same project lock as a supervisor reassignment: the two never interleave on one project.
        Project project = access.loadForUpdate(projectId);
        ProjectAccess.require(ProjectPolicy.canSchedule(access.relationsOf(caller, project)),
                "Only the supervisor or an administrator can schedule the defence");
        WorkflowState state = project.getState();
        if (state != WorkflowState.FINAL_SUBMITTED && state != WorkflowState.DEFENCE_SCHEDULED) {
            throw new ConflictException("NOT_SCHEDULABLE", "A defence can be scheduled after the final submission");
        }
        Defence existing = defenceRepository.findByProjectId(projectId).orElse(null);

        Instant startsAt = parseStart(request);
        if (!startsAt.isAfter(clock.instant())) {
            throw new ValidationFailedException("date", "The defence must be in the future");
        }
        Set<Long> juryIds = new LinkedHashSet<>(request.juryIds());
        if (juryIds.size() != Defence.JURY_SIZE) {
            throw new ValidationFailedException("juryIds", "A professor can sit only once on the jury");
        }
        // Lock the professors' rows (in id order) so two schedulings cannot both pass the clash check.
        Map<Long, User> professors = userRepository.lockAllByIdIn(juryIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<User> jury = new ArrayList<>();
        for (Long id : request.juryIds()) {
            User professor = professors.get(id);
            if (professor == null || professor.getRole() != Role.PROFESSOR || !professor.isActive()) {
                throw new ValidationFailedException("juryIds", "Jury members must be active professors");
            }
            jury.add(professor);
        }
        rejectDoubleBooking(projectId, jury, startsAt, request.durationMin());

        User actor = userRepository.getReferenceById(caller.userId());
        if (existing == null) {
            Defence defence = defenceRepository.save(
                    new Defence(project, startsAt, request.durationMin(), request.room(), actor, jury));
            workflow.transition(project, WorkflowState.DEFENCE_SCHEDULED, actor, "Scheduled defence", null);
            return DefenceResponse.from(defence);
        }
        if (sessionRepository.findByDefenceId(existing.getId()).map(DefenceSession::isClosed).orElse(false)) {
            throw new ConflictException("SESSION_CLOSED", "The session was already closed");
        }
        existing.reschedule(startsAt, request.durationMin(), request.room(), actor, jury);
        workflow.recordAction(project, actor, "Rescheduled defence", null);
        return DefenceResponse.from(existing);
    }

    @Transactional(readOnly = true)
    public DefenceResponse getDefence(AuthenticatedUser caller, Long projectId) {
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canView(access.relationsOf(caller, project)),
                "You are not a member of this project");
        return defenceRepository.findByProjectId(projectId).map(DefenceResponse::from).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<DefenceWithProjectResponse> listAll(AuthenticatedUser caller) {
        AccessGuard.requireProfessor(caller);
        return defenceRepository.findAllWithJury().stream().map(this::withProject).toList();
    }

    @Transactional(readOnly = true)
    public List<DefenceWithProjectResponse> listJuriedBy(AuthenticatedUser caller) {
        AccessGuard.requireProfessor(caller);
        return defenceRepository.findJuriedBy(caller.userId()).stream().map(this::withProject).toList();
    }

    @Transactional(readOnly = true)
    public SessionResponse getSession(AuthenticatedUser caller, Long projectId) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectAccess.require(ProjectPolicy.canReadDefenceRecord(access.relationsOf(caller, project)),
                "Only the jury, the supervisor or an administrator can see the session");
        Defence defence = scheduledDefence(project);
        return sessionRepository.findByDefenceId(defence.getId())
                .map(session -> toResponse(project, session.getAttendance(), session.getTimes(), session.getBehaviour(), session.isClosed()))
                .orElseGet(() -> defaultSession(project, defence));
    }

    /** Jury: saves the record without closing the session. */
    @Transactional
    public SessionResponse saveSession(AuthenticatedUser caller, Long projectId, SessionRequest request) {
        return writeSession(caller, projectId, request, false);
    }

    /** Jury: saves and closes. At least one student and one jury member must be present. DEFENCE_SCHEDULED becomes DEFENDED. */
    @Transactional
    public SessionResponse closeSession(AuthenticatedUser caller, Long projectId, SessionRequest request) {
        return writeSession(caller, projectId, request, true);
    }

    // ---- internals ------------------------------------------------------------------------------

    private SessionResponse writeSession(AuthenticatedUser caller, Long projectId, SessionRequest request, boolean close) {
        AccessGuard.requireProfessor(caller);
        Project project = access.load(projectId);
        ProjectRelations relations = access.relationsOf(caller, project);
        ProjectAccess.require(ProjectPolicy.canRecordSession(relations), "Only jury members can record the session");
        Defence defence = scheduledDefence(project);
        DefenceSession session = sessionRepository.findByDefenceId(defence.getId())
                .orElseGet(() -> sessionRepository.save(new DefenceSession(defence)));
        if (project.getState() != WorkflowState.DEFENCE_SCHEDULED || session.isClosed()) {
            throw new ConflictException("SESSION_CLOSED", "The session is not open for changes");
        }

        List<AttendanceEntry> attendance = validatedAttendance(project, defence, request.attendance());
        if (close) {
            requirePresence(attendance);
        }
        List<TimeEntry> times = request.times().stream()
                .map(t -> new TimeEntry(t.party().trim(), t.plannedMin(), t.usedMin())).toList();
        List<BehaviourEntry> behaviour = validatedBehaviour(project, request.behaviour());
        session.record(attendance, times, behaviour);

        if (close) {
            Instant now = clock.instant();
            session.close(now);
            workflow.transition(project, WorkflowState.DEFENDED, userRepository.getReferenceById(caller.userId()),
                    "Closed defence session", null);
        }
        return toResponse(project, session.getAttendance(), session.getTimes(), session.getBehaviour(), session.isClosed());
    }

    private List<AttendanceEntry> validatedAttendance(Project project, Defence defence, List<SessionRequest.Attendance> items) {
        Set<Long> students = project.getStudents().stream().map(User::getId).collect(Collectors.toSet());
        Set<Long> jury = defence.getJury().stream().map(User::getId).collect(Collectors.toSet());
        Long supervisor = project.getSupervisor() == null ? null : project.getSupervisor().getId();
        Set<Long> seen = new HashSet<>();
        List<AttendanceEntry> result = new ArrayList<>();
        for (SessionRequest.Attendance item : items) {
            boolean valid = switch (item.role()) {
                case STUDENT -> students.contains(item.personId());
                case JURY -> jury.contains(item.personId());
                case SUPERVISOR -> item.personId().equals(supervisor);
            };
            if (!valid) {
                throw new ValidationFailedException("attendance", "Person " + item.personId() + " is not a " + item.role());
            }
            if (!seen.add(item.personId())) {
                throw new ValidationFailedException("attendance", "Person " + item.personId() + " is listed twice");
            }
            result.add(new AttendanceEntry(item.personId(), item.role(), item.present()));
        }
        return result;
    }

    private static void requirePresence(List<AttendanceEntry> attendance) {
        if (attendance.stream().noneMatch(a -> a.getRole() == ParticipantRole.STUDENT && a.isPresent())) {
            throw new ValidationFailedException("attendance", "At least one student must be present");
        }
        if (attendance.stream().noneMatch(a -> a.getRole() == ParticipantRole.JURY && a.isPresent())) {
            throw new ValidationFailedException("attendance", "At least one jury member must be present");
        }
    }

    private List<BehaviourEntry> validatedBehaviour(Project project, List<SessionRequest.Behaviour> items) {
        Set<Long> students = project.getStudents().stream().map(User::getId).collect(Collectors.toSet());
        Set<Long> seen = new HashSet<>();
        List<BehaviourEntry> result = new ArrayList<>();
        for (SessionRequest.Behaviour item : items) {
            if (!students.contains(item.studentId()) || !seen.add(item.studentId())) {
                throw new ValidationFailedException("behaviour", "Each note must belong to a different student of the project");
            }
            result.add(new BehaviourEntry(item.studentId(), item.note()));
        }
        return result;
    }

    private Defence scheduledDefence(Project project) {
        Defence defence = defenceRepository.findByProjectId(project.getId()).orElse(null);
        if (defence == null || !(project.getState() == WorkflowState.DEFENCE_SCHEDULED || project.getState().hasDefenceTakenPlace())) {
            throw new ConflictException("DEFENCE_NOT_SCHEDULED", "The defence is not scheduled yet");
        }
        return defence;
    }

    private void rejectDoubleBooking(Long projectId, List<User> jury, Instant startsAt, int durationMin) {
        Instant endsAt = startsAt.plus(Duration.ofMinutes(durationMin));
        // A defence lasts at most DURATION_MAX minutes, so only defences starting inside this window can clash.
        Instant from = startsAt.minus(Duration.ofMinutes(Defence.DURATION_MAX));
        List<Long> ids = jury.stream().map(User::getId).toList();
        for (Defence other : defenceRepository.findJuryDefencesStartingBetween(ids, projectId, from, endsAt)) {
            if (!other.overlaps(startsAt, endsAt)) {
                continue;
            }
            for (User professor : jury) {
                if (other.hasJuryMember(professor.getId())) {
                    throw new ConflictException("JURY_DOUBLE_BOOKED",
                            professor.getFullName() + " already sits on another jury at that time");
                }
            }
        }
    }

    private static Instant parseStart(ScheduleDefenceRequest request) {
        try {
            return LocalDate.parse(request.date()).atTime(LocalTime.parse(request.time())).toInstant(ZoneOffset.UTC);
        } catch (RuntimeException ex) {
            throw new ValidationFailedException("date", "Enter a valid date and time");
        }
    }

    private DefenceWithProjectResponse withProject(Defence defence) {
        return new DefenceWithProjectResponse(
                DefenceResponse.from(defence), ProjectResponse.from(access.load(defence.getProject().getId())));
    }

    /** Planned minutes: 10 per student, 10 for the deliberation, the rest for the jury questions. */
    private SessionResponse defaultSession(Project project, Defence defence) {
        List<User> students = project.getStudents();
        int questions = Math.max(defence.getDurationMin() - 10 * students.size() - 10, 5);
        List<AttendanceEntry> attendance = new ArrayList<>();
        students.forEach(s -> attendance.add(new AttendanceEntry(s.getId(), ParticipantRole.STUDENT, true)));
        defence.getJury().forEach(j -> attendance.add(new AttendanceEntry(j.getId(), ParticipantRole.JURY, true)));
        if (project.getSupervisor() != null) {
            attendance.add(new AttendanceEntry(project.getSupervisor().getId(), ParticipantRole.SUPERVISOR, true));
        }
        List<TimeEntry> times = new ArrayList<>();
        students.forEach(s -> times.add(new TimeEntry(s.getFullName(), 10, 0)));
        times.add(new TimeEntry("Jury questions", questions, 0));
        times.add(new TimeEntry("Deliberation", 10, 0));
        List<BehaviourEntry> behaviour = students.stream().map(s -> new BehaviourEntry(s.getId(), "")).toList();
        return toResponse(project, attendance, times, behaviour, false);
    }

    private SessionResponse toResponse(
            Project project,
            List<AttendanceEntry> attendance,
            List<TimeEntry> times,
            List<BehaviourEntry> behaviour,
            boolean closed) {
        Set<Long> ids = new HashSet<>();
        attendance.forEach(a -> ids.add(a.getPersonId()));
        behaviour.forEach(b -> ids.add(b.getStudentId()));
        Map<Long, User> users = userRepository.findByIdIn(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return new SessionResponse(
                project.getId(),
                attendance.stream()
                        .map(a -> new SessionResponse.Attendance(PersonRef.from(users.get(a.getPersonId())), a.getRole(), a.isPresent()))
                        .toList(),
                times.stream().map(t -> new SessionResponse.Time(t.getParty(), t.getPlannedMin(), t.getUsedMin())).toList(),
                behaviour.stream()
                        .map(b -> new SessionResponse.Behaviour(PersonRef.from(users.get(b.getStudentId())), b.getNote()))
                        .toList(),
                closed);
    }
}
