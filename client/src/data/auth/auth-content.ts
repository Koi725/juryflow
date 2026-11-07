import { DEMO_PASSWORD } from "@/data/user/user-data";
import type { DemoAccount } from "@/types/auth/auth-types";

export const demoAccounts: DemoAccount[] = [
  { username: "ana", password: DEMO_PASSWORD, label: "Student", description: "Ana Silva, group with a project in progress" },
  { username: "bruno", password: DEMO_PASSWORD, label: "Student without project", description: "Bruno Santos, can submit a new proposal" },
  { username: "carlos", password: DEMO_PASSWORD, label: "Professor", description: "Carlos Mendes, supervisor and jury member" },
  { username: "marta", password: DEMO_PASSWORD, label: "Professor admin", description: "Marta Costa, also manages editions and students" },
];
