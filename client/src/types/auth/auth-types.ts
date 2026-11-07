import type { UserResponse } from "@/types/user/user-types";

/** Mirrors the backend LoginRequest / LoginResponse records. */
export type LoginRequest = {
  username: string;
  password: string;
};

export type LoginResponse = {
  token: string;
  tokenType: "Bearer";
  expiresAt: string;
  user: UserResponse;
};

/** Demo account offered on the mock login screen. */
export type DemoAccount = {
  username: string;
  password: string;
  label: string;
  description: string;
};
