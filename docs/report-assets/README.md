# Report assets

Source material for the JuryFlow final report: tables, lists, diagrams and structured facts taken from the repository (commit `b7a372a`, 2026-11-07 state), its git history, the GitHub pull requests and runs of `Koi725/juryflow-dev`, and the existing docs. No report prose. Generated on 2026-11-08.

## Index

| File | Content |
|---|---|
| [requirements.md](requirements.md) | FR-01 to FR-22 and NFR-01 to NFR-07: ID, requirement, type, status, evidence; list of differences from `docs/traceability.md` |
| [use-cases.md](use-cases.md) | Catalogue of 24 use cases and one sheet each (actors, preconditions, trigger, postconditions, rules, exceptions with error codes, endpoints, screens); `Main flow` and `Alternative flows` left empty |
| [functional-mapping.md](functional-mapping.md) | UC - FR - screen - endpoint - test table, and the reverse FR to UC view |
| [gantt/gantt.puml](gantt/gantt.puml), [gantt.png](gantt/gantt.png), [gantt.svg](gantt/gantt.svg) | PlantUML Gantt chart |
| [gantt/gantt.md](gantt/gantt.md) | Data source of every bar, limits of the data |
| [tasks.md](tasks.md) | Task table: completed (real dates and PRs) and planned (indicative) |
| [tests.md](tests.md) | Suite inventory, test classes per module, representative test cases per FR, and the executed-versus-annotated breakdown (381 + 178 executed, re-run 2026-11-08) |
| [screenshots.md](screenshots.md) | Catalogue of `client/screenshots/final/` (21) and `client/screenshots/e2e/` (41) |
| [javafx-changes.md](javafx-changes.md) | **Read first for 1.2.0**: every fact that changed with the JavaFX client (technology, versions, tests, screens, diagrams) and which files of this pack are still the 1.1.0 state |
| [architecture-facts.md](architecture-facts.md) | Stack versions, modules, counts, security measures, deployment components |
| [quality-facts.md](quality-facts.md) | Test totals, JaCoCo coverage (overall and per feature package), CI status, limitations, what was verified only by hand or not at all |
| [data/](data/) | CSV copies: `requirements.csv`, `use-cases.csv`, `functional-mapping.csv`, `tasks.csv`, `screenshots.csv`, `server-test-counts.csv`, `coverage.csv` |

## Decisions

- The repository was taken from `~/Desktop/juryflow/backend` (branch `feature/report-assets`); a folder named `juryflow-backend` does not exist on this machine.
- IDs UC-01 to UC-24 are assigned in this pack in the declaration order of `docs/diagrams/01-use-cases.puml`; the diagram has no numbers.
- Statuses of requirements follow `docs/traceability.md`, which was re-checked and corrected on 2026-11-08 against the current code (version 2 of this pack).
- Gantt: all completed work is on one day (the only day in the git history); planned windows are indicative placeholders and are marked "PLANNED". The presentation has no bar because its date is unknown.
- Server test results are from `mvn clean verify` runs of 2026-11-08: 381 unit + 178 integration at `b7a372a`, and 397 unit + 187 integration after the hardening batch (all passed); coverage is from the second run. Client, desktop and e2e figures are the ones recorded in `docs/testing.md`.
- Counts are static (`grep`, `find`, `wc`) except the executed server test counts; no JDK is installed on this machine, the Maven build ran in a container.

## Decisions of the hardening batch (version 3)

- Layering rules found no violation, so no production code was changed for them. The feature-package cycles (two groups) are documented in `docs/domain.md` and pinned by a test instead of being removed: breaking them needs interfaces or events between features, which is more than a small change.
- The minutes signature block is anchored at the bottom margin of the last page (it used to follow the final grades table). When the content leaves no room for it, it goes on a page of its own; a typical two-student document therefore has two pages. This was done so that "signature lines near the bottom of the last page" is true and testable.
- Audit retention: age is measured on `created_at`; the value must be at least 1; the purge runs daily at 03:43 server time (`juryflow.audit.purge-cron`, no environment variable for it). Deletion is allowed by the trigger only in a transaction that sets `juryflow.audit_purge` (migration V7); the append-only rule for UPDATE is unchanged.
- The project lock is a row lock on the project (`SELECT ... FOR UPDATE`), taken at the start of both reassignment and scheduling, before the state is read. Lock order: project row, then jury member rows in id order.
- `deploy/docker-compose.prod.yml` was not edited (outside the files allowed for this batch); it needs the line `AUDIT_RETENTION_DAYS: ${AUDIT_RETENTION_DAYS:-365}` in the server environment to pass the variable through.

## Re-render the charts

The only chart is the Gantt chart. From the repository root, with Docker running:

```bash
cd docs/report-assets/gantt
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tsvg -nometadata gantt.puml
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tpng -nometadata gantt.puml
```

The architecture, state, domain and use-case diagrams are in `docs/diagrams/` with their own instructions (`docs/diagrams/README.md`).

## Recomputing the counts

```bash
cd server/src/main/java/pt/ua/juryflow
for m in */; do echo "$m $(find $m -name '*.java' | wc -l) $(find $m -name '*.java' -exec cat {} + | wc -l)"; done
grep -rhE "@(Get|Post|Put|Delete|Patch)Mapping" . | wc -l          # endpoints (71)
grep -rlE "^@Entity" . | wc -l                                       # entities (20)
find ../../../../../test -name '*Test.java' | wc -l                  # unit test classes (40)
find ../../../../../test -name '*IT.java' | wc -l                    # integration test classes (27)
gh pr list --repo Koi725/juryflow-dev --state merged                 # pull requests
gh run list --repo Koi725/juryflow-dev --limit 50                    # CI runs
```
