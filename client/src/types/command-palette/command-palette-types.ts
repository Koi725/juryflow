export type PaletteCommand = {
  id: string;
  label: string;
  /** Where the command is found: the menu group it belongs to. */
  group: string;
  keywords?: string;
  hint?: string;
  run: () => void;
};
