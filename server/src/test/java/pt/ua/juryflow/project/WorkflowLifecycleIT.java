package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import pt.ua.juryflow.WorkflowIntegrationTest;

class WorkflowLifecycleIT extends WorkflowIntegrationTest {

    @Test
    void fullLifecycleFromProposalToClosed() throws Exception {
        Scenario s = scenario(3);
        Person ana = s.student(0);

        // proposal
        s.projectId = propose(ana, s.editionId, "Smart campus occupancy monitor", s.students.subList(1, 3));
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("PROPOSED");
        mvc.perform(get("/api/projects").param("states", "PROPOSED").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + s.projectId + ")]").exists());

        // evaluation and approval with a supervisor
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("UNDER_EVALUATION"));
        decide(s.supervisor, s.projectId, "APPROVE", "Good scope.", s.supervisor.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUPERVISOR_ASSIGNED"))
                .andExpect(jsonPath("$.supervisor.id").value(s.supervisor.id()))
                .andExpect(jsonPath("$.members.length()").value(3));

        // first deliverable starts the work
        uploadOk(ana, s.projectId, s.milestoneOne);
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("IN_PROGRESS");

        // final submission
        uploadOk(s.student(1), s.projectId, s.finalMilestone);
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("FINAL_SUBMITTED");

        // defence
        schedule(s.supervisor, s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isOk())
                .andExpect(jsonPath("$.jury.length()").value(3));
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("DEFENCE_SCHEDULED");
        mvc.perform(get("/api/projects/" + s.projectId + "/defence").with(as(ana.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startsAt").value("2099-06-18T10:00:00Z"));

        closeSession(s.jury.get(1), s, sessionJson(s, true, true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true));
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("DEFENDED");

        // grading: the project becomes GRADED only when the last member submits
        double[][] perMember = {{16, 12, 10}, {12, 14, 20}, {14, 10, 15}};
        submitScores(s.jury.get(0), s.projectId, flatScores(s, perMember[0])).andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(false));
        submitScores(s.jury.get(1), s.projectId, flatScores(s, perMember[1])).andExpect(status().isOk());
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("DEFENDED");
        submitScores(s.jury.get(2), s.projectId, flatScores(s, perMember[2])).andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true));
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("GRADED");

        // individual grades inside one group: (16+12+14)/3 = 14, (12+14+10)/3 = 12, (10+20+15)/3 = 15
        mvc.perform(get("/api/projects/" + s.projectId + "/grades").with(as(s.jury.get(0).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].finalGrade").value(14.0))
                .andExpect(jsonPath("$[1].finalGrade").value(12.0))
                .andExpect(jsonPath("$[2].finalGrade").value(15.0))
                .andExpect(jsonPath("$[0].memberGrades[0]").value(16.0));

        // close
        mvc.perform(post("/api/projects/" + s.projectId + "/close").with(as(s.jury.get(2).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectState").value("CLOSED"))
                .andExpect(jsonPath("$.official").value(true));
        assertThat(stateOf(ana.token(), s.projectId)).isEqualTo("CLOSED");

        // the history lists every step, newest first, with actors and states
        String history = mvc.perform(get("/api/projects/" + s.projectId + "/events").with(as(ana.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("Closed project"))
                .andExpect(jsonPath("$[0].fromState").value("GRADED"))
                .andExpect(jsonPath("$[0].toState").value("CLOSED"))
                .andReturn().getResponse().getContentAsString();
        List<String> actions = JsonPath.read(history, "$[*].action");
        assertThat(actions).contains("Submitted proposal", "Started evaluation", "Approved proposal",
                "Assigned supervisor " + s.supervisor.user().getFullName(), "Submitted Milestone 1",
                "Submitted Final submission", "Scheduled defence", "Closed defence session",
                "Submitted jury scores", "All jury members submitted their scores", "Closed project");
    }

    @Test
    void rejectingAProposalFreesItsStudents() throws Exception {
        Scenario s = scenario(2);
        s.projectId = propose(s.student(0), s.editionId, "First idea", List.of(s.student(1)));
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());

        decide(s.supervisor, s.projectId, "REJECT", "Out of scope.", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("REJECTED"))
                .andExpect(jsonPath("$.reviewComment").value("Out of scope."));

        long second = propose(s.student(0), s.editionId, "Second idea", List.of(s.student(1)));
        assertThat(second).isNotEqualTo(s.projectId);
        mvc.perform(get("/api/projects/mine").with(as(s.student(0).token())))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second));
        mvc.perform(get("/api/projects/candidates").param("editionId", String.valueOf(s.editionId)).with(as(s.student(0).token())))
                .andExpect(status().isOk());
    }

    @Test
    void changesRequestedCanBeEditedAndResubmitted() throws Exception {
        Scenario s = scenario(3);
        s.projectId = propose(s.student(0), s.editionId, "Needs work", List.of(s.student(1)));
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());
        decide(s.supervisor, s.projectId, "REQUEST_CHANGES", "Please add a third student.", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CHANGES_REQUESTED"));

        mvc.perform(get("/api/projects/candidates").param("editionId", String.valueOf(s.editionId)).with(as(s.student(0).token())))
                .andExpect(jsonPath("$[?(@.id == " + s.student(1).id() + ")]").exists());

        mvc.perform(put("/api/projects/" + s.projectId).with(as(s.student(0).token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theme\":\"Better theme\",\"summary\":\"A summary that is long enough to pass the thirty character minimum.\","
                                + "\"memberIds\":" + ids(s.students) + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PROPOSED"))
                .andExpect(jsonPath("$.theme").value("Better theme"))
                .andExpect(jsonPath("$.members.length()").value(3))
                .andExpect(jsonPath("$.reviewComment").doesNotExist());

        // editing is only possible while changes are requested
        mvc.perform(put("/api/projects/" + s.projectId).with(as(s.student(0).token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theme\":\"Again\",\"summary\":\"A summary that is long enough to pass the thirty character minimum.\","
                                + "\"memberIds\":" + ids(s.students) + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
    }

    @Test
    void illegalTransitionsAnswerConflictWithACode() throws Exception {
        Scenario s = scenario(2);
        s.projectId = propose(s.student(0), s.editionId, "An idea", List.of(s.student(1)));

        // deciding before the evaluation started
        assertCode(decide(s.supervisor, s.projectId, "APPROVE", "ok", s.supervisor.id()), 409, "ILLEGAL_TRANSITION");
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());
        // starting twice
        assertCode(startEvaluation(s.supervisor, s.projectId), 409, "ILLEGAL_TRANSITION");
        // scheduling before the final submission
        Person admin = new Person(userRepository.findByUsername(ADMIN_USERNAME).orElseThrow(), s.admin);
        assertCode(schedule(admin, s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)), 409, "NOT_SCHEDULABLE");
        // grading before the defence
        mvc.perform(get("/api/projects/" + s.projectId + "/grading").with(as(s.supervisor.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void decisionsAreValidated() throws Exception {
        Scenario s = scenario(2);
        s.projectId = propose(s.student(0), s.editionId, "An idea", List.of(s.student(1)));
        startEvaluation(s.supervisor, s.projectId).andExpect(status().isOk());

        decide(s.supervisor, s.projectId, "REJECT", "no", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("comment"));
        decide(s.supervisor, s.projectId, "APPROVE", "", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("supervisorId"));
        decide(s.supervisor, s.projectId, "APPROVE", "", s.student(0).id()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("supervisorId"));
        assertThat(stateOf(s.supervisor.token(), s.projectId)).isEqualTo("UNDER_EVALUATION");
    }

    @Test
    void groupRulesAreEnforced() throws Exception {
        Scenario s = scenario(4);
        Person outsider = person(newStudent());

        // too small, too large, not enrolled
        proposeRaw(s.student(0), s.editionId, "Alone", List.of()).andExpect(status().isBadRequest());
        proposeRaw(s.student(0), s.editionId, "Alone", List.of(s.student(0).id())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("memberIds"));
        proposeRaw(s.student(0), s.editionId, "With an outsider", List.of(outsider.id())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value(containsString("not enrolled")));
        proposeRaw(s.student(0), s.editionId, "Too many", List.of(1L, 2L, 3L, 4L, 5L, 6L)).andExpect(status().isBadRequest());

        long project = propose(s.student(0), s.editionId, "Taken", List.of(s.student(1)));

        // a student can be in one active project per edition
        assertCode(proposeRaw(s.student(1), s.editionId, "Second", List.of(s.student(2).id())), 409, "ALREADY_IN_PROJECT");
        proposeRaw(s.student(2), s.editionId, "Steals a member", List.of(s.student(1).id())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value(containsString("already belongs")));

        mvc.perform(get("/api/projects/candidates").param("editionId", String.valueOf(s.editionId)).with(as(s.student(2).token())))
                .andExpect(jsonPath("$.length()").value(2));
        assertThat(project).isPositive();
    }

    @Test
    void finalSubmissionIsBlockedAfterTheDeadlineButIntermediateOnesAreOnlyFlaggedLate() throws Exception {
        Scenario s = scenario(2, "2020-05-31T23:59:00Z");
        long past = createMilestone(s.admin, s.editionId, "Milestone 0", "INTERMEDIATE", "2020-01-01T00:00:00Z");
        toSupervisorAssigned(s);

        upload(s.student(0), s.projectId, past, "late.pdf", pdfBytes("late")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.late").value(true));
        assertCode(upload(s.student(0), s.projectId, s.finalMilestone, "final.pdf", pdfBytes("final")),
                409, "FINAL_DEADLINE_PASSED");
        assertThat(stateOf(s.student(0).token(), s.projectId)).isEqualTo("IN_PROGRESS");
    }

    @Test
    void finalSubmissionDirectlyAfterApprovalPassesThroughInProgress() throws Exception {
        Scenario s = scenario(2);
        toSupervisorAssigned(s);

        uploadOk(s.student(0), s.projectId, s.finalMilestone);

        assertThat(stateOf(s.student(0).token(), s.projectId)).isEqualTo("FINAL_SUBMITTED");
        mvc.perform(get("/api/projects/" + s.projectId + "/events").with(as(s.student(0).token())))
                .andExpect(jsonPath("$[?(@.action == 'Started project work')]").exists());
    }

    @Test
    void submissionsAreRefusedUntilTheProjectHasASupervisor() throws Exception {
        Scenario s = scenario(2);
        s.projectId = propose(s.student(0), s.editionId, "An idea", List.of(s.student(1)));

        assertCode(upload(s.student(0), s.projectId, s.milestoneOne, "a.pdf", pdfBytes("a")), 409, "PROJECT_NOT_OPEN");
    }

    @Test
    void aProfessorCannotBeDoubleBooked() throws Exception {
        Scenario first = scenario(2);
        toFinalSubmitted(first);
        schedule(first.supervisor, first.projectId, DEFENCE_DATE, "10:00", ids(first.jury)).andExpect(status().isOk());

        Scenario second = scenario(2);
        toFinalSubmitted(second);
        List<Long> sharedMember = List.of(first.jury.get(0).id(), second.jury.get(1).id(), second.jury.get(2).id());

        assertCode(schedule(second.supervisor, second.projectId, DEFENCE_DATE, "10:30", sharedMember), 409, "JURY_DOUBLE_BOOKED");
        assertCode(schedule(second.supervisor, second.projectId, DEFENCE_DATE, "09:30", sharedMember), 409, "JURY_DOUBLE_BOOKED");
        assertThat(stateOf(second.supervisor.token(), second.projectId)).isEqualTo("FINAL_SUBMITTED");

        // the slot right after the first defence (10:00 + 45 min) is free
        schedule(second.supervisor, second.projectId, DEFENCE_DATE, "10:45", sharedMember).andExpect(status().isOk());
    }

    @Test
    void theJuryHasExactlyThreeDistinctProfessors() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        Person student = s.student(0);

        schedule(s.supervisor, s.projectId, DEFENCE_DATE, "10:00", List.of(s.jury.get(0).id(), s.jury.get(1).id()))
                .andExpect(status().isBadRequest());
        schedule(s.supervisor, s.projectId, DEFENCE_DATE, "10:00",
                List.of(s.jury.get(0).id(), s.jury.get(0).id(), s.jury.get(1).id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("juryIds"));
        schedule(s.supervisor, s.projectId, DEFENCE_DATE, "10:00",
                List.of(s.jury.get(0).id(), s.jury.get(1).id(), student.id()))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/projects/" + s.projectId + "/defence").with(as(s.supervisor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2001-01-01\",\"time\":\"10:00\",\"room\":\"B2\",\"durationMin\":45,\"juryIds\":" + ids(s.jury) + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("date"));
    }

    @Test
    void anAdminCanScheduleAndTheDefenceCanBeRescheduledUntilTheSessionIsClosed() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        Person admin = new Person(userRepository.findByUsername(ADMIN_USERNAME).orElseThrow(), s.admin);

        schedule(admin, s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isOk());
        schedule(admin, s.projectId, DEFENCE_DATE, "14:00", ids(s.jury)).andExpect(status().isOk())
                .andExpect(jsonPath("$.startsAt").value("2099-06-18T14:00:00Z"));
        assertThat(stateOf(s.admin, s.projectId)).isEqualTo("DEFENCE_SCHEDULED");

        closeSession(s.jury.get(0), s, sessionJson(s, true, true)).andExpect(status().isOk());
        assertCode(schedule(admin, s.projectId, DEFENCE_DATE, "15:00", ids(s.jury)), 409, "NOT_SCHEDULABLE");
    }

    @Test
    void theSessionNeedsAStudentAndAJuryMemberPresentToClose() throws Exception {
        Scenario s = scenario(2);
        toDefenceScheduled(s);

        closeSession(s.jury.get(0), s, sessionJson(s, false, true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value("At least one student must be present"));
        closeSession(s.jury.get(0), s, sessionJson(s, true, false)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value("At least one jury member must be present"));
        assertThat(stateOf(s.supervisor.token(), s.projectId)).isEqualTo("DEFENCE_SCHEDULED");

        // saving without closing is allowed and keeps the session open
        mvc.perform(put("/api/projects/" + s.projectId + "/session").with(as(s.jury.get(0).token()))
                        .contentType(MediaType.APPLICATION_JSON).content(sessionJson(s, false, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(false));
        closeSession(s.jury.get(1), s, sessionJson(s, true, true)).andExpect(status().isOk());
        assertCode(closeSession(s.jury.get(1), s, sessionJson(s, true, true)), 409, "SESSION_CLOSED");
    }

    @Test
    void sessionRecordsAreCheckedAgainstTheProject() throws Exception {
        Scenario s = scenario(2);
        toDefenceScheduled(s);
        Person stranger = person(newStudent());
        String body = "{\"attendance\":[{\"personId\":" + stranger.id() + ",\"role\":\"STUDENT\",\"present\":true}],\"times\":[],\"behaviour\":[]}";

        closeSession(s.jury.get(0), s, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("attendance"));
        mvc.perform(get("/api/projects/" + s.projectId + "/session").with(as(s.jury.get(0).token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attendance.length()").value(6))
                .andExpect(jsonPath("$.times[0].party").exists());
    }

    @Test
    void gradingIsRefusedUntilTheCriteriaWeightsAddUpTo100() throws Exception {
        Scenario s = scenario(2, FUTURE_FINAL_DEADLINE);
        // one criterion of 60 only: incomplete
        mvc.perform(post("/api/editions/" + s.editionId + "/criteria").with(as(s.admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Only one\",\"weight\":60,\"scaleMin\":0,\"scaleMax\":20}"))
                .andExpect(status().isCreated());
        toDefended(s);

        assertCode(submitScores(s.jury.get(0), s.projectId, "{\"scores\":{}}"), 409, "CRITERIA_INCOMPLETE");
        mvc.perform(put("/api/projects/" + s.projectId + "/grading/scores").with(as(s.jury.get(0).token()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scores\":{}}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRITERIA_INCOMPLETE"));
        assertThat(stateOf(s.supervisor.token(), s.projectId)).isEqualTo("DEFENDED");
    }

    @Test
    void scoresAreValidatedAndASubmittedSheetIsLocked() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);
        Person member = s.jury.get(0);
        long criterion = s.criteria.get(0);
        long student = s.student(0).id();

        // out of range, unknown student, incomplete submit
        mvc.perform(put("/api/projects/" + s.projectId + "/grading/scores").with(as(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scores\":{\"" + student + "\":{\"" + criterion + "\":21}}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value(student + "-" + criterion));
        mvc.perform(put("/api/projects/" + s.projectId + "/grading/scores").with(as(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scores\":{\"999999\":{\"" + criterion + "\":10}}}"))
                .andExpect(status().isBadRequest());
        submitScores(member, s.projectId, "{\"scores\":{\"" + student + "\":{\"" + criterion + "\":10}}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[?(@.message == 'Required')]").exists());

        // a partial save is fine and visible to its author only
        mvc.perform(put("/api/projects/" + s.projectId + "/grading/scores").with(as(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scores\":{\"" + student + "\":{\"" + criterion + "\":10}}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members[0].scores['" + student + "']['" + criterion + "']").value(10));
        mvc.perform(get("/api/projects/" + s.projectId + "/grading").with(as(s.jury.get(1).token())))
                .andExpect(jsonPath("$.members[0].scores").doesNotExist())
                .andExpect(jsonPath("$.members[1].scores").exists());

        submitScores(member, s.projectId, flatScores(s, 15, 15)).andExpect(status().isOk());
        assertCode(submitScores(member, s.projectId, flatScores(s, 20, 20)), 409, "ALREADY_SUBMITTED");
        // once submitted, the sheet is visible to the other members
        mvc.perform(get("/api/projects/" + s.projectId + "/grading").with(as(s.jury.get(1).token())))
                .andExpect(jsonPath("$.members[0].submitted").value(true))
                .andExpect(jsonPath("$.members[0].scores").exists());
    }

    @Test
    void everyStepIsRestrictedByRoleAndRelationship() throws Exception {
        Scenario s = scenario(2);
        toDefended(s);
        Person otherStudent = person(newStudent());
        Person otherProfessor = person(newProfessor());
        long project = s.projectId;

        // students cannot evaluate, schedule, grade or read the jury records
        startEvaluation(s.student(0), project).andExpect(status().isForbidden());
        decide(s.student(0), project, "APPROVE", "ok", s.supervisor.id()).andExpect(status().isForbidden());
        schedule(s.student(0), project, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isForbidden());
        submitScores(s.student(0), project, flatScores(s, 10, 10)).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/session").with(as(s.student(0).token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/minutes").with(as(s.student(0).token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/minutes.pdf").with(as(s.student(0).token()))).andExpect(status().isForbidden());

        // a student outside the group cannot even read the project
        mvc.perform(get("/api/projects/" + project).with(as(otherStudent.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/events").with(as(otherStudent.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/deliverables").with(as(otherStudent.token()))).andExpect(status().isForbidden());

        // professors who are neither jury nor supervisor nor admin see no defence records and cannot grade or close
        mvc.perform(get("/api/projects/" + project + "/session").with(as(otherProfessor.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/grading").with(as(otherProfessor.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/grades").with(as(otherProfessor.token()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + project + "/minutes.pdf").with(as(otherProfessor.token()))).andExpect(status().isForbidden());
        submitScores(otherProfessor, project, flatScores(s, 10, 10)).andExpect(status().isForbidden());
        mvc.perform(post("/api/projects/" + project + "/close").with(as(otherProfessor.token()))).andExpect(status().isForbidden());
        // the supervisor is not on the jury, so cannot grade or record the session
        submitScores(s.supervisor, project, flatScores(s, 10, 10)).andExpect(status().isForbidden());
        closeSession(s.supervisor, s, sessionJson(s, true, true)).andExpect(status().isForbidden());
        // but may read the record
        mvc.perform(get("/api/projects/" + project + "/session").with(as(s.supervisor.token()))).andExpect(status().isOk());
        mvc.perform(get("/api/projects/" + project + "/grading").with(as(s.supervisor.token()))).andExpect(status().isOk());
        // an administrator may read everything
        mvc.perform(get("/api/projects/" + project + "/minutes").with(as(s.admin))).andExpect(status().isOk());
    }

    @Test
    void scheduleIsLimitedToTheSupervisorOrAnAdmin() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);
        Person otherProfessor = person(newProfessor());

        schedule(otherProfessor, s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isForbidden());
        schedule(s.jury.get(0), s.projectId, DEFENCE_DATE, "10:00", ids(s.jury)).andExpect(status().isForbidden());
        assertThat(stateOf(s.supervisor.token(), s.projectId)).isEqualTo("FINAL_SUBMITTED");
    }

    @Test
    void projectsAreInvisibleWithoutATokenAndKnownErrorsUseJson() throws Exception {
        mvc.perform(get("/api/projects/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/projects/999999").with(as(adminToken()))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/projects").param("states", "NOPE").with(as(professorToken())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
        mvc.perform(get("/api/projects/mine").with(as(professorToken()))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects").with(as(studentToken()))).andExpect(status().isForbidden());
    }

    @Test
    void supervisedProjectsShowWhatNeedsAttention() throws Exception {
        Scenario s = scenario(2);
        toFinalSubmitted(s);

        mvc.perform(get("/api/projects/supervised").with(as(s.supervisor.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].project.id").value(s.projectId))
                .andExpect(jsonPath("$[0].awaitingReview").value(2))
                .andExpect(jsonPath("$[0].needsDefence").value(true));
    }

    @Test
    void myEditionsListsEnrolmentsForStudentsAndAllForProfessors() throws Exception {
        Scenario s = scenario(2);

        mvc.perform(get("/api/editions/mine").with(as(s.student(0).token())))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(s.editionId));
        mvc.perform(get("/api/editions/mine").with(as(s.supervisor.token())))
                .andExpect(jsonPath("$[?(@.id == " + s.editionId + ")]").exists());
    }
}
