"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { ForcedPasswordChange } from "@/components/account";
import { useAuth } from "@/components/auth";
import { Alert, Badge, Button, Loading } from "@/components/ui";
import { adminNav, professorNav, shellContent, studentNav } from "@/data/app-shell/app-shell-content";
import { homeFor, routes } from "@/data/app-shell/routes";
import { useAsync } from "@/hooks/use-async";
import { useConnection } from "@/hooks/use-health";
import { useServices } from "@/hooks/use-services";
import { devPagesEnabled } from "@/lib/dev-flags";
import type { NavGroup, ShellArea } from "@/types/app-shell/app-shell-types";
import type { UserResponse } from "@/types/user/user-types";

const normalise = (path: string) => (path.length > 1 ? path.replace(/\/$/, "") : path);

function allowed(area: ShellArea, user: UserResponse): boolean {
  if (area === "account") return true;
  if (area === "student") return user.role === "STUDENT";
  if (area === "professor") return user.role === "PROFESSOR";
  return user.role === "PROFESSOR" && user.admin;
}

function navigationFor(user: UserResponse): NavGroup[] {
  if (user.role === "STUDENT") return studentNav;
  return user.admin ? [...professorNav, adminNav] : professorNav;
}

export function AppShell({ area, children }: { area: ShellArea; children: ReactNode }) {
  const router = useRouter();
  const pathname = normalise(usePathname());
  const { user, status, logout } = useAuth();
  const { editions, dataSource } = useServices();
  const connection = useConnection();
  const mustChangePassword = user?.mustChangePassword === true;
  // A pending password change blocks every other endpoint, so nothing else is loaded until it is done.
  const edition = useAsync(() => (user && !mustChangePassword ? editions.getActiveEdition() : Promise.resolve(null)), [user?.id, mustChangePassword]);

  useEffect(() => {
    if (status === "ready" && !user) router.replace(routes.login);
  }, [status, user, router]);

  if (status === "loading") return <Loading />;
  if (!user) return <p className="loading">{shellContent.loginRedirect}</p>;

  const signOut = async () => {
    await logout();
    router.replace(routes.login);
  };

  if (mustChangePassword) return <ForcedPasswordChange onSignOut={signOut} />;

  const roleLabel = user.role === "STUDENT" ? shellContent.roleLabels.student : user.admin ? shellContent.roleLabels.admin : shellContent.roleLabels.professor;

  return (
    <div className="shell">
      <aside className="shell__sidebar">
        <div className="shell__brand">{shellContent.appName}</div>
        <nav aria-label="Main" className="shell__nav">
          {navigationFor(user).map((group) => (
            <div key={group.title} className="shell__group">
              <h2 className="shell__group-title">{group.title}</h2>
              <ul>
                {group.items.map((item) => {
                  const active = normalise(item.href) === pathname;
                  return (
                    <li key={item.href}>
                      <Link href={item.href} className={active ? "shell__link shell__link--active" : "shell__link"} aria-current={active ? "page" : undefined}>
                        {item.label}
                      </Link>
                    </li>
                  );
                })}
              </ul>
            </div>
          ))}
        </nav>
        {devPagesEnabled && (
          <Link href={routes.devScreens} className="shell__dev">
            {shellContent.devScreens}
          </Link>
        )}
      </aside>

      <div className="shell__column">
        <header className="shell__topbar">
          <div className="shell__context">
            {edition.data && (
              <span>
                {edition.data.courseName} {edition.data.academicYear}
              </span>
            )}
            {dataSource === "mock" && <Badge tone="warning">{shellContent.mockNotice}</Badge>}
            {dataSource === "api" && (
              <span className={`connection connection--${connection}`} role="status" aria-label={shellContent.connection[connection]}>
                <span className="connection__dot" aria-hidden="true" />
                {shellContent.connection[connection]}
              </span>
            )}
          </div>
          <div className="shell__user">
            <div className="shell__who">
              <strong>{user.fullName}</strong>
              <span>{roleLabel}</span>
            </div>
            <Link href={routes.account} className="link">
              {shellContent.account}
            </Link>
            <Button variant="secondary" onClick={signOut}>
              {shellContent.signOut}
            </Button>
          </div>
        </header>
        <main className="shell__main">
          {allowed(area, user) ? (
            children
          ) : (
            <Alert tone="warning" title={shellContent.denied.title}>
              <p>{shellContent.denied.body}</p>
              <p className="pt-2">
                <Link href={homeFor(user.role)} className="link">
                  {shellContent.denied.action}
                </Link>
              </p>
            </Alert>
          )}
        </main>
      </div>
    </div>
  );
}
