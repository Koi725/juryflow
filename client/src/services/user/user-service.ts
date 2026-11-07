import type { Actor, Page } from "@/types/common/common-types";
import type { NewProfessorInput, UserResponse } from "@/types/user/user-types";

export interface UserService {
  /** Active professors, to pick supervisors and jury members (any professor). */
  listProfessors(): Promise<UserResponse[]>;
  getUser(id: number): Promise<UserResponse>;

  /** Admin: every professor account, active or not. */
  listAllProfessors(page: number, size: number): Promise<Page<UserResponse>>;
  /** Admin: a new professor account; the person must change the password at the first sign-in. */
  createProfessor(actor: Actor, input: NewProfessorInput): Promise<UserResponse>;
  /** Admin: grant or revoke administrator rights. Not on yourself, and never on the last administrator. */
  setAdmin(actor: Actor, userId: number, admin: boolean): Promise<UserResponse>;
}
