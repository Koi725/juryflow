/** The JuryFlow mark: three jury members converging on one decision. Original artwork, drawn with the accent token. */
export function BrandMark({ size = 32 }: { size?: number }) {
  return (
    <svg className="brand-mark" width={size} height={size} viewBox="0 0 48 48" role="presentation" aria-hidden="true" focusable="false">
      <rect className="brand-mark__tile" x="1" y="1" width="46" height="46" rx="12" />
      <path className="brand-mark__path" d="M11 13c9 0 12 6 13 11M11 35c9 0 12-6 13-11M13 24h11" />
      <circle className="brand-mark__node" cx="11" cy="13" r="3.2" />
      <circle className="brand-mark__node" cx="11" cy="35" r="3.2" />
      <circle className="brand-mark__node" cx="13" cy="24" r="3.2" />
      <circle className="brand-mark__core" cx="33" cy="24" r="7" />
      <path className="brand-mark__tick" d="M29.5 24.2l2.4 2.4 4.6-5" />
    </svg>
  );
}
