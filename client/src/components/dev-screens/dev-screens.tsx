import Link from "next/link";
import { StatusBadge } from "@/components/status-badge";
import { Alert, Card, PageHeader, Table } from "@/components/ui";
import { devScreensContent as c } from "@/data/dev-screens/dev-screens-content";
import { devPagesEnabled } from "@/lib/dev-flags";
import { WORKFLOW_STATES } from "@/types/project/project-types";

function withDemo(href: string, demoUser: string): string {
  if (!demoUser) return href;
  return `${href}${href.includes("?") ? "&" : "?"}demo=${demoUser}`;
}

export function DevScreens() {
  if (!devPagesEnabled) {
    return (
      <div className="dev">
        <Alert tone="warning" title={c.disabledTitle}>{c.disabledBody}</Alert>
      </div>
    );
  }

  return (
    <div className="dev">
      <PageHeader title={c.title} subtitle={c.subtitle} actions={<Link className="link" href={c.backHref}>{c.backLabel}</Link>} />
      <Card>
        <Table head={c.columns}>
          {c.screens.map((screen) => (
            <tr key={screen.slug}>
              <td>{screen.number}</td>
              <td>
                <Link className="link" href={withDemo(screen.href, screen.demoUser)} data-screen={screen.slug} data-number={screen.number} data-demo={screen.demoUser}>
                  {screen.title}
                </Link>
              </td>
              <td>{screen.audience}</td>
              <td>{screen.demoUser || "-"}</td>
              <td>{screen.description}</td>
            </tr>
          ))}
        </Table>
      </Card>
      <Card title={c.statesTitle}>
        <div className="dev__states">
          {WORKFLOW_STATES.map((state) => <StatusBadge key={state} state={state} />)}
        </div>
      </Card>
    </div>
  );
}
