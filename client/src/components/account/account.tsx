"use client";

import { useAuth } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Card, KeyValue, PageHeader } from "@/components/ui";
import { accountContent as c } from "@/data/account/account-content";
import { ChangePasswordForm } from "./change-password-form";

export function Account() {
  const { user } = useAuth();
  const role = user?.role === "STUDENT" ? c.roles.STUDENT : user?.admin ? c.roles.ADMIN : c.roles.PROFESSOR;
  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      {user && (
        <Card title={c.profileCard}>
          <KeyValue pairs={[[c.profile.name, user.fullName], [c.profile.username, user.username], [c.profile.email, user.email], [c.profile.role, role]]} />
        </Card>
      )}
      <ChangePasswordForm />
    </Stagger>
  );
}
