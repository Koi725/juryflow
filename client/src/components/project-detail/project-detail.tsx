"use client";

import Link from "next/link";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { SupervisorReassignment } from "./supervisor-reassignment";
import { WhatHappensNext, WorkflowStepper } from "./workflow-stepper";
import { Stagger, StaggerItem } from "@/components/motion";
import { Alert, Badge, Button, Card, EmptyState, KeyValue, Loading, PageHeader, Table } from "@/components/ui";
import { ConflictError } from "@/services/common/service-errors";
import { deliverableStatusContent } from "@/data/deliverable/deliverable-content";
import { projectDetailContent as c } from "@/data/project-detail/project-detail-content";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDate, formatDateTime } from "@/lib/format";
import { deliverableStatus, submitBlock } from "@/services/deliverable/deliverable-status";
import { timelineSteps } from "@/services/project/project-workflow";
import type { MyGrade } from "@/types/project/project-types";
import type { UserResponse } from "@/types/user/user-types";
import type { ProjectDetailView } from "@/types/project-detail/project-detail-types";

export function ProjectDetailScreen() {
  const actor = useActor();
  const requestedId = useNumberParam("id");
  const { projects, deliverables, editions, users, clock } = useServices();

  const view = useAsync<ProjectDetailView & { edition: string; grade: MyGrade | null; professors: UserResponse[] }>(async () => {
    const project = requestedId ? await projects.getProject(actor, requestedId) : await projects.getMyProject(actor);
    if (!project) return { project: null, rows: [], events: [], edition: "", grade: null, professors: [] };
    const [rows, events, mine, grade, professors] = await Promise.all([
      deliverables.listForProject(actor, project.id),
      projects.listEvents(actor, project.id),
      editions.listMyEditions(),
      ownGrade(),
      actor.admin ? users.listProfessors() : Promise.resolve([]),
    ]);
    const edition = mine.find((entry) => entry.id === project.editionId);
    return { project, rows, events, edition: edition ? `${edition.courseName} ${edition.academicYear}` : "", grade, professors };

    /** Only a student member has a grade of their own, and only once the project is closed. */
    async function ownGrade(): Promise<MyGrade | null> {
      if (actor.role !== "STUDENT" || project!.state !== "CLOSED") return null;
      try {
        return await projects.getMyGrade(actor, project!.id);
      } catch (error) {
        if (error instanceof ConflictError) return null;
        throw error;
      }
    }
  }, [actor.userId, requestedId]);

  if (view.loading && !view.data) return <Loading variant="detail" />; // a reload keeps the screen (and its messages) in place
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { project, rows, events, edition, grade, professors } = view.data;
  const isStudent = actor.role === "STUDENT";
  if (!project) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.noProjectTitle} illustration="document" action={<Button variant="primary" href={c.proposalHref}>{c.noProjectAction}</Button>}>
          {c.noProjectWhy}
        </EmptyState>
      </Stagger>
    );
  }

  const now = clock.now();
  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={project.theme} actions={<StatusBadge state={project.state} focusable />} />

      {project.state === "CHANGES_REQUESTED" && (
        <Alert tone="warning" title={c.changesTitle}>
          <p>{project.reviewComment}</p>
          <p className="pt-2"><Link href={c.proposalHref} className="link">{c.changesAction}</Link></p>
        </Alert>
      )}
      {project.state === "REJECTED" && <Alert tone="danger" title={c.rejectedTitle}>{project.reviewComment}</Alert>}

      <WorkflowStepper state={project.state} />
      <WhatHappensNext state={project.state} />

      <div className="row">
        <Card title={c.status}>
          <Stagger as="ol" className="timeline">
            {timelineSteps(project.state).map((step) => (
              <StaggerItem as="li" key={step.state} className={`timeline__step timeline__step--${step.status}`} aria-current={step.status === "current" ? "step" : undefined}>
                <span className="timeline__dot" aria-hidden="true" />
                {statusContent[step.state].label}
              </StaggerItem>
            ))}
          </Stagger>
        </Card>
        <Card title={c.summary}>
          <KeyValue
            pairs={[
              [c.fields.theme, project.theme],
              [c.fields.edition, edition],
              [c.fields.supervisor, project.supervisor?.fullName ?? c.noSupervisor],
              [c.fields.group, project.members.map((m) => m.fullName).join(", ")],
              [c.fields.summary, project.summary],
            ]}
          />
        </Card>
      </div>

      {isStudent && (
        <Card title={c.grade.card}>
          {grade ? (
            <>
              <p className="grade__value">{c.grade.value(grade.finalGrade, grade.scale)}</p>
              <p className="grade__note">{grade.finalGrade === null ? c.grade.unavailable : c.grade.closedOn(formatDate(grade.closedAt))}</p>
            </>
          ) : (
            <p>{c.grade.pending}</p>
          )}
        </Card>
      )}

      {actor.admin && !isStudent && project.supervisor && (
        <SupervisorReassignment actor={actor} project={project} professors={professors} onChanged={view.reload} />
      )}

      <Card title={c.deliverables}>
        <Table head={c.deliverableColumns}>
          {rows.map((row) => {
            const status = deliverableStatusContent[deliverableStatus(row, now)];
            const canSubmit = submitBlock(project.state, row, now) === null;
            return (
              <tr key={row.milestone.id}>
                <td>{row.milestone.name}</td>
                <td>{formatDate(row.milestone.deadline)}</td>
                <td>
                  {row.submission ? formatDate(row.submission.submittedAt) : c.notSubmitted}
                  {row.submission?.late && <> <Badge tone="danger">{c.late}</Badge></>}
                </td>
                <td><Badge tone={status.tone}>{status.label}</Badge></td>
                <td>
                  {isStudent && (
                    <Link className="link" href={`${c.deliverableHref}?milestone=${row.milestone.id}`}>
                      {canSubmit ? c.submit : c.view}
                    </Link>
                  )}
                </td>
              </tr>
            );
          })}
        </Table>
      </Card>

      <Card title={c.history}>
        <Table head={c.historyColumns}>
          {events.map((event) => (
            <tr key={event.id}>
              <td>{formatDateTime(event.at)}</td>
              <td>{event.actor.fullName}</td>
              <td>
                {c.actions[event.action] ?? event.action}
                {event.comment && <div className="history__comment">{event.comment}</div>}
              </td>
              <td>
                {event.fromState || event.toState
                  ? c.changeText(event.fromState ? statusContent[event.fromState].label : null, event.toState ? statusContent[event.toState].label : null)
                  : c.noChange}
              </td>
            </tr>
          ))}
        </Table>
        <p className="history__note">{c.historyNote}</p>
      </Card>
    </Stagger>
  );
}
