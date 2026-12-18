package pt.ua.juryflow.demo;

import static pt.ua.juryflow.demo.DemoDataSeeder.at;
import static pt.ua.juryflow.demo.DemoDataSeeder.juryWithout;
import static pt.ua.juryflow.demo.DemoDataSeeder.targets;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The finished edition 2025/2026: nine projects, two rejected, six closed with grades in all four buckets, one unfinished.
 * Proposals were submitted in October and November 2025, approvals followed after 2 to 12 days, defences were in June 2026.
 */
final class DemoPastEdition {

    private enum Outcome { REJECTED, CLOSED, UNFINISHED }

    private record Spec(String theme, String summary, Outcome outcome, String supervisor, String proposed, int decisionDays,
            String defenceDate, int defenceHour, double[] grades, String comment, String... students) {
    }

    private static final List<Spec> SPECS = List.of(
            new Spec("Smart parking guidance",
                    "Sensors at the campus car parks and a map that guides drivers to the nearest free space.",
                    Outcome.CLOSED, "carlos", "2025-10-06", 3, "2026-06-08", 10, new double[] {15.3, 15.7, 15.0}, null,
                    "andre", "beatriz", "claudio"),
            new Spec("Hospital queue predictor",
                    "Predict waiting times in the university hospital emergency room from historical arrival data.",
                    Outcome.REJECTED, null, "2025-10-08", 5, null, 0, null,
                    "The scope is too large for one semester and the data is not available. Please narrow it down.",
                    "daniela", "emanuel"),
            new Spec("Recycling bin telemetry",
                    "Fill-level sensors in the campus recycling bins and a collection route optimiser for the cleaning staff.",
                    Outcome.CLOSED, "rui", "2025-10-13", 7, "2026-06-09", 14, new double[] {12.6, 13.0, 12.3}, null,
                    "fabio", "graca", "henrique"),
            new Spec("Open-data air quality map",
                    "A public map and API that combine the open air quality stations around the city with campus sensors.",
                    Outcome.CLOSED, "sofia", "2025-10-15", 2, "2026-06-10", 10, new double[] {17.4, 17.8}, null,
                    "ines", "jorge"),
            new Spec("Exam scheduling optimiser",
                    "Generate exam timetables without clashes for students and rooms, with a constraint solver and a web editor.",
                    Outcome.CLOSED, "marta", "2025-10-20", 12, "2026-06-12", 14, new double[] {8.9, 9.3, 8.6}, null,
                    "laura", "miguel", "nadia"),
            new Spec("Gamified onboarding app",
                    "A mobile game that guides first-year students around the campus and the administrative services.",
                    Outcome.REJECTED, null, "2025-10-22", 4, null, 0, null,
                    "Too similar to an existing campus app. Propose a clear research question or a different problem.",
                    "oscar", "patricia"),
            new Spec("Greenhouse monitoring kit",
                    "A low-cost kit that measures temperature, humidity and soil moisture and sends alerts to the gardeners.",
                    Outcome.CLOSED, "carlos", "2025-10-27", 5, "2026-06-15", 10, new double[] {11.2, 11.6}, null,
                    "ricardo", "simao"),
            new Spec("Podcast transcription tool",
                    "Upload a lecture recording, get a searchable transcript with chapters and a summary for revision.",
                    Outcome.CLOSED, "rui", "2025-11-03", 9, "2026-06-16", 14, new double[] {14.1, 14.5}, null,
                    "telma", "vasco"),
            new Spec("Crowd-sourced campus map",
                    "Students add and correct rooms, shortcuts and accessibility information on an indoor campus map.",
                    Outcome.UNFINISHED, "marta", "2025-11-05", 6, null, 0, null, null,
                    "xavier", "daniela"));

    private final DemoProjectFlow flow;
    private final DemoTimeline timeline;

    DemoPastEdition(DemoProjectFlow flow, DemoTimeline timeline) {
        this.flow = flow;
        this.timeline = timeline;
    }

    void seed(long ed) {
        for (int i = 0; i < SPECS.size(); i++) {
            seedProject(ed, SPECS.get(i), i);
        }
        // The deadlines are moved into the past academic year only now (see DemoDataSeeder.seedCatalogue).
        timeline.pastEdition(ed, at(LocalDate.of(2025, 9, 1), 9), List.of(
                at(LocalDate.of(2025, 12, 15), 23), at(LocalDate.of(2026, 3, 20), 23), at(LocalDate.of(2026, 5, 29), 23)));
    }

    private void seedProject(long ed, Spec spec, int index) {
        String author = spec.students()[0];
        String[] others = Arrays.copyOfRange(spec.students(), 1, spec.students().length);
        long id = flow.propose(ed, spec.theme(), spec.summary(), author, others);
        Instant proposedAt = at(LocalDate.parse(spec.proposed()), 10);
        Instant decisionAt = proposedAt.plusSeconds(86400L * spec.decisionDays());

        switch (spec.outcome()) {
            case REJECTED -> {
                flow.reject(id, spec.comment());
                timeline.retime(id, proposedAt, spec.decisionDays(), null, decisionAt);
            }
            case UNFINISHED -> {
                flow.approve(id, spec.supervisor(), "Approved. Please deliver the first milestone on time.");
                long first = flow.submit(id, author, ed, 1, "Architecture and first results.");
                flow.comment(spec.supervisor(), first, "The data model is missing, please add it before the next milestone.");
                timeline.retime(id, proposedAt, spec.decisionDays(), null, at(LocalDate.of(2026, 3, 1), 12));
            }
            case CLOSED -> {
                String supervisor = spec.supervisor();
                flow.approve(id, supervisor, "Approved. Keep the scope as described.");
                flow.acknowledge(supervisor, flow.submit(id, author, ed, 1, "Architecture and first results."));
                flow.acknowledge(supervisor, flow.submit(id, author, ed, 2, "Working prototype with the main features."));
                flow.acknowledge(supervisor, flow.submit(id, author, ed, 3, "Final report and source code."));

                String[] jury = juryWithout(supervisor);
                // Scheduled on a different future day per project (the service only accepts the future and refuses jury
                // double bookings); the real date, in June 2026, is set by the timeline.
                flow.scheduleDefence(id, supervisor, 50 + index, spec.defenceHour() + ":00", "Room B.2.1" + (index % 4), jury);
                flow.closeSession(id, jury[0], supervisor, List.of(spec.students()), List.of(jury));
                Map<String, Double> targets = new LinkedHashMap<>();
                List<String> students = new ArrayList<>(List.of(spec.students()));
                for (int s = 0; s < students.size(); s++) {
                    targets.put(students.get(s), spec.grades()[s]);
                }
                flow.grade(id, ed, targets, jury);
                flow.closeProject(id, jury[0]);
                timeline.retime(id, proposedAt, spec.decisionDays(), at(LocalDate.parse(spec.defenceDate()), spec.defenceHour()), decisionAt);
            }
        }
    }
}
