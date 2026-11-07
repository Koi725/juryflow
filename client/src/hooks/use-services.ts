import { getServices, type Services } from "@/services";

/** Components reach the backend (mock or HTTP) only through this hook. */
export function useServices(): Services {
  return getServices();
}
