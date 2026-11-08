export const commandPaletteContent = {
  label: "Command palette",
  placeholder: "Type a screen or an action...",
  inputLabel: "Search screens and actions",
  empty: "Nothing matches.",
  results: (count: number) => (count === 1 ? "1 result" : `${count} results`),
  actionsGroup: "Actions",
  hints: "Up and Down to move, Enter to open, Esc to close",
  actions: {
    theme: "Change the colour theme",
    help: "Open help for this screen",
    tour: "Take the guided tour",
    password: "Change password",
    signOut: "Sign out",
  },
};
