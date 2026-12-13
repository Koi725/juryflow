"use client";

import { useState } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Badge, Button, Card, EmptyState, Loading, PageHeader, Table } from "@/components/ui";
import { loginActivityContent as c } from "@/data/login-activity/login-activity-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";

const PAGE_SIZE = 20;

export function LoginActivity() {
  const actor = useActor();
  const { audit } = useServices();
  const [page, setPage] = useState(0);
  const list = useAsync(() => audit.listLogins(actor, page, PAGE_SIZE), [page]);

  if (list.loading && !list.data) return <Loading variant="table" />;
  if (list.error || !list.data) return <Alert tone="danger" title={c.loadError}>{list.error}</Alert>;
  const { items, totalElements, totalPages } = list.data;

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      <Card title={c.card}>
        {items.length === 0 ? (
          <EmptyState title={c.empty} illustration="shield">{c.emptyBody}</EmptyState>
        ) : (
          <Table head={c.columns}>
            {items.map((attempt, index) => (
              <tr key={`${attempt.at}-${attempt.username}-${index}`}>
                <td>{formatDateTime(attempt.at)}</td>
                <td>{attempt.username}</td>
                <td>
                  <Badge tone={attempt.success ? "success" : "danger"}>{attempt.success ? c.success : c.failure}</Badge>
                  {!attempt.success && attempt.failureReason && <span className="audit__reason"> {c.reasons[attempt.failureReason] ?? attempt.failureReason}</span>}
                </td>
                <td>{attempt.address}</td>
              </tr>
            ))}
          </Table>
        )}
        <div className="paging">
          <span>{c.count(totalElements)} - {c.pageOf(page + 1, totalPages)}</span>
          <Button variant="ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>{c.previous}</Button>
          <Button variant="ghost" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>{c.next}</Button>
        </div>
      </Card>
    </Stagger>
  );
}
