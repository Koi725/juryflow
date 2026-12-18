# Diagrams

PlantUML sources (`.puml`) with rendered `.svg` and `.png` next to them. They describe the code as it is: the state diagram follows the transition table in `ProjectWorkflow`, the domain model follows the JPA entities, the activity diagrams follow the services and the error codes in [api.md](../api.md).

| # | Diagram | Source | Shows |
|---|---|---|---|
| 1 | Use cases | [01-use-cases.puml](01-use-cases.puml) | Actors (Student, Professor with Supervisor, Jury Member and Admin as specialisations) and the use cases of each feature |
| 2 | Domain model | [02-domain-model.puml](02-domain-model.puml) | The JPA entities with key fields, associations and multiplicities |
| 3 | Project workflow | [03-workflow-states.puml](03-workflow-states.puml) | The 12 states and the 12 allowed transitions |
| 4 | Proposal to approval | [04-activity-proposal.puml](04-activity-proposal.puml) | Group formation, evaluation, approve / reject / request changes, supervisor assignment |
| 5 | Deliverable submission and review | [05-activity-deliverables.puml](05-activity-deliverables.puml) | Upload checks, versions, final deadline, acknowledge or comment |
| 6 | Defence, grading, minutes, close | [06-activity-defence-grading.puml](06-activity-defence-grading.puml) | Scheduling rules, session, grading sheets, snapshot, minutes, closing |
| 7 | Architecture | [07-architecture.puml](07-architecture.puml) | JavaFX client (views, services, ApiClient, local launcher), server layers, PostgreSQL |
| 8 | Deployment | [08-deployment.puml](08-deployment.puml) | Windows app (remote or local mode), nginx with TLS, server container, database container |

Each diagram is also available as `NN-name.svg` and `NN-name.png`. `_style.iuml` holds the shared colours and is included by every source.

## Re-rendering

Use the official PlantUML image; nothing needs to be installed. From the repository root:

```bash
cd docs/diagrams
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tsvg -nometadata 0*.puml
docker run --rm -v "$PWD":/data -w /data plantuml/plantuml:latest -tpng -nometadata 0*.puml
```

`-nometadata` keeps the output free of timestamps so re-rendering an unchanged diagram does not change the files. Alternatively run `java -jar plantuml.jar -tsvg 0*.puml` with a downloaded jar.

## Keeping them true

When the code changes, change the diagram in the same commit:

- a new or removed transition in `ProjectWorkflow`: diagrams 3 to 6;
- a new entity, field or association: diagram 2;
- a new endpoint or role rule: diagram 1 and [api.md](../api.md).

`09-infrastructure.mmd` is a Mermaid diagram of the whole infrastructure (PC, server host, GitHub). Render it with `npx -y @mermaid-js/mermaid-cli -i 09-infrastructure.mmd -o 09-infrastructure.png`.
