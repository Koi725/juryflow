/** Dev-only pages (All screens, demo auto-login). Enabled in `next dev`, or in a build with NEXT_PUBLIC_DEV_PAGES=true. */
export const devPagesEnabled: boolean =
  process.env.NODE_ENV !== "production" || process.env.NEXT_PUBLIC_DEV_PAGES === "true";
