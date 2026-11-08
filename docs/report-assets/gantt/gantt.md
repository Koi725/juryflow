# Gantt chart: data source

Files: [gantt.puml](gantt.puml) (source), [gantt.png](gantt.png), [gantt.svg](gantt.svg).

## What each bar is based on

| Group | Rows | Data source | Real or planned |
|---|---|---|---|
| Course milestones | Phase 1 (2026-10-16), Phase 2 (2026-11-06), Phase 3 (2026-11-20), Phase 4 (2026-12-18) | Given in the request for this pack; not stored in the repository | real (given) |
| Done | Scaffold, low-fi prototype, PR 1 to PR 10 (PR 5-6 and PR 8-9 shown as one row each) | Commit timestamps (`git log`), tags (`v0.3-low-fi`, `v0.4-high-fi`, `v1.0.0`) and PR merge times (`gh pr view` on `Koi725/juryflow-dev`) | real |
| Done | Report-assets pack and backend hardening batch | Today's date (2026-11-08); both are uncommitted working-tree changes | real, in progress |
| Planned | Weekly supervisor meetings, Windows validation, report writing, presentation preparation | Chosen for this chart; no source in the repository | **planned, indicative** |

## Limits of the data

- Every commit up to `b7a372a` (84) is stamped 2026-11-07 between 15:29 and 20:38 UTC (a Saturday), and PR 10 (3 commits, merged 2026-11-08 16:38 UTC) is the only later dated work. The chart therefore shows each done item as a one-day bar; the times are in the row labels. Nothing in the repository dates work before 2026-11-07, so Phase 1 (2026-10-16) and Phase 2 (2026-11-06) milestones have no completed work attached to them in the data.
- The tags are named `v0.3-low-fi`, `v0.4-high-fi`, `v1.0.0`. The repository does not say which course phase each tag belongs to, so the chart does not link them.
- The presentation date (exam period) is not known, so it has no bar of its own; "Presentation preparation" is placed in the week before Phase 4 (an indicative choice).
- The planned windows are placeholders: meetings from 2026-11-09 to 2026-12-18 (weekly, weekday unknown), Windows validation 2026-11-09 to 2026-11-13, report writing 2026-11-09 to 2026-12-11, presentation preparation 2026-12-14 to 2026-12-18.

## Re-render

```bash
cd docs/report-assets/gantt
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tsvg -nometadata gantt.puml
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tpng -nometadata gantt.puml
```
