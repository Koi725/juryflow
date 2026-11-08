"use client";

import { Command, Compass, CircleQuestionMark, Keyboard, KeyRound, LogOut, Search } from "lucide-react";
import Link from "next/link";
import { ThemeToggle } from "@/components/theme";
import { Badge, Button, Dropdown } from "@/components/ui";
import { shellContent } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import type { ConnectionState } from "@/types/health/health-types";
import type { UserResponse } from "@/types/user/user-types";

const initials = (name: string) =>
  name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase())
    .join("");

export function Topbar({
  user,
  roleLabel,
  edition,
  dataSource,
  connection,
  onSignOut,
  onPalette,
  onHelp,
  onTour,
}: {
  user: UserResponse;
  roleLabel: string;
  edition: string | null;
  dataSource: "mock" | "api";
  connection: ConnectionState;
  onSignOut: () => void;
  onPalette: () => void;
  onHelp: () => void;
  onTour: () => void;
}) {
  const mac = typeof navigator !== "undefined" && /Mac|iPhone|iPad/.test(navigator.platform);
  const shortcut = mac ? "Cmd K" : "Ctrl K";
  return (
    <header className="shell__topbar">
      <div className="shell__context">
        {edition && <span className="shell__edition">{edition}</span>}
        {dataSource === "mock" && <Badge tone="warning">{shellContent.mockNotice}</Badge>}
        {dataSource === "api" && (
          <span className={`connection connection--${connection}`} role="status" aria-label={shellContent.connection[connection]}>
            <span className="connection__dot" aria-hidden="true" />
            {shellContent.connection[connection]}
          </span>
        )}
      </div>

      <button type="button" className="shell__search" onClick={onPalette} aria-label={shellContent.searchLabel} data-tour="palette">
        <Search size={16} aria-hidden="true" />
        <span>{shellContent.search}</span>
        <kbd>{shortcut}</kbd>
      </button>

      <div className="shell__user">
        <Dropdown
          label={shellContent.help}
          icon={<CircleQuestionMark size={18} aria-hidden="true" />}
          tourId="help"
          items={[
            { label: shellContent.helpMenu.screen, hint: "F1", icon: <Keyboard size={16} aria-hidden="true" />, onSelect: onHelp },
            { label: shellContent.helpMenu.tour, icon: <Compass size={16} aria-hidden="true" />, onSelect: onTour },
            { label: shellContent.helpMenu.palette, hint: shortcut, icon: <Command size={16} aria-hidden="true" />, onSelect: onPalette },
          ]}
        />
        <ThemeToggle />
        <div className="shell__who">
          <span className="shell__avatar" aria-hidden="true">
            {initials(user.fullName)}
          </span>
          <div className="shell__who-text">
            <strong>{user.fullName}</strong>
            <span>{roleLabel}</span>
          </div>
        </div>
        <Link href={routes.account} className="icon-btn" aria-label={shellContent.account} title={shellContent.account}>
          <KeyRound size={18} aria-hidden="true" />
        </Link>
        <Button variant="secondary" onClick={onSignOut}>
          <LogOut size={16} aria-hidden="true" />
          {shellContent.signOut}
        </Button>
      </div>
    </header>
  );
}
