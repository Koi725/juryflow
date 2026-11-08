"use client";

import { useAuth } from "@/components/auth";
import { AuthLayout } from "@/components/login";
import { Alert, Button, InfoTip } from "@/components/ui";
import { forcedPasswordContent as c } from "@/data/account/forced-password-content";
import { ChangePasswordForm } from "./change-password-form";

/** Shown instead of the app while the server requires a new password (mustChangePassword). */
export function ForcedPasswordChange({ onSignOut }: { onSignOut: () => void }) {
  const { user } = useAuth();
  return (
    <AuthLayout brandHeading={false}>
      <div className="forced-password__panel">
        <div>
          <h1 className="forced-password__title">{c.title}</h1>
          <p className="forced-password__lead">{c.lead(user?.fullName ?? "")}</p>
        </div>
        <Alert tone="warning">
          {c.reason}
          <InfoTip topic={c.title}>{c.info}</InfoTip>
        </Alert>
        <ChangePasswordForm title={c.formTitle} />
        <div>
          <Button variant="ghost" onClick={onSignOut}>{c.signOut}</Button>
        </div>
      </div>
    </AuthLayout>
  );
}
