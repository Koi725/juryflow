"use client";

import Link from "next/link";
import { useActor, useAuth } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { CalendarClock, CircleCheck, Clock } from "lucide-react";
import { Alert, Badge, Button, Card, EmptyState, KeyValue, KpiGrid, Loading, PageHeader, Table } from "@/components/ui";
import { deliverableStatusContent, milestoneTypeLabels } from "@/data/deliverable/deliverable-content";
import { studentDashboardContent as c } from "@/data/student-dashboard/student-dashboard-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { daysBetween, formatDate, formatDateTime } from "@/lib/format";
import { deliverableStatus, submitBlock } from "@/services/deliverable/deliverable-status";
import type { StudentDashboardView } from "@/types/student-dashboard/student-dashboard-types";

export function StudentDashboard() {
  const actor = useActor();
  const { user } = useAuth();
  const { projects, deliverables, clock } = useServices();

  const view = useAsync<StudentDashboardView>(async () => {
    const project = await projects.getMyProject(actor);
    if (!project) return { project: null, rows: [], events: [] };
    const [rows, events] = await Promise.all([deliverables.listForProject(actor, project.id), projects.listEvents(actor, project.id)]);
    return { project, rows, events };
  }, [actor.userId]);

  if (view.loading) return <Loading variant="cards" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { project, rows, events } = view.data;
  const now = clock.now();
  const next = rows
    .filter((row) => !row.submission && new Date(row.milestone.deadline) >= now)
    .sort((a, b) => a.milestone.deadline.localeCompare(b.milestone.deadline))[0];

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.welcome(user?.fullName ?? "")} />

      {project?.state === "CHANGES_REQUESTED" && (
        <Alert tone="warning" title={c.changesTitle}>
          <p>{project.reviewComment}</p>
          <p className="pt-2"><Link href={c.proposalHref} className="link">{c.changesAction}</Link></p>
        </Alert>
      )}
      {project?.state === "REJECTED" && <Alert tone="danger" title={c.rejectedTitle}>{project.reviewComment}</Alert>}

      {!project ? (
        <Card title={c.projectCard}>
          <EmptyState title={c.emptyTitle} illustration="document" action={<Button variant="primary" href={c.proposalHref}>{c.newProposal}</Button>}>
            <p>{c.emptyBody}</p>
            <p>{c.emptyWhy}</p>
          </EmptyState>
        </Card>
      ) : (
        <>
          <KpiGrid
            items={[
              { label: c.kpis.submitted, value: rows.filter((row) => row.submission).length, icon: CircleCheck, tone: "success", note: c.kpis.ofTotal(rows.length) },
              { label: c.kpis.open, value: rows.filter((row) => !row.submission).length, icon: Clock, tone: "warning", note: c.kpis.openNote },
              {
                label: c.kpis.daysLeft,
                value: next ? daysBetween(now.toISOString(), next.milestone.deadline) : 0,
                icon: CalendarClock,
                tone: "accent",
                note: next ? next.milestone.name : c.kpis.noDeadline,
                info: c.kpis.daysInfo,
              },
            ]}
          />
          <Card title={c.projectCard} actions={<Button variant="secondary" href={c.projectHref}>{c.openProject}</Button>}>
            <KeyValue
              pairs={[
                [c.fields.theme, project.theme],
                [c.fields.status, <StatusBadge key="s" state={project.state} />],
                [c.fields.supervisor, project.supervisor?.fullName ?? c.noSupervisor],
                [c.fields.group, project.members.map((m) => m.fullName).join(", ")],
                [c.fields.nextDeadline, next ? c.nextDeadline(next.milestone.name, formatDate(next.milestone.deadline), daysBetween(now.toISOString(), next.milestone.deadline)) : c.noDeadline],
              ]}
            />
          </Card>

          <Card title={c.deadlines}>
            <Table head={c.deadlineColumns}>
              {rows.map((row) => {
                const status = deliverableStatusContent[deliverableStatus(row, now)];
                const canSubmit = submitBlock(project.state, row, now) === null;
                return (
                  <tr key={row.milestone.id}>
                    <td>{row.milestone.name}</td>
                    <td>{milestoneTypeLabels[row.milestone.type]}</td>
                    <td>{formatDate(row.milestone.deadline)}</td>
                    <td><Badge tone={status.tone}>{status.label}</Badge></td>
                    <td>
                      <Link className="link" href={`${c.deliverableHref}?milestone=${row.milestone.id}`}>
                        {canSubmit ? c.submit : c.view}
                      </Link>
                    </td>
                  </tr>
                );
              })}
            </Table>
          </Card>

          <Card title={c.activity}>
            {events.length === 0 ? (
              <EmptyState title={c.activityEmptyTitle} illustration="calendar">{c.activityEmptyBody}</EmptyState>
            ) : (
              <ul className="activity">
                {events.slice(0, 4).map((event) => (
                  <li key={event.id} className="activity__item">
                    <span>{event.action}</span>
                    <span className="activity__meta">{event.actor.fullName} · {formatDateTime(event.at)}</span>
                  </li>
                ))}
              </ul>
            )}
          </Card>
        </>
      )}
    </Stagger>
  );
}
