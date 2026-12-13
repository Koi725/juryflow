"use client";

import { PanelLeftClose, PanelLeftOpen } from "lucide-react";
import { motion } from "motion/react";
import Link from "next/link";
import type { KeyboardEvent } from "react";
import { shellContent } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import { devPagesEnabled } from "@/lib/dev-flags";
import type { NavGroup } from "@/types/app-shell/app-shell-types";
import { navIcons } from "./nav-icons";

const normalise = (path: string) => (path.length > 1 ? path.replace(/\/$/, "") : path);

/** Up and Down (and Home and End) move between the links of the menu. */
function moveFocus(event: KeyboardEvent<HTMLElement>) {
  const keys = ["ArrowDown", "ArrowUp", "Home", "End"];
  if (!keys.includes(event.key)) return;
  const links = Array.from(event.currentTarget.querySelectorAll<HTMLAnchorElement>("a[href]"));
  if (links.length === 0) return;
  event.preventDefault();
  const current = links.indexOf(document.activeElement as HTMLAnchorElement);
  const target =
    event.key === "Home" ? 0 : event.key === "End" ? links.length - 1 : event.key === "ArrowDown" ? Math.min(current + 1, links.length - 1) : Math.max(current - 1, 0);
  links[target].focus();
}

export function Sidebar({ groups, pathname, collapsed, onToggle }: { groups: NavGroup[]; pathname: string; collapsed: boolean; onToggle: () => void }) {
  return (
    <motion.aside className="shell__sidebar" initial={false} animate={{ width: collapsed ? 76 : 248 }} transition={{ type: "spring", stiffness: 320, damping: 36 }} data-collapsed={collapsed}>
      <div className="shell__brand-row">
        <div className="shell__brand">
          <span className="shell__logo" aria-hidden="true" />
          {!collapsed && <span>{shellContent.appName}</span>}
        </div>
      </div>
      <nav aria-label="Main" className="shell__nav" onKeyDown={moveFocus}>
        {groups.map((group) => (
          <div key={group.title} className="shell__group">
            {collapsed ? <hr className="shell__rule" /> : <h2 className="shell__group-title">{group.title}</h2>}
            <ul>
              {group.items.map((item) => {
                const active = normalise(item.href) === pathname;
                const Icon = navIcons[item.icon];
                return (
                  <li key={item.href}>
                    <Link
                      href={item.href}
                      className={active ? "shell__link shell__link--active" : "shell__link"}
                      aria-current={active ? "page" : undefined}
                      aria-label={collapsed ? item.label : undefined}
                      title={collapsed ? item.label : undefined}
                      data-tour={item.tourId}
                    >
                      {active && <motion.span layoutId="nav-indicator" className="shell__indicator" transition={{ type: "spring", stiffness: 420, damping: 34 }} />}
                      <Icon size={18} aria-hidden="true" className="shell__icon" />
                      {!collapsed && <span className="shell__label">{item.label}</span>}
                    </Link>
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>
      {devPagesEnabled && !collapsed && (
        <Link href={routes.devScreens} className="shell__dev">
          {shellContent.devScreens}
        </Link>
      )}
      <button type="button" className="shell__collapse" onClick={onToggle} aria-label={collapsed ? shellContent.expand : shellContent.collapse} aria-expanded={!collapsed} title={collapsed ? shellContent.expand : shellContent.collapse}>
        {collapsed ? <PanelLeftOpen size={18} aria-hidden="true" /> : <PanelLeftClose size={18} aria-hidden="true" />}
        {!collapsed && <span>{shellContent.collapse}</span>}
      </button>
    </motion.aside>
  );
}
