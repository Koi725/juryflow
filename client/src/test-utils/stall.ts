import { vi } from "vitest";
import { getServices } from "@/services";

const STALLED = ["projects", "deliverables", "editions", "defences", "grading", "minutes", "students", "users", "audit", "health"] as const;

/** Makes every call of the data services wait for ever, to look at a screen while its data is still on the way. */
export function stallServices(never: Promise<never>): void {
  const services = getServices() as unknown as Record<string, object>;
  for (const name of STALLED) {
    const service = services[name];
    if (!service) continue;
    const methods = new Set([...Object.getOwnPropertyNames(Object.getPrototypeOf(service)), ...Object.keys(service)]);
    for (const method of methods) {
      if (method === "constructor" || typeof (service as Record<string, unknown>)[method] !== "function") continue;
      vi.spyOn(service as Record<string, (...args: unknown[]) => unknown>, method).mockReturnValue(never);
    }
  }
}
