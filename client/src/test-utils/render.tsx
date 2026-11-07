import { render } from "@testing-library/react";
import type { ReactElement } from "react";
import { AuthProvider } from "@/components/auth";
import { userSeed } from "@/data/user/user-data";
import { nav } from "@/test-utils/navigation-mock";
import type { UserResponse } from "@/types/user/user-types";

export function demoUser(username: string): UserResponse {
  const record = userSeed.find((u) => u.username === username);
  if (!record) throw new Error(`Unknown demo user ${username}`);
  const { password: _password, active: _active, studentNumber: _number, ...user } = record;
  return user;
}

/** Renders a screen as a signed-in demo user, with the given query string ("id=2"). */
export function renderAs(username: string, ui: ReactElement, search = "") {
  nav.search = search;
  return render(<AuthProvider initialUser={demoUser(username)}>{ui}</AuthProvider>);
}
