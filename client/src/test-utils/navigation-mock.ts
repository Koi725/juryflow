import { vi } from "vitest";

/** Mutable state read by the mocked next/navigation hooks. */
export const nav = { pathname: "/", search: "" };

export const routerMock = {
  push: vi.fn(),
  replace: vi.fn(),
  back: vi.fn(),
  refresh: vi.fn(),
  prefetch: vi.fn(),
};

export const useRouter = () => routerMock;
export const usePathname = () => nav.pathname;
export const useSearchParams = () => new URLSearchParams(nav.search);

export function resetNavigation(): void {
  nav.pathname = "/";
  nav.search = "";
  Object.values(routerMock).forEach((fn) => fn.mockReset());
}
