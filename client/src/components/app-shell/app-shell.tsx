"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { ForcedPasswordChange } from "@/components/account";
import { useAuth } from "@/components/auth";
import { CommandPalette } from "@/components/command-palette";
import { HelpPanel } from "@/components/help";
import { PageTransition } from "@/components/motion";
import { useOptionalTheme } from "@/components/theme";
import { Tour, hasSeenTour, markTourSeen, tourDisabled, tourRoleFor } from "@/components/tour";
import { useOptionalToast } from "@/components/toast";
import { Alert, Loading } from "@/components/ui";
import { adminNav, professorNav, shellContent, studentNav } from "@/data/app-shell/app-shell-content";
import { homeFor, routes } from "@/data/app-shell/routes";
import { commandPaletteContent as palette } from "@/data/command-palette/command-palette-content";
import { useAsync } from "@/hooks/use-async";
import { useConnection } from "@/hooks/use-health";
import { useServices } from "@/hooks/use-services";
import type { NavGroup, ShellArea } from "@/types/app-shell/app-shell-types";
import type { PaletteCommand } from "@/types/command-palette/command-palette-types";
import type { UserResponse } from "@/types/user/user-types";
import { Sidebar } from "./sidebar";
import { Topbar } from "./topbar";

const SIDEBAR_KEY = "juryflow.sidebar";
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

/** The menu group and entry of the current page, for the breadcrumb. */
function crumbsFor(groups: NavGroup[], pathname: string): { group: string; page: string } | null {
  for (const group of groups) {
    const item = group.items.find((entry) => normalise(entry.href) === pathname);
    if (item) return { group: group.title, page: item.label };
  }
  return null;
}

function readCollapsed(): boolean {
  try {
    return window.localStorage.getItem(SIDEBAR_KEY) === "collapsed";
  } catch {
    return false;
  }
}

export function AppShell({ area, children }: { area: ShellArea; children: ReactNode }) {
  const router = useRouter();
  const pathname = normalise(usePathname());
  const { user, status, logout } = useAuth();
  const { editions, dataSource } = useServices();
  const connection = useConnection();
  const theme = useOptionalTheme();
  const toast = useOptionalToast();
  const mustChangePassword = user?.mustChangePassword === true;
  // A pending password change blocks every other endpoint, so nothing else is loaded until it is done.
  const edition = useAsync(() => (user && !mustChangePassword ? editions.getActiveEdition() : Promise.resolve(null)), [user?.id, mustChangePassword]);

  const [collapsed, setCollapsed] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [tourOn, setTourOn] = useState(false);
  const lastConnection = useRef(connection);

  useEffect(() => setCollapsed(readCollapsed()), []);

  useEffect(() => {
    if (status === "ready" && !user) router.replace(routes.login);
  }, [status, user, router]);

  // The connection indicator also speaks up when the server goes away and when it comes back.
  useEffect(() => {
    const before = lastConnection.current;
    lastConnection.current = connection;
    if (!toast || dataSource !== "api") return;
    if (before === "up" && connection === "down") toast.error(shellContent.connectionLost);
    else if (before === "down" && connection === "up") toast.success(shellContent.connectionBack);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [connection]);

  // First run: the guided tour starts by itself, once per person.
  const userId = user?.id;
  useEffect(() => {
    if (!userId || mustChangePassword || tourDisabled() || hasSeenTour(userId)) return;
    const timer = setTimeout(() => setTourOn(true), 900);
    return () => clearTimeout(timer);
  }, [userId, mustChangePassword]);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        setPaletteOpen((open) => !open);
      } else if (event.key === "F1") {
        event.preventDefault();
        setHelpOpen(true);
      }
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, []);

  const toggleSidebar = useCallback(() => {
    setCollapsed((value) => {
      try {
        window.localStorage.setItem(SIDEBAR_KEY, value ? "expanded" : "collapsed");
      } catch {
        // The sidebar still collapses for this session.
      }
      return !value;
    });
  }, []);

  const signOut = useCallback(async () => {
    await logout();
    router.replace(routes.login);
  }, [logout, router]);

  const closeTour = useCallback(() => {
    if (userId) markTourSeen(userId);
    setTourOn(false);
  }, [userId]);

  const groups = useMemo(() => (user ? navigationFor(user) : []), [user]);
  const commands = useMemo<PaletteCommand[]>(
    () => [
      ...groups.flatMap((group) => group.items.map((item) => ({ id: item.href, label: item.label, group: group.title, run: () => router.push(item.href) }))),
      { id: "help", label: palette.actions.help, group: palette.actionsGroup, keywords: "f1 guide glossary", run: () => setHelpOpen(true) },
      { id: "tour", label: palette.actions.tour, group: palette.actionsGroup, keywords: "walkthrough onboarding", run: () => setTourOn(true) },
      { id: "theme", label: palette.actions.theme, group: palette.actionsGroup, keywords: "dark light mode appearance", run: () => theme?.cycle() },
      { id: "password", label: palette.actions.password, group: palette.actionsGroup, run: () => router.push(routes.account) },
      { id: "signout", label: palette.actions.signOut, group: palette.actionsGroup, keywords: "log out", run: () => void signOut() },
    ],
    [groups, router, theme, signOut],
  );

  if (status === "loading") return <Loading />;
  if (!user) return <p className="loading">{shellContent.loginRedirect}</p>;

  if (mustChangePassword) return <ForcedPasswordChange onSignOut={signOut} />;

  const roleLabel = user.role === "STUDENT" ? shellContent.roleLabels.student : user.admin ? shellContent.roleLabels.admin : shellContent.roleLabels.professor;
  const crumbs = crumbsFor(groups, pathname);

  return (
    <div className="shell">
      <a href="#content" className="shell__skip">
        {shellContent.skip}
      </a>
      <Sidebar groups={groups} pathname={pathname} collapsed={collapsed} onToggle={toggleSidebar} />

      <div className="shell__column">
        <Topbar
          user={user}
          roleLabel={roleLabel}
          edition={edition.data ? `${edition.data.courseName} ${edition.data.academicYear}` : null}
          dataSource={dataSource}
          connection={connection}
          onSignOut={signOut}
          onPalette={() => setPaletteOpen(true)}
          onHelp={() => setHelpOpen(true)}
          onTour={() => setTourOn(true)}
        />
        <main id="content" className="shell__main" tabIndex={-1}>
          {crumbs && (
            <nav aria-label={shellContent.breadcrumb} className="crumbs">
              <ol>
                <li>{shellContent.appName}</li>
                <li>{crumbs.group}</li>
                <li aria-current="page">{crumbs.page}</li>
              </ol>
            </nav>
          )}
          <PageTransition routeKey={pathname}>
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
          </PageTransition>
        </main>
      </div>

      <CommandPalette open={paletteOpen} onClose={() => setPaletteOpen(false)} commands={commands} />
      <HelpPanel
        open={helpOpen}
        onClose={() => setHelpOpen(false)}
        pathname={pathname}
        onTour={() => {
          setHelpOpen(false);
          setTourOn(true);
        }}
      />
      {tourOn && <Tour role={tourRoleFor(user)} onClose={closeTour} />}
    </div>
  );
}
