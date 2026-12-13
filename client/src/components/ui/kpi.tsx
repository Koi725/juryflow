"use client";

import type { LucideIcon } from "lucide-react";
import { CountUp, Stagger, StaggerItem } from "@/components/motion";
import { InfoTip } from "./tooltip";
import type { Tone } from "@/types/ui/ui-types";

export type KpiItem = {
  label: string;
  value: number;
  icon: LucideIcon;
  tone?: Tone;
  /** One line under the number. */
  note?: string;
  info?: string;
};

/** A row of figures with icons; the numbers count up when they first appear. */
export function KpiGrid({ items }: { items: KpiItem[] }) {
  return (
    <Stagger className="kpis">
      {items.map(({ label, value, icon: Icon, tone = "accent", note, info }) => (
        <StaggerItem key={label} className={`kpi kpi--${tone}`}>
          <span className="kpi__icon" aria-hidden="true">
            <Icon size={20} />
          </span>
          <div className="kpi__body">
            <p className="kpi__label">
              {label}
              {info && <InfoTip topic={label}>{info}</InfoTip>}
            </p>
            <p className="kpi__value">
              <CountUp value={value} />
            </p>
            {note && <p className="kpi__note">{note}</p>}
          </div>
        </StaggerItem>
      ))}
    </Stagger>
  );
}
