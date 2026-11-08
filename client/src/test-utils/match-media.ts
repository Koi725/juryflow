/** jsdom has no matchMedia: report "prefers reduced motion" (so animations settle at once) and a light system theme. */
export function mockMatchMedia(options: { dark?: boolean; reducedMotion?: boolean } = {}) {
  const { dark = false, reducedMotion = true } = options;
  window.matchMedia = ((query: string) => {
    const matches = query.includes("prefers-reduced-motion") ? reducedMotion : query.includes("prefers-color-scheme: dark") ? dark : false;
    return {
      matches,
      media: query,
      onchange: null,
      addEventListener: () => undefined,
      removeEventListener: () => undefined,
      addListener: () => undefined,
      removeListener: () => undefined,
      dispatchEvent: () => false,
    } as unknown as MediaQueryList;
  }) as typeof window.matchMedia;
}
