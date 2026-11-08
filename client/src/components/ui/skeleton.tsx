import type { SkeletonVariant } from "@/types/ui/ui-types";

export function SkeletonLine({ size = "md" }: { size?: "sm" | "md" | "lg" | "title" }) {
  return <span className={`skeleton skeleton--line skeleton--${size}`} aria-hidden="true" />;
}

function SkeletonCard({ rows = 3 }: { rows?: number }) {
  return (
    <div className="card skeleton-card" aria-hidden="true">
      <div className="card__header">
        <SkeletonLine size="sm" />
      </div>
      <div className="card__body">
        {Array.from({ length: rows }, (_, index) => (
          <SkeletonLine key={index} size={index % 2 === 0 ? "lg" : "md"} />
        ))}
      </div>
    </div>
  );
}

function SkeletonTable({ rows = 5 }: { rows?: number }) {
  return (
    <div className="card skeleton-card" aria-hidden="true">
      <div className="card__header">
        <SkeletonLine size="sm" />
      </div>
      <div className="card__body">
        <div className="skeleton-table">
          {Array.from({ length: rows }, (_, index) => (
            <div key={index} className="skeleton-table__row">
              <SkeletonLine size="lg" />
              <SkeletonLine size="md" />
              <SkeletonLine size="sm" />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

/** Placeholders in the shape of the screens, with a soft shimmer (still when the person prefers reduced motion). */
export function Skeleton({ variant = "page" }: { variant?: SkeletonVariant }) {
  return (
    <div className="skeleton-page" aria-hidden="true">
      <div className="skeleton-head">
        <SkeletonLine size="title" />
        <SkeletonLine size="md" />
      </div>
      {variant === "cards" && (
        <>
          <div className="skeleton-kpis">
            {[0, 1, 2].map((index) => (
              <div key={index} className="kpi skeleton-kpi">
                <SkeletonLine size="sm" />
                <SkeletonLine size="title" />
              </div>
            ))}
          </div>
          <SkeletonTable rows={3} />
        </>
      )}
      {variant === "table" && <SkeletonTable rows={6} />}
      {variant === "form" && <SkeletonCard rows={5} />}
      {variant === "detail" && (
        <>
          <div className="row">
            <SkeletonCard rows={4} />
            <SkeletonCard rows={4} />
          </div>
          <SkeletonTable rows={3} />
        </>
      )}
      {variant === "page" && (
        <>
          <SkeletonCard rows={4} />
          <SkeletonTable rows={4} />
        </>
      )}
    </div>
  );
}
