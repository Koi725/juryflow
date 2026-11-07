import type { UserResponse } from "@/types/user/user-types";

export interface UserService {
  listProfessors(): Promise<UserResponse[]>;
  getUser(id: number): Promise<UserResponse>;
}
