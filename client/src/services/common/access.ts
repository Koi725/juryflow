import type { Actor } from "@/types/common/common-types";
import type { UserResponse } from "@/types/user/user-types";
import { ForbiddenError } from "@/services/common/service-errors";

export function toActor(user: UserResponse): Actor {
  return { userId: user.id, role: user.role, admin: user.admin };
}

/** Server-side style authorization checks, kept in services like on the backend. */
export function requireProfessor(actor: Actor): void {
  if (actor.role !== "PROFESSOR") throw new ForbiddenError("Requires role PROFESSOR");
}

export function requireStudent(actor: Actor): void {
  if (actor.role !== "STUDENT") throw new ForbiddenError("Requires role STUDENT");
}

export function requireAdmin(actor: Actor): void {
  if (!actor.admin) throw new ForbiddenError("Requires administrator privileges");
}
