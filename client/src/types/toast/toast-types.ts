export type ToastTone = "success" | "danger" | "info" | "warning";

export type ToastItem = {
  id: number;
  tone: ToastTone;
  message: string;
};
