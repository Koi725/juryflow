export const forcedPasswordContent = {
  title: "Choose a new password",
  lead: (name: string) => (name ? `Welcome, ${name}.` : "Welcome."),
  reason: "An administrator set your current password. For your security you must choose your own before you can use JuryFlow.",
  info: "Accounts are created by an administrator, who also chooses the first password. Choosing your own means that nobody else knows it.",
  formTitle: "New password",
  signOut: "Sign out",
};
