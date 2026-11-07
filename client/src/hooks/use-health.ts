"use client";

import { useEffect, useState } from "react";
import { useServices } from "@/hooks/use-services";
import { nextCheckDelay } from "@/services/health/health-schedule";
import type { ConnectionState } from "@/types/health/health-types";

/**
 * The server connection, polled in api mode only (the mock is always there):
 * every 30 seconds while it answers, with exponential back-off while it does not.
 */
export function useConnection(): ConnectionState {
  const { health, dataSource } = useServices();
  const [state, setState] = useState<ConnectionState>("checking");

  useEffect(() => {
    if (dataSource !== "api") return;
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;
    let failures = 0;

    const check = async () => {
      const up = await health.isUp();
      if (cancelled) return;
      failures = up ? 0 : failures + 1;
      setState(up ? "up" : "down");
      timer = setTimeout(check, nextCheckDelay(failures));
    };
    void check();

    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, [health, dataSource]);

  return dataSource === "api" ? state : "up";
}
