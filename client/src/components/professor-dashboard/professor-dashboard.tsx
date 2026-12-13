"use client";

import Link from "next/link";
import { useActor, useAuth } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { ClipboardCheck, Gavel, Hourglass, Users } from "lucide-react";
import { Alert, Card, EmptyState, KpiGrid, Loading, PageHeader, Table, Button } from "@/components/ui";
import { professorDashboardContent as c } from "@/data/professor-dashboard/professor-dashboard-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";
import type { ProfessorDashboardView } from "@/types/professor-dashboard/professor-dashboard-types";
import type { ProjectDetail, SupervisedProject } from "@/types/project/project-types";

export function ProfessorDashboard() {
  const actor = useActor();
  const { user } = useAuth();
  const { projects, deliverables, defences } = useServices();

  const view = useAsync<ProfessorDashboardView>(async () => {
    const [pending, supervised, awaiting, juries, active] = await Promise.all([
      projects.listByStates(actor, ["PROPOSED", "UNDER_EVALUATION"]),
      projects.listSupervised(actor),
      deliverables.listAwaitingReview(actor),
      defences.listJuriesOf(actor),
      actor.admin ? projects.listByStates(actor, ["SUPERVISOR_ASSIGNED", "IN_PROGRESS", "FINAL_SUBMITTED"]) : Promise.resolve([]),
    ]);
    return { pending, supervised, awaiting, juries, active };
  }, [actor.userId]);

  if (view.loading) return <Loading variant="cards" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { pending, supervised, awaiting, juries, active } = view.data;
  const group = (project: ProjectDetail) => project.members.map((m) => m.fullName).join(", ");

  const waitingFor = ({ project, needsDefence }: SupervisedProject) => {
    const todo = awaiting
      .filter((a) => a.project.id === project.id)
      .map((a) => ({ text: c.waitingReview(a.milestone.name), href: `${c.deliverableReviewHref}?submission=${a.submission.id}` }));
    if (needsDefence) todo.push({ text: c.waitingSchedule, href: `${c.schedulingHref}?id=${project.id}` });
    return todo;
  };

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.welcome(user?.fullName ?? "")} />

      <KpiGrid
        items={[
          { label: c.kpis.pending, value: pending.length, icon: ClipboardCheck, tone: "accent", note: c.kpis.pendingNote },
          { label: c.kpis.supervised, value: supervised.length, icon: Users, tone: "info", note: c.kpis.supervisedNote },
          { label: c.kpis.waiting, value: supervised.reduce((total, item) => total + waitingFor(item).length, 0), icon: Hourglass, tone: "warning", note: c.kpis.waitingNote },
          { label: c.kpis.juries, value: juries.length, icon: Gavel, tone: "success", note: c.kpis.juriesNote },
        ]}
      />

      <Card title={c.pendingCard}>
        {pending.length === 0 ? (
          <EmptyState title={c.pendingEmpty} illustration="inbox">{c.pendingWhy}</EmptyState>
        ) : (
          <Table head={c.pendingColumns}>
            {pending.map((project) => (
              <tr key={project.id}>
                <td>{project.theme}</td>
                <td>{group(project)}</td>
                <td><StatusBadge state={project.state} /></td>
                <td><Link className="link" href={`${c.proposalReviewHref}?id=${project.id}`}>{c.review}</Link></td>
              </tr>
            ))}
          </Table>
        )}
      </Card>

      <Card title={c.supervisedCard}>
        {supervised.length === 0 ? (
          <EmptyState title={c.supervisedEmpty} illustration="people">{c.supervisedWhy}</EmptyState>
        ) : (
          <Table head={c.supervisedColumns}>
            {supervised.map((item) => {
              const { project } = item;
              const waiting = waitingFor(item);
              return (
                <tr key={project.id}>
                  <td>{project.theme}</td>
                  <td><StatusBadge state={project.state} /></td>
                  <td>
                    {waiting.length === 0
                      ? c.waitingNothing
                      : waiting.map((todo) => (
                          <div key={todo.href}><Link className="link" href={todo.href}>{todo.text}</Link></div>
                        ))}
                  </td>
                </tr>
              );
            })}
          </Table>
        )}
      </Card>

      {actor.admin && (
        <Card title={c.activeCard}>
          {active.length === 0 ? (
            <EmptyState title={c.activeEmpty} illustration="chart">{c.activeWhy}</EmptyState>
          ) : (
            <Table head={c.activeColumns}>
              {active.map((project) => (
                <tr key={project.id}>
                  <td>{project.theme}</td>
                  <td>{project.supervisor?.fullName ?? "-"}</td>
                  <td><StatusBadge state={project.state} /></td>
                  <td><Link className="link" href={`${c.projectHref}?id=${project.id}`}>{c.openProject}</Link></td>
                </tr>
              ))}
            </Table>
          )}
        </Card>
      )}

      <Card title={c.juriesCard}>
        {juries.length === 0 ? (
          <EmptyState title={c.juriesEmpty} illustration="gavel" action={<Button variant="secondary" href={c.schedulingHref}>{c.juriesAction}</Button>}>{c.juriesWhy}</EmptyState>
        ) : (
          <Table head={c.juriesColumns}>
            {juries.map(({ defence, project }) => {
              const action =
                project.state === "DEFENCE_SCHEDULED" ? { label: c.openSession, href: c.sessionHref }
                : project.state === "DEFENDED" ? { label: c.grade, href: c.gradingHref }
                : project.state === "GRADED" || project.state === "CLOSED" ? { label: c.minutes, href: c.minutesHref }
                : null;
              return (
                <tr key={project.id}>
                  <td>{project.theme}</td>
                  <td>{formatDateTime(defence.startsAt)}</td>
                  <td>{defence.room}</td>
                  <td><StatusBadge state={project.state} /></td>
                  <td>{action && <Link className="link" href={`${action.href}?id=${project.id}`}>{action.label}</Link>}</td>
                </tr>
              );
            })}
          </Table>
        )}
      </Card>
    </Stagger>
  );
}
