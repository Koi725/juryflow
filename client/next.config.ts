import type { NextConfig } from "next";
import { PHASE_DEVELOPMENT_SERVER } from "next/constants";

/** Where the dev server forwards /api (the Spring Boot server). */
const API_PROXY_TARGET = process.env.API_PROXY_TARGET ?? "http://localhost:8080";

/**
 * Production builds are a static export (no server features), served by the Electron shell or any static host.
 * `next dev` is not an export, so it can proxy /api to the local server: the browser then needs no CORS.
 */
export default function nextConfig(phase: string): NextConfig {
  if (phase === PHASE_DEVELOPMENT_SERVER) {
    return {
      trailingSlash: true,
      // Spring answers /api/me, not /api/me/: do not add the trailing slash to proxied calls.
      skipTrailingSlashRedirect: true,
      images: { unoptimized: true },
      async rewrites() {
        return [{ source: "/api/:path*", destination: `${API_PROXY_TARGET}/api/:path*` }];
      },
    };
  }
  return { output: "export", trailingSlash: true, images: { unoptimized: true } };
}
