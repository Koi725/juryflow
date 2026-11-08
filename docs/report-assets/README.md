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
| [architecture-facts.md](architecture-facts.md) | Stack versions, modules, counts, security measures, deployment components |
| [quality-facts.md](quality-facts.md) | Test totals, CI status, limitations, what was verified only by hand or not at all |
| [data/](data/) | CSV copies: `requirements.csv`, `use-cases.csv`, `functional-mapping.csv`, `tasks.csv`, `screenshots.csv`, `server-test-counts.csv` |

## Decisions

- The repository was taken from `~/Desktop/juryflow/backend` (branch `feature/report-assets`); a folder named `juryflow-backend` does not exist on this machine.
- IDs UC-01 to UC-24 are assigned in this pack in the declaration order of `docs/diagrams/01-use-cases.puml`; the diagram has no numbers.
- Statuses of requirements follow `docs/traceability.md`, which was re-checked and corrected on 2026-11-08 against the current code (version 2 of this pack).
- Gantt: all completed work is on one day (the only day in the git history); planned windows are indicative placeholders and are marked "PLANNED". The presentation has no bar because its date is unknown.
- Server test results are from a re-run on 2026-11-08 of `mvn verify` on a copy of `server/` at `b7a372a` (381 unit + 178 integration, all passed); client, desktop and e2e figures are the ones recorded in `docs/testing.md`.
- Counts are static (`grep`, `find`, `wc`) except the executed server test counts; no JDK is installed on this machine, the Maven build ran in a container.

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
