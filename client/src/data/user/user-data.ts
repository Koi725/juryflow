import type { UserRecord } from "@/types/user/user-types";

export const DEMO_PASSWORD = "demo1234";

const professor = (id: number, username: string, fullName: string, admin = false): UserRecord => ({
  id,
  username,
  password: DEMO_PASSWORD,
  fullName,
  email: `${username}@university.example`,
  role: "PROFESSOR",
  admin,
  active: true,
  studentNumber: null,
  mustChangePassword: false,
});

const student = (id: number, username: string, fullName: string): UserRecord => ({
  id,
  username,
  password: DEMO_PASSWORD,
  fullName,
  email: `${username}@students.example`,
  role: "STUDENT",
  admin: false,
  active: true,
  studentNumber: String(id - 10).padStart(6, "0"),
  mustChangePassword: false,
});

export const userSeed: UserRecord[] = [
  professor(1, "marta", "Marta Costa", true),
  professor(2, "carlos", "Carlos Mendes"),
  professor(3, "rui", "Rui Alves"),
  professor(4, "sofia", "Sofia Lima"),
  student(11, "ana", "Ana Silva"),
  student(12, "bruno", "Bruno Santos"),
  student(13, "carla", "Carla Dias"),
  student(14, "diogo", "Diogo Pinto"),
  student(15, "eva", "Eva Rocha"),
  student(16, "filipe", "Filipe Matos"),
  student(17, "gina", "Gina Lopes"),
  student(18, "hugo", "Hugo Faria"),
  student(19, "ines", "Ines Moreira"),
  student(20, "joao", "Joao Teixeira"),
  student(21, "kate", "Kate Nunes"),
  student(22, "luis", "Luis Ramos"),
  student(23, "nuno", "Nuno Gomes"),
  student(24, "olga", "Olga Ferreira"),
  student(25, "paulo", "Paulo Reis"),
  student(26, "rita", "Rita Sousa"),
  student(27, "quim", "Quim Barros"),
  student(28, "rosa", "Rosa Vaz"),
];
