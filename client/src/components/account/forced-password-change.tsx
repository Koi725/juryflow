"use client";

import { useAuth } from "@/components/auth";
import { Alert, Button } from "@/components/ui";
import { forcedPasswordContent as c } from "@/data/account/forced-password-content";
import { ChangePasswordForm } from "./change-password-form";

/** Shown instead of the app while the server requires a new password (mustChangePassword). */
export function ForcedPasswordChange({ onSignOut }: { onSignOut: () => void }) {
  const { user } = useAuth();
  return (
    <div className="forced-password">
      <div className="forced-password__panel stack">
        <div>
          <h1 className="forced-password__title">{c.title}</h1>
          <p className="forced-password__lead">{c.lead(user?.fullName ?? "")}</p>
        </div>
        <Alert tone="warning">{c.reason}</Alert>
        <ChangePasswordForm title={c.formTitle} />
        <div>
          <Button variant="ghost" onClick={onSignOut}>{c.signOut}</Button>
        </div>
      </div>
    </div>
  );
}
