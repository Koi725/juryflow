export type DevScreenEntry = {
  number: number;
  slug: string;
  title: string;
  audience: string;
  /** Path including query string, without the demo-user parameter. */
  href: string;
  /** Username of the demo account used to open the screen ("" for none). */
  demoUser: string;
  description: string;
};
