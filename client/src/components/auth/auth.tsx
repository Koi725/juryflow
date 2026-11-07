"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { demoAccounts } from "@/data/auth/auth-content";
import { useServices } from "@/hooks/use-services";
import { devPagesEnabled } from "@/lib/dev-flags";
import { toActor } from "@/services/common/access";
import type { Actor } from "@/types/common/common-types";
import type { UserResponse } from "@/types/user/user-types";

type AuthContextValue = {
  user: UserResponse | null;
  actor: Actor | null;
  /** "loading" only while a dev demo login from the URL is being applied. */
  status: "loading" | "ready";
  login: (username: string, password: string) => Promise<UserResponse>;
  logout: () => Promise<void>;
  /** Reloads the signed-in user from the server (for example after the password change cleared mustChangePassword). */
  refresh: () => Promise<void>;
};

const AuthContext = createContext<AuthContextValue | null>(null);

function demoUsernameFromUrl(): string | null {
  if (!devPagesEnabled || typeof window === "undefined") return null;
  return new URLSearchParams(window.location.search).get("demo");
}

export function AuthProvider({ initialUser = null, children }: { initialUser?: UserResponse | null; children: ReactNode }) {
  const { auth } = useServices();
  const [user, setUser] = useState<UserResponse | null>(initialUser);
  const [status, setStatus] = useState<"loading" | "ready">(initialUser ? "ready" : "loading");

  const login = useCallback(
    async (username: string, password: string) => {
      const response = await auth.login({ username, password });
      setUser(response.user);
      return response.user;
    },
    [auth],
  );

  const logout = useCallback(async () => {
    try {
      await auth.logout();
    } finally {
      setUser(null);
    }
  }, [auth]);

  const refresh = useCallback(async () => {
    setUser(await auth.me());
  }, [auth]);

  // The server answered 403 PASSWORD_CHANGE_REQUIRED: whatever the person was doing, the password screen comes first.
  useEffect(() => auth.onPasswordChangeRequired(() => setUser((current) => (current ? { ...current, mustChangePassword: true } : current))), [auth]);

  // The server rejected the session (expired or revoked): the shell then sends the user to the login screen.
  useEffect(() => auth.onSessionExpired(() => setUser(null)), [auth]);

  // Dev only: "?demo=<username>" signs in a demo account so every screen can be opened (and captured) directly.
  useEffect(() => {
    if (initialUser) return;
    const demo = demoUsernameFromUrl();
    const account = demoAccounts.find((entry) => entry.username === demo);
    if (!account) {
      setStatus("ready");
      return;
    }
    login(account.username, account.password).finally(() => setStatus("ready"));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ user, actor: user ? toActor(user) : null, status, login, logout, refresh }),
    [user, status, login, logout, refresh],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}

/** The signed-in caller as expected by services. Only used on pages guarded by the app shell. */
export function useActor(): Actor {
  const { actor } = useAuth();
  if (!actor) throw new Error("No signed-in user");
  return actor;
}
