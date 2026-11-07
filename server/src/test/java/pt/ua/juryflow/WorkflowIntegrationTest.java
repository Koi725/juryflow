package pt.ua.juryflow;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import pt.ua.juryflow.user.User;

/**
 * Builds an edition with students, professors, milestones and criteria, and drives a project through the workflow
 * using only the HTTP API, one stage at a time.
 */
public abstract class WorkflowIntegrationTest extends ApiIntegrationTest {

    protected static final String FUTURE_FINAL_DEADLINE = "2099-05-31T23:59:00Z";
    protected static final String DEFENCE_DATE = "2099-06-18";

    public record Person(User user, String token) {
        public long id() {
            return user.getId();
        }
    }

    /** One edition with everything a project needs. {@code jury} are three professors other than the supervisor. */
    public static final class Scenario {
        public String admin;
        public long editionId;
        public List<Person> students = new ArrayList<>();
        public Person supervisor;
        public List<Person> jury = new ArrayList<>();
        public long milestoneOne;
        public long finalMilestone;
        public List<Long> criteria = new ArrayList<>();
        public long projectId;

        public Person student(int index) {
            return students.get(index);
        }
    }

    protected Person person(User user) throws Exception {
        return new Person(user, login(user.getUsername(), USER_PASSWORD));
    }

    protected Scenario scenario(int studentCount, String finalDeadline) throws Exception {
        Scenario s = new Scenario();
        s.admin = adminToken();
        long course = createCourse(s.admin);
        s.editionId = createEdition(s.admin, course, "2025/2026");
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < studentCount; i++) {
            Person student = person(newStudent());
            s.students.add(student);
            ids.add(student.id());
        }
        mvc.perform(post("/api/editions/" + s.editionId + "/students").with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"studentIds\":" + ids + "}"))
                .andExpect(status().isOk());
        s.supervisor = person(newProfessor());
        for (int i = 0; i < 3; i++) {
            s.jury.add(person(newProfessor()));
        }
        s.milestoneOne = createMilestone(s.admin, s.editionId, "Milestone 1", "INTERMEDIATE", "2099-03-01T23:59:00Z");
        s.finalMilestone = createMilestone(s.admin, s.editionId, "Final submission", "FINAL", finalDeadline);
        return s;
    }

    protected Scenario scenario(int studentCount) throws Exception {
        Scenario s = scenario(studentCount, FUTURE_FINAL_DEADLINE);
        defineCriteria(s);
        return s;
    }

    protected long createMilestone(String admin, long editionId, String name, String type, String deadline) throws Exception {
        String body = mvc.perform(post("/api/editions/" + editionId + "/milestones").with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"type\":\"" + type + "\",\"deadline\":\"" + deadline + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Four criteria on a 0 to 20 scale, weights 30, 30, 20, 20. */
    protected void defineCriteria(Scenario s) throws Exception {
        String body = "{\"criteria\":["
                + criterion("Report quality", 30) + "," + criterion("Technical solution", 30) + ","
                + criterion("Presentation", 20) + "," + criterion("Answers to questions", 20) + "]}";
        String response = mvc.perform(put("/api/editions/" + s.editionId + "/criteria").with(as(s.admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(response, "$.criteria[*].id");
        ids.forEach(id -> s.criteria.add(id.longValue()));
    }

    private static String criterion(String name, int weight) {
        return "{\"name\":\"" + name + "\",\"weight\":" + weight + ",\"scaleMin\":0,\"scaleMax\":20}";
    }

    // ---- workflow steps -------------------------------------------------------------------------

    protected static String proposalJson(long editionId, String theme, List<Long> memberIds) {
        return "{\"editionId\":" + editionId + ",\"theme\":\"" + theme + "\",\"summary\":\""
                + "A summary that is long enough to pass the thirty character minimum.\",\"memberIds\":" + memberIds + "}";
    }

    protected ResultActions proposeRaw(Person author, long editionId, String theme, List<Long> memberIds) throws Exception {
        return mvc.perform(post("/api/projects").with(as(author.token())).contentType(MediaType.APPLICATION_JSON)
                .content(proposalJson(editionId, theme, memberIds)));
    }

    protected long propose(Person author, long editionId, String theme, List<Person> members) throws Exception {
        String body = proposeRaw(author, editionId, theme, members.stream().map(Person::id).collect(Collectors.toList()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected ResultActions startEvaluation(Person professor, long projectId) throws Exception {
        return mvc.perform(post("/api/projects/" + projectId + "/evaluation").with(as(professor.token())));
    }

    protected ResultActions decide(Person professor, long projectId, String decision, String comment, Long supervisorId)
            throws Exception {
        return mvc.perform(post("/api/projects/" + projectId + "/decision").with(as(professor.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"" + decision + "\",\"comment\":\"" + comment + "\""
                        + (supervisorId == null ? "" : ",\"supervisorId\":" + supervisorId) + "}"));
    }

    protected ResultActions upload(Person student, long projectId, long milestoneId, String fileName, byte[] bytes)
            throws Exception {
        return mvc.perform(multipart("/api/projects/" + projectId + "/deliverables")
                .file(new MockMultipartFile("file", fileName, "application/octet-stream", bytes))
                .param("milestoneId", String.valueOf(milestoneId))
                .param("notes", "My notes")
                .with(as(student.token())));
    }

    protected long uploadOk(Person student, long projectId, long milestoneId) throws Exception {
        String body = upload(student, projectId, milestoneId, "deliverable.pdf", pdfBytes("deliverable"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    protected static byte[] pdfBytes(String content) {
        return ("%PDF-1.4\n% " + content + "\n%%EOF\n").getBytes(StandardCharsets.US_ASCII);
    }

    protected ResultActions schedule(Person who, long projectId, String date, String time, List<Long> juryIds) throws Exception {
        return mvc.perform(put("/api/projects/" + projectId + "/defence").with(as(who.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"" + date + "\",\"time\":\"" + time + "\",\"room\":\"Room B2.04\",\"durationMin\":45,"
                        + "\"juryIds\":" + juryIds + "}"));
    }

    protected static List<Long> ids(List<Person> people) {
        return people.stream().map(Person::id).collect(Collectors.toList());
    }

    protected String sessionJson(Scenario s, boolean studentsPresent, boolean juryPresent) {
        StringBuilder attendance = new StringBuilder();
        for (Person student : s.students) {
            attendance.append(attendance.isEmpty() ? "" : ",").append("{\"personId\":").append(student.id())
                    .append(",\"role\":\"STUDENT\",\"present\":").append(studentsPresent).append("}");
        }
        for (Person member : s.jury) {
            attendance.append(",{\"personId\":").append(member.id()).append(",\"role\":\"JURY\",\"present\":")
                    .append(juryPresent).append("}");
        }
        attendance.append(",{\"personId\":").append(s.supervisor.id()).append(",\"role\":\"SUPERVISOR\",\"present\":true}");
        String behaviour = s.students.stream()
                .map(p -> "{\"studentId\":" + p.id() + ",\"note\":\"Clear and prepared.\"}")
                .collect(Collectors.joining(","));
        return "{\"attendance\":[" + attendance + "],\"times\":[{\"party\":\"Jury questions\",\"plannedMin\":15,\"usedMin\":14}],"
                + "\"behaviour\":[" + behaviour + "]}";
    }

    protected ResultActions closeSession(Person jury, Scenario s, String body) throws Exception {
        return mvc.perform(post("/api/projects/" + s.projectId + "/session/close").with(as(jury.token()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** {"scores":{"studentId":{"criterionId":value,...}}} with the same value for every criterion of a student. */
    protected String flatScores(Scenario s, double... perStudent) {
        StringBuilder scores = new StringBuilder();
        for (int i = 0; i < s.students.size(); i++) {
            StringBuilder row = new StringBuilder();
            for (Long criterion : s.criteria) {
                row.append(row.isEmpty() ? "" : ",").append("\"").append(criterion).append("\":").append(perStudent[i]);
            }
            scores.append(scores.isEmpty() ? "" : ",").append("\"").append(s.students.get(i).id()).append("\":{").append(row).append("}");
        }
        return "{\"scores\":{" + scores + "}}";
    }

    protected ResultActions submitScores(Person jury, long projectId, String body) throws Exception {
        return mvc.perform(post("/api/projects/" + projectId + "/grading/submit").with(as(jury.token()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected String stateOf(String token, long projectId) throws Exception {
        String body = mvc.perform(get("/api/projects/" + projectId).with(as(token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.state");
    }

    // ---- stages: each one leaves the project in the named state ---------------------------------

    /** PROPOSED -> UNDER_EVALUATION -> APPROVED -> SUPERVISOR_ASSIGNED; students 0 and 1 (and 2 if present) form the group. */
    protected void toSupervisorAssigned(Scenario s) throws Exception {
        s.projectId = propose(s.student(0), s.editionId, "Smart campus occupancy monitor", s.students.subList(1, s.students.size()));
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());
        decide(s.supervisor, s.projectId, "APPROVE", "Good scope.", s.supervisor.id()).andExpect(status().isOk());
    }

    protected void toInProgress(Scenario s) throws Exception {
        toSupervisorAssigned(s);
        uploadOk(s.student(0), s.projectId, s.milestoneOne);
    }

    protected void toFinalSubmitted(Scenario s) throws Exception {
        toInProgress(s);
        uploadOk(s.student(0), s.projectId, s.finalMilestone);
    }

    protected void toDefenceScheduled(Scenario s) throws Exception {
        toFinalSubmitted(s);
        schedule(s.supervisor, s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isOk());
    }

    protected void toDefended(Scenario s) throws Exception {
        toDefenceScheduled(s);
        closeSession(s.jury.get(0), s, sessionJson(s, true, true)).andExpect(status().isOk());
    }

    /** Every jury member submits a flat score per student; returns after the last submission (project GRADED). */
    protected void toGraded(Scenario s, double[][] scoresPerMember) throws Exception {
        toDefended(s);
        for (int i = 0; i < s.jury.size(); i++) {
            submitScores(s.jury.get(i), s.projectId, flatScores(s, scoresPerMember[i])).andExpect(status().isOk());
        }
    }

    protected static void assertCode(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }
}
