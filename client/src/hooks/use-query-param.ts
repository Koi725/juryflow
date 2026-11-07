"use client";

import { useSearchParams } from "next/navigation";

/** A numeric query parameter such as ?id=3, or null when absent or invalid. */
export function useNumberParam(name: string): number | null {
  const raw = useSearchParams().get(name);
  const value = raw === null ? Number.NaN : Number(raw);
  return Number.isInteger(value) ? value : null;
}
