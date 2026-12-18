package pt.ua.juryflow.demo;

import static pt.ua.juryflow.demo.DemoDataSeeder.at;
import static pt.ua.juryflow.demo.DemoDataSeeder.daysAgo;
import static pt.ua.juryflow.demo.DemoDataSeeder.targets;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

/**
 * The current edition (2026/2027): at least one project in every workflow state, so that every screen has data.
 * The student who submits a proposal is the first name of the group.
 */
final class DemoCurrentEdition {

    private final DemoProjectFlow flow;
    private final DemoTimeline timeline;

    DemoCurrentEdition(DemoProjectFlow flow, DemoTimeline timeline) {
        this.flow = flow;
        this.timeline = timeline;
    }

    void seed(long ed) {
        // IN_PROGRESS: supervised by Carlos, the first milestone submitted and commented, waiting for his review.
        long occupancy = flow.propose(ed, "Smart campus occupancy monitor",
                "Sensors and a dashboard that show how full each study room is, to help students find a free space.",
                "ana", "carla", "diogo");
        flow.approve(occupancy, "carlos", "Good scope for the semester.");
        long first = flow.submit(occupancy, "ana", ed, 1, "First version of the architecture and the sensor choice.");
        flow.comment("carlos", first, "Please detail the data model.");
        timeline.retime(occupancy, daysAgo(45), 3, null, daysAgo(3));

        // PROPOSED: waiting for a professor to start the evaluation.
        long library = flow.propose(ed, "Library seat booking app",
                "A mobile-friendly web app to reserve seats in the library with check-in by QR code and automatic release.",
                "bruno", "eva");
        timeline.retime(library, daysAgo(2), 1, null, daysAgo(1));

        // UNDER_EVALUATION
        long wellbeing = flow.propose(ed, "Student wellbeing check-in",
                "Anonymous weekly check-in form for students with aggregated reports for the course coordination.",
                "filipe", "gina");
        flow.startEvaluation(wellbeing);
        timeline.retime(wellbeing, daysAgo(6), 3, null, daysAgo(5));

        // CHANGES_REQUESTED: the students must resubmit.
        long tutoring = flow.propose(ed, "Peer tutoring marketplace",
                "A platform where senior students offer tutoring hours and juniors book them, with ratings and a simple calendar.",
                "iris", "joao");
        flow.requestChanges(tutoring, "Please define how tutors are verified and what the minimum viable version is.");
        timeline.retime(tutoring, daysAgo(12), 4, null, daysAgo(8));

        // FINAL_SUBMITTED: the final report is in; Rui must schedule the defence.
        long routes = toFinalSubmission(ed, "Accessible route planner for the campus",
                "A route planner that avoids stairs and closed lifts, using crowd-sourced reports from wheelchair users.",
                "rui", false, "katia", "luis");
        timeline.retime(routes, daysAgo(70), 5, null, daysAgo(2));

        // DEFENCE_SCHEDULED: jury of three, the session is not recorded yet (the defence is in ten days).
        long energy = toFinalSubmission(ed, "Energy dashboard for student residences",
                "Live consumption of electricity and water per residence floor, with weekly comparisons and saving tips.",
                "sofia", true, "marco", "nuno", "olga");
        flow.scheduleDefence(energy, "sofia", 10, "10:00", "Room B.2.14", "carlos", "rui", "marta");
        timeline.retime(energy, daysAgo(95), 6, null, daysAgo(4));

        // DEFENDED: the session is closed, the jury has not graded yet.
        long lostFound = toFinalSubmission(ed, "Lost and found platform",
                "A web platform where students report lost items and staff register found ones, with photo matching.",
                "carlos", true, "paulo", "rita");
        flow.scheduleDefence(lostFound, "carlos", 40, "10:00", "Room B.2.14", "marta", "rui", "sofia");
        flow.closeSession(lostFound, "marta", "carlos", List.of("paulo", "rita"), List.of("marta", "rui", "sofia"));
        timeline.retime(lostFound, daysAgo(110), 4, at(LocalDate.now(ZoneOffset.UTC).minusDays(2), 10), daysAgo(2));

        // CLOSED: graded by the three jury members, the minutes are official.
        long bikes = toFinalSubmission(ed, "Campus bike sharing analytics",
                "Analysis of the campus bike sharing trips with a dashboard on demand, station balance and idle bikes.",
                "rui", true, "sara", "tiago", "ursula");
        flow.scheduleDefence(bikes, "rui", 41, "14:00", "Room B.2.15", "carlos", "marta", "sofia");
        flow.closeSession(bikes, "carlos", "rui", List.of("sara", "tiago", "ursula"), List.of("carlos", "marta", "sofia"));
        flow.grade(bikes, ed, targets("sara", 16.1, "tiago", 15.4, "ursula", 14.8), "carlos", "marta", "sofia");
        flow.closeProject(bikes, "carlos");
        timeline.retime(bikes, daysAgo(140), 8, at(LocalDate.now(ZoneOffset.UTC).minusDays(21), 14), daysAgo(21));
        // hugo has no group yet: he can submit a proposal in the demo.
    }

    /** Approved, milestones 1 and 2 submitted and acknowledged, final report submitted (and acknowledged when asked). */
    private long toFinalSubmission(long ed, String theme, String summary, String supervisor, boolean acknowledgeFinal, String... students) {
        String author = students[0];
        long id = flow.propose(ed, theme, summary, author, Arrays.copyOfRange(students, 1, students.length));
        flow.approve(id, supervisor, "Approved. Keep the scope as described.");
        flow.acknowledge(supervisor, flow.submit(id, author, ed, 1, "Architecture and first results."));
        flow.acknowledge(supervisor, flow.submit(id, author, ed, 2, "Working prototype with the main features."));
        long finalSubmission = flow.submit(id, author, ed, 3, "Final report and source code.");
        if (acknowledgeFinal) {
            flow.acknowledge(supervisor, finalSubmission);
        }
        return id;
    }
}
