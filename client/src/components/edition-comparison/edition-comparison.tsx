"use client";

import { motion, useReducedMotion } from "motion/react";
import { useState } from "react";
import { CountUp } from "@/components/motion";
import { Stagger } from "@/components/motion";
import { Alert, Card, EmptyState, Field, Loading, PageHeader, Table } from "@/components/ui";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { editionComparisonContent as c } from "@/data/edition-comparison/edition-comparison-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { formatGrade } from "@/services/grading/grade-calculator";
import type { ComparisonView, BarRow } from "@/types/edition-comparison/edition-comparison-types";
import type { Course, EditionComparisonRow } from "@/types/edition/edition-types";
import { WORKFLOW_STATES, type WorkflowState } from "@/types/project/project-types";

/** Horizontal bars drawn with SVG attributes (no inline styles); the numbers stay readable next to every bar. */
function BarChart({ label, rows, empty }: { label: string; rows: BarRow[]; empty: string }) {
  const reduced = useReducedMotion();
  const max = Math.max(0, ...rows.map((row) => row.value));
  if (max === 0) return <p className="chart__empty">{empty}</p>;
  return (
    <ul className="chart" aria-label={label}>
      {rows.map((row, index) => (
        <li key={row.label} className="chart__row">
          <span className="chart__label">{row.label}</span>
          <svg className="chart__track" viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">
            <motion.rect
              className="chart__fill"
              x="0"
              y="0"
              height="10"
              initial={reduced ? false : { width: 0 }}
              animate={{ width: (row.value / max) * 100 }}
              transition={{ duration: 0.8, delay: 0.1 + index * 0.07, ease: [0.22, 1, 0.36, 1] }}
            />
          </svg>
          <span className="chart__value"><CountUp value={row.value} /></span>
        </li>
      ))}
    </ul>
  );
}

const stateRows = (row: EditionComparisonRow): BarRow[] =>
  WORKFLOW_STATES.filter((state: WorkflowState) => (row.projects.byState[state] ?? 0) > 0).map((state) => ({
    label: statusContent[state].label,
    value: row.projects.byState[state] ?? 0,
  }));

const gradeRows = (row: EditionComparisonRow): BarRow[] => row.gradeDistribution.map((bucket) => ({ label: bucket.label, value: bucket.count }));

/** Course list of the caller: students and professors can only read their own editions, so the courses come from them. */
function coursesOf(editions: { courseId: number; courseCode: string; courseName: string }[]): Course[] {
  const byId = new Map<number, Course>();
  for (const edition of editions) byId.set(edition.courseId, { id: edition.courseId, code: edition.courseCode, name: edition.courseName });
  return [...byId.values()].sort((a, b) => a.code.localeCompare(b.code));
}

export function EditionComparison() {
  const { editions } = useServices();
  const [chosen, setChosen] = useState<number | null>(null);

  const view = useAsync<ComparisonView>(async () => {
    const courses = coursesOf(await editions.listMyEditions());
    const courseId = chosen ?? courses[0]?.id ?? null;
    return { courses, courseId, rows: courseId === null ? [] : await editions.compareEditions(courseId) };
  }, [chosen]);

  if (view.loading && !view.data) return <Loading variant="table" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { courses, courseId, rows } = view.data;
  if (courses.length === 0) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} subtitle={c.subtitle} />
        <EmptyState title={c.emptyTitle} illustration="chart">{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      <Field label={c.courseLabel}>
        {({ id }) => (
          <select id={id} className="input input--wide" value={courseId ?? ""} onChange={(e) => setChosen(Number(e.target.value))}>
            {courses.map((course) => <option key={course.id} value={course.id}>{course.code} - {course.name}</option>)}
          </select>
        )}
      </Field>

      {rows.length === 0 ? (
        <EmptyState title={c.noEditions} illustration="calendar" />
      ) : (
        <>
          <Card title={c.tableCard}>
            <Table head={[c.metricColumn, ...rows.map((row) => row.academicYear)]}>
              <tr><th scope="row">{c.metrics.students}</th>{rows.map((row) => <td key={row.editionId}>{row.students}</td>)}</tr>
              <tr><th scope="row">{c.metrics.projects}</th>{rows.map((row) => <td key={row.editionId}>{row.projects.total}</td>)}</tr>
              <tr><th scope="row">{c.metrics.approvalRate}</th>{rows.map((row) => <td key={row.editionId}>{row.projects.total === 0 ? c.none : c.percent(row.approvalRate)}</td>)}</tr>
              <tr><th scope="row">{c.metrics.daysToApproval}</th>{rows.map((row) => <td key={row.editionId}>{row.averageDaysToApproval === null ? c.none : c.days(row.averageDaysToApproval)}</td>)}</tr>
              <tr><th scope="row">{c.metrics.averageGrade}</th>{rows.map((row) => <td key={row.editionId}>{row.averageFinalGrade === null ? c.none : formatGrade(row.averageFinalGrade)}</td>)}</tr>
            </Table>
          </Card>

          <div className="chart-grid">
            <Card title={c.gradeChartCard}>
              <p className="chart__hint">{c.gradeChartHint}</p>
              {rows.map((row) => (
                <div key={row.editionId} className="chart__group">
                  <h3 className="chart__title">{row.academicYear}</h3>
                  <BarChart label={c.chartLabel(c.gradeChartCard, row.academicYear)} rows={gradeRows(row)} empty={c.noGrades} />
                </div>
              ))}
            </Card>
            <Card title={c.stateChartCard}>
              <p className="chart__hint">{c.stateChartHint}</p>
              {rows.map((row) => (
                <div key={row.editionId} className="chart__group">
                  <h3 className="chart__title">{row.academicYear}</h3>
                  <BarChart label={c.chartLabel(c.stateChartCard, row.academicYear)} rows={stateRows(row)} empty={c.noProjects} />
                </div>
              ))}
            </Card>
          </div>
        </>
      )}
    </Stagger>
  );
}
