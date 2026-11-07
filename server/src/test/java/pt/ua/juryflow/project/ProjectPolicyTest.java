package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Authorization rules: role AND relationship to the project. */
class ProjectPolicyTest {

    private static final ProjectRelations MEMBER = new ProjectRelations(true, false, false, true, false, false);
    private static final ProjectRelations OTHER_STUDENT = ProjectRelations.none(true, false, false);
    private static final ProjectRelations SUPERVISOR = new ProjectRelations(false, true, false, false, true, false);
    private static final ProjectRelations JURY = new ProjectRelations(false, true, false, false, false, true);
    private static final ProjectRelations OTHER_PROFESSOR = ProjectRelations.none(false, true, false);
    private static final ProjectRelations ADMIN = ProjectRelations.none(false, true, true);

    @Test
    void studentsSeeOnlyTheirOwnProjectWhileEveryProfessorCanRead() {
        assertThat(ProjectPolicy.canView(MEMBER)).isTrue();
        assertThat(ProjectPolicy.canView(OTHER_STUDENT)).isFalse();
        assertThat(ProjectPolicy.canView(SUPERVISOR)).isTrue();
        assertThat(ProjectPolicy.canView(OTHER_PROFESSOR)).isTrue();
        assertThat(ProjectPolicy.canView(ADMIN)).isTrue();
    }

    @Test
    void onlyProfessorsEvaluate() {
        assertThat(ProjectPolicy.canEvaluate(OTHER_PROFESSOR)).isTrue();
        assertThat(ProjectPolicy.canEvaluate(ADMIN)).isTrue();
        assertThat(ProjectPolicy.canEvaluate(MEMBER)).isFalse();
        assertThat(ProjectPolicy.canEvaluate(OTHER_STUDENT)).isFalse();
    }

    @Test
    void onlyGroupMembersEditTheProposalAndSubmitDeliverables() {
        assertThat(ProjectPolicy.canEditProposal(MEMBER)).isTrue();
        assertThat(ProjectPolicy.canSubmitDeliverable(MEMBER)).isTrue();
        for (ProjectRelations other : new ProjectRelations[] {OTHER_STUDENT, SUPERVISOR, JURY, OTHER_PROFESSOR, ADMIN}) {
            assertThat(ProjectPolicy.canEditProposal(other)).isFalse();
            assertThat(ProjectPolicy.canSubmitDeliverable(other)).isFalse();
        }
    }

    @Test
    void filesAreReadableByTheGroupSupervisorJuryAndAdmins() {
        assertThat(ProjectPolicy.canReadDeliverables(MEMBER)).isTrue();
        assertThat(ProjectPolicy.canReadDeliverables(SUPERVISOR)).isTrue();
        assertThat(ProjectPolicy.canReadDeliverables(JURY)).isTrue();
        assertThat(ProjectPolicy.canReadDeliverables(ADMIN)).isTrue();
        assertThat(ProjectPolicy.canReadDeliverables(OTHER_STUDENT)).isFalse();
        assertThat(ProjectPolicy.canReadDeliverables(OTHER_PROFESSOR)).isFalse();
    }

    @Test
    void onlyTheSupervisorOfTheProjectReviewsDeliverables() {
        assertThat(ProjectPolicy.canReviewDeliverables(SUPERVISOR)).isTrue();
        assertThat(ProjectPolicy.canReviewDeliverables(ADMIN)).isFalse();
        assertThat(ProjectPolicy.canReviewDeliverables(JURY)).isFalse();
        assertThat(ProjectPolicy.canReviewDeliverables(OTHER_PROFESSOR)).isFalse();
        assertThat(ProjectPolicy.canReviewDeliverables(MEMBER)).isFalse();
        // a student whose flags are inconsistent still cannot review
        assertThat(ProjectPolicy.canReviewDeliverables(new ProjectRelations(true, false, false, false, true, false))).isFalse();
    }

    @Test
    void onlyTheSupervisorOrAnAdminSchedules() {
        assertThat(ProjectPolicy.canSchedule(SUPERVISOR)).isTrue();
        assertThat(ProjectPolicy.canSchedule(ADMIN)).isTrue();
        assertThat(ProjectPolicy.canSchedule(JURY)).isFalse();
        assertThat(ProjectPolicy.canSchedule(OTHER_PROFESSOR)).isFalse();
        assertThat(ProjectPolicy.canSchedule(MEMBER)).isFalse();
    }

    @Test
    void theDefenceRecordIsForJurySupervisorAndAdmins() {
        assertThat(ProjectPolicy.canReadDefenceRecord(JURY)).isTrue();
        assertThat(ProjectPolicy.canReadDefenceRecord(SUPERVISOR)).isTrue();
        assertThat(ProjectPolicy.canReadDefenceRecord(ADMIN)).isTrue();
        assertThat(ProjectPolicy.canReadDefenceRecord(OTHER_PROFESSOR)).isFalse();
        assertThat(ProjectPolicy.canReadDefenceRecord(MEMBER)).isFalse();
    }

    @Test
    void onlyJuryMembersRecordTheSessionAndGrade() {
        assertThat(ProjectPolicy.canRecordSession(JURY)).isTrue();
        assertThat(ProjectPolicy.canGrade(JURY)).isTrue();
        for (ProjectRelations other : new ProjectRelations[] {SUPERVISOR, ADMIN, OTHER_PROFESSOR, MEMBER}) {
            assertThat(ProjectPolicy.canRecordSession(other)).isFalse();
            assertThat(ProjectPolicy.canGrade(other)).isFalse();
        }
    }

    @Test
    void theJuryOrAnAdminClosesTheProject() {
        assertThat(ProjectPolicy.canClose(JURY)).isTrue();
        assertThat(ProjectPolicy.canClose(ADMIN)).isTrue();
        assertThat(ProjectPolicy.canClose(SUPERVISOR)).isFalse();
        assertThat(ProjectPolicy.canClose(OTHER_PROFESSOR)).isFalse();
        assertThat(ProjectPolicy.canClose(MEMBER)).isFalse();
    }
}
