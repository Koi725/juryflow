export const forcedPasswordContent = {
  title: "Choose a new password",
  lead: (name: string) => (name ? `Welcome, ${name}.` : "Welcome."),
  reason: "An administrator set your current password. For your security you must choose your own before you can use JuryFlow.",
  formTitle: "New password",
  signOut: "Sign out",
};
